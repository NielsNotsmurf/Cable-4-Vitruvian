package com.example.vitruvianredux.data.repository

import android.bluetooth.le.ScanResult
import com.example.vitruvianredux.data.ble.RepNotification
import com.example.vitruvianredux.domain.model.ConnectionState
import com.example.vitruvianredux.domain.model.WorkoutMetric
import com.example.vitruvianredux.domain.model.WorkoutParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The real trainer, or (after [enable], "Simulate" in the app) a simulated one, the same as the
 * web app's. While simulating, the workout logic gets made-up cable samples and rep counters, so a
 * whole workout runs without a Vitruvian: warm-up, counted reps, auto-stop, rest and history.
 * Disconnect goes back to the real trainer.
 */
class SimulatingBleRepository(private val real: BleRepository) : BleRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val simulating = MutableStateFlow(false)
    private val simMetrics = MutableSharedFlow<WorkoutMetric>(extraBufferCapacity = 64)
    private val simReps = MutableSharedFlow<RepNotification>(extraBufferCapacity = 16)
    private var setJob: Job? = null

    val isSimulating: Boolean get() = simulating.value

    fun enable() {
        if (simulating.value) return
        scope.launch { runCatching { real.disconnect() } }
        simulating.value = true
    }

    override val connectionState: StateFlow<ConnectionState> =
        combine(real.connectionState, simulating) { state, sim ->
            if (sim) ConnectionState.Connected(SIMULATED_NAME, SIMULATED_ADDRESS) else state
        }.stateIn(scope, SharingStarted.Eagerly, real.connectionState.value)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override val monitorData: Flow<WorkoutMetric> =
        simulating.flatMapLatest { if (it) simMetrics else real.monitorData }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override val repEvents: Flow<RepNotification> =
        simulating.flatMapLatest { if (it) simReps else real.repEvents }

    override val scannedDevices: Flow<ScanResult> get() = real.scannedDevices
    override val handleState: StateFlow<com.example.vitruvianredux.data.ble.HandleState> get() = real.handleState
    override val heuristicData: StateFlow<com.example.vitruvianredux.domain.model.HeuristicStatistics?> get() = real.heuristicData
    override val deloadOccurredEvents: Flow<Unit> get() = real.deloadOccurredEvents

    override suspend fun startScanning(): Result<Unit> = if (simulating.value) Result.success(Unit) else real.startScanning()
    override suspend fun stopScanning() { if (!simulating.value) real.stopScanning() }
    override suspend fun connectToDevice(deviceAddress: String): Result<Unit> {
        if (simulating.value) return Result.success(Unit)
        return real.connectToDevice(deviceAddress)
    }
    override suspend fun cancelConnection() { if (!simulating.value) real.cancelConnection() }

    override suspend fun disconnect() {
        if (simulating.value) {
            stopSet()
            simulating.value = false
            return
        }
        real.disconnect()
    }

    override suspend fun sendInitSequence(): Result<Unit> = if (simulating.value) Result.success(Unit) else real.sendInitSequence()

    override suspend fun startWorkout(params: WorkoutParameters): Result<Unit> {
        if (!simulating.value) return real.startWorkout(params)
        startSet(params)
        return Result.success(Unit)
    }

    override suspend fun stopWorkout(): Result<Unit> {
        if (!simulating.value) return real.stopWorkout()
        stopSet()
        return Result.success(Unit)
    }

    override suspend fun sendStopCommand(): Result<Unit> {
        if (!simulating.value) return real.sendStopCommand()
        stopSet()
        return Result.success(Unit)
    }

    override suspend fun setColorScheme(schemeIndex: Int): Result<Unit> =
        if (simulating.value) Result.success(Unit) else real.setColorScheme(schemeIndex)
    override suspend fun testOfficialAppProtocol(): Result<Unit> =
        if (simulating.value) Result.success(Unit) else real.testOfficialAppProtocol()
    override fun enableHandleDetection() { if (!simulating.value) real.enableHandleDetection() }
    override fun enableJustLiftWaitingMode() { if (!simulating.value) real.enableJustLiftWaitingMode() }
    override fun restartMonitorPolling() { if (!simulating.value) real.restartMonitorPolling() }

    private fun stopSet() {
        setJob?.cancel()
        setJob = null
    }

    /**
     * Reps at a steady tempo (2.5 s, 0 to 400 mm): warm-up, then the working reps, then (AMRAP,
     * or when the app doesn't stop the set) the handles rest at the bottom, so auto-stop ends it.
     */
    private fun startSet(params: WorkoutParameters) {
        stopSet()
        val kg = params.weightPerCableKg.takeIf { it > 0f } ?: 20f
        val working = if (params.isAMRAP || params.isJustLift || params.reps <= 0) 12 else params.reps
        val totalReps = params.warmupReps.coerceAtLeast(0) + working
        setJob = scope.launch {
            val start = System.currentTimeMillis()
            var tops = 0
            var lastPos = 0f
            var lastAt = start
            // Baseline counters, so the first rep at the top counts.
            simReps.emit(RepNotification(topCounter = 0, completeCounter = 0, rawData = ByteArray(0), timestamp = start, isLegacyFormat = true))
            while (isActive) {
                delay(SAMPLE_MS)
                val now = System.currentTimeMillis()
                val t = (now - start) / REP_MS.toDouble()
                val pos = if (t >= totalReps) 0f else ((1 - cos(2 * PI * t)) / 2 * RANGE_MM).toFloat()
                val velocity = (pos - lastPos) / ((now - lastAt).coerceAtLeast(1) / 1000.0)
                lastPos = pos
                lastAt = now
                // A little load wobble, like the cables under tension.
                val load = kg * (0.95f + 0.05f * sin(PI * t).toFloat())
                simMetrics.emit(WorkoutMetric(now, load, load, pos, pos, velocityA = velocity, velocityB = velocity))
                // The top of each rep (half way through its cycle) counts it.
                val reached = ((t + 0.5).toInt()).coerceAtMost(totalReps)
                while (tops < reached) {
                    tops++
                    simReps.emit(
                        RepNotification(
                            topCounter = tops, completeCounter = tops,
                            rawData = ByteArray(0), timestamp = now, isLegacyFormat = true
                        )
                    )
                }
            }
        }
    }

    companion object {
        const val SIMULATED_NAME = "Simulated trainer"
        const val SIMULATED_ADDRESS = "SIMULATED"
        private const val SAMPLE_MS = 100L
        private const val REP_MS = 2500L
        private const val RANGE_MM = 400f
    }
}
