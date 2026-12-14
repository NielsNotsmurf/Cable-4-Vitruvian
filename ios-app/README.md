# Cable for iOS (TestFlight)

A thin Capacitor shell around the web app (`web-app/`). The web app does the work; the only native part is
Bluetooth: `web-app/src/wasmJsMain/resources/native-ble.js` gives the web code a `navigator.bluetooth` on top of
the `@capacitor-community/bluetooth-le` plugin, because iOS has no Web Bluetooth. Inside the app, `isNativeApp()`
hides donation links and the web intro, like the Play build.

Build: Actions, "iOS TestFlight", run on branch `play-store`. It builds the web app, creates the Xcode project
(`scripts/prepare-ios.sh`), signs it in Apple's cloud and uploads to TestFlight. Needs the secrets
`ASC_KEY_ID`, `ASC_ISSUER_ID` and `ASC_KEY_P8`. The `ios/` folder is generated on every run and not committed.
Needs iOS 18.2+ (WebAssembly GC).
