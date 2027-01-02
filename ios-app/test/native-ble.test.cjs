// Runs native-ble.js on Capacitor's own iOS bridge file, with a fake trainer on the native side.
// The plugin object is built like Capacitor's JSExport.swift does: addListener there does NOT return a promise.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const ID = 'AAAAAAAA-0000-0000-0000-000000000001';
const SERVICE = '6e400001-b5a3-f393-e0a9-e50e24dcca9e';
const REPS = '8308f2a6-0875-4a94-a86f-5c5c5e1b068a';

function iosPage() {
  const listeners = {};
  const calls = [];
  const win = { console: { ...console, debug() {} }, navigator: {}, EventTarget, Event, DataView, Uint8Array, setTimeout, clearTimeout };
  win.window = win;
  // The little of the page the bridge touches while loading.
  win.Document = class { get cookie() { return ''; } set cookie(v) {} };
  win.HTMLDocument = win.Document;
  win.document = new win.Document();
  win.XMLHttpRequest = class {};
  const answers = {
    requestDevice: { deviceId: ID, name: 'Vee_Test' },
    getServices: { services: [{ uuid: SERVICE, characteristics: [{ uuid: REPS, properties: { notify: true } }] }] }
  };
  win.webkit = { messageHandlers: { bridge: { postMessage(m) {
    calls.push(m.methodName);
    if (m.methodName === 'addListener') { listeners[m.options.eventName] = m.callbackId; return; }
    setImmediate(() => win.Capacitor.fromNative({ ...m, success: true, data: answers[m.methodName] || {} }));
  } } } };
  win.Capacitor = { DEBUG: false, isLoggingEnabled: false, Plugins: {} };
  const ctx = vm.createContext(win);
  const run = (file) => vm.runInContext(fs.readFileSync(path.join(__dirname, file), 'utf8'), ctx);
  run('../node_modules/@capacitor/ios/Capacitor/Capacitor/assets/native-bridge.js');
  const cap = win.Capacitor;
  const plugin = { addListener: (name, cb) => cap.addListener('BluetoothLe', name, cb) };
  for (const m of ['initialize', 'requestDevice', 'connect', 'disconnect', 'getServices', 'startNotifications']) {
    plugin[m] = (options) => cap.nativePromise('BluetoothLe', m, options);
  }
  cap.Plugins.BluetoothLe = plugin;
  run('../../web-app/src/wasmJsMain/resources/native-ble.js');
  const emit = (name, data) => cap.fromNative({ callbackId: listeners[name], success: true, save: true, data });
  return { bluetooth: win.navigator.bluetooth, emit, calls };
}

test('connects, receives notifications and notices a disconnect', async () => {
  const { bluetooth, emit, calls } = iosPage();
  const device = await bluetooth.requestDevice({ filters: [{ namePrefix: 'Vee' }], optionalServices: [SERVICE] });
  const server = await device.gatt.connect();
  assert.ok(calls.includes('connect'));

  const reps = await (await server.getPrimaryService(SERVICE)).getCharacteristic(REPS);
  await reps.startNotifications();
  let value = null;
  reps.addEventListener('characteristicvaluechanged', (e) => { value = e.target.value.getUint8(1); });
  emit(`notification|${ID}|${SERVICE}|${REPS}`, { value: '01 2a' });
  assert.strictEqual(value, 42);

  let gone = false;
  device.addEventListener('gattserverdisconnected', () => { gone = true; });
  emit(`disconnected|${ID}`, null);
  assert.ok(gone);
  assert.strictEqual(device.gatt.connected, false);
});
