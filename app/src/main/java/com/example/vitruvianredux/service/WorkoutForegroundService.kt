package com.example.vitruvianredux.service

import android.content.Context

/**
 * Play Store build: no foreground service. Google Play requires a
 * FOREGROUND_SERVICE_CONNECTED_DEVICE declaration (with video) for one, so on the
 * play-store branch the workout runs while the app is in the foreground only.
 * Kept as no-ops so callers stay identical to master.
 */
object WorkoutForegroundService {
    @Suppress("UNUSED_PARAMETER")
    fun startWorkoutService(context: Context, workoutMode: String, targetReps: Int) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun stopWorkoutService(context: Context) = Unit
}
