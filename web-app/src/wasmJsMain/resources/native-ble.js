// Only in the iOS app (Capacitor): iOS has no Web Bluetooth, so this gives the app the small part of
// navigator.bluetooth that WebBluetooth.kt uses, on top of the native BluetoothLe plugin
// (@capacitor-community/bluetooth-le). In every browser it does nothing.
(function () {
  const cap = window.Capacitor;
  if (!cap || !cap.isNativePlatform || !cap.isNativePlatform() || navigator.bluetooth) return;
  const ble = cap.Plugins && cap.Plugins.BluetoothLe;
  if (!ble) return;

  const hexToView = (hex) => {
    const m = String(hex || '').match(/[0-9a-fA-F]{2}/g) || [];
    return new DataView(Uint8Array.from(m.map((h) => parseInt(h, 16))).buffer);
  };
  const bytesToHex = (bytes) => Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
  const uuid = (u) => String(u).toLowerCase();
  const notFound = () => Object.assign(new Error('No device selected'), { name: 'NotFoundError' });

  // Without @capacitor/core on the page, addListener returns a plain { remove }, not a promise.
  const listen = (event, callback) => Promise.resolve(ble.addListener(event, callback));

  let ready = null;
  const init = () => (ready = ready || ble.initialize());

  class Characteristic extends EventTarget {
    constructor(device, service, id, props) {
      super();
      this.device = device; this.service = service; this.uuid = id;
      this.properties = props || { write: true, writeWithoutResponse: true, notify: true, read: true };
      this.value = null;
    }
    base() { return { deviceId: this.device.id, service: this.service, characteristic: this.uuid }; }
    readValue() { return ble.read(this.base()).then((r) => (this.value = hexToView(r.value))); }
    writeValueWithResponse(bytes) { return ble.write({ ...this.base(), value: bytesToHex(bytes) }); }
    writeValueWithoutResponse(bytes) { return ble.writeWithoutResponse({ ...this.base(), value: bytesToHex(bytes) }); }
    startNotifications() {
      const b = this.base();
      return listen(`notification|${b.deviceId}|${b.service}|${b.characteristic}`, (e) => {
        this.value = hexToView(e && e.value);
        this.dispatchEvent(new Event('characteristicvaluechanged'));
      }).then(() => ble.startNotifications(b)).then(() => this);
    }
  }

  class Device extends EventTarget {
    constructor(id, name) {
      super();
      this.id = id; this.name = name || null; this.services = null; this.hooked = false;
      const self = this;
      this.gatt = {
        connected: false,
        device: self,
        connect() {
          const hook = self.hooked ? Promise.resolve() : listen(`disconnected|${self.id}`, () => {
            self.gatt.connected = false;
            self.dispatchEvent(new Event('gattserverdisconnected'));
          }).then(() => { self.hooked = true; });
          return hook.then(() => ble.connect({ deviceId: self.id })).then(() => ble.getServices({ deviceId: self.id }))
            .then((r) => { self.services = (r && r.services) || []; self.gatt.connected = true; return self.gatt; });
        },
        disconnect() { self.gatt.connected = false; ble.disconnect({ deviceId: self.id }).catch(() => {}); },
        getPrimaryService(service) {
          const id = uuid(service);
          const svc = (self.services || []).find((s) => uuid(s.uuid) === id);
          if (!svc) return Promise.reject(Object.assign(new Error('Service not found'), { name: 'NotFoundError' }));
          return Promise.resolve({
            getCharacteristic(char) {
              const cid = uuid(char);
              const c = (svc.characteristics || []).find((x) => uuid(x.uuid) === cid);
              if (!c) return Promise.reject(Object.assign(new Error('Characteristic not found'), { name: 'NotFoundError' }));
              return Promise.resolve(new Characteristic(self, id, cid, c.properties));
            }
          });
        }
      };
    }
  }

  navigator.bluetooth = {
    requestDevice(options) {
      const filters = (options && options.filters) || [];
      const req = { optionalServices: ((options && options.optionalServices) || []).map(uuid) };
      const services = filters.flatMap((f) => f.services || []).map(uuid);
      const prefix = (filters.find((f) => f.namePrefix) || {}).namePrefix;
      if (services.length) req.services = services;
      if (prefix) req.namePrefix = prefix;
      return init().then(() => ble.requestDevice(req)).then(
        (d) => new Device(d.deviceId, d.name),
        (e) => { throw (/cancel|no device|not found/i.test(String(e && (e.message || e)))) ? notFound() : e; }
      );
    }
  };
})();
