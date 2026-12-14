#!/usr/bin/env bash
# Builds the Xcode project from the web build (ios-app/www) and the repo's iOS settings.
# Runs on a macOS runner (see .github/workflows/ios-testflight.yml); nothing here needs a Mac at home.
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f www/index.html ] || { echo "ios-app/www is empty: build the web app first"; exit 1; }

npx cap add ios
npx cap sync ios

PLIST=ios/App/App/Info.plist
pb() { /usr/libexec/PlistBuddy -c "$1" "$PLIST" 2>/dev/null || /usr/libexec/PlistBuddy -c "${1/Set/Add}" "$PLIST"; }
pb "Set :NSBluetoothAlwaysUsageDescription string Cable uses Bluetooth to connect to your Vitruvian trainer and to a heart rate strap. Nothing is sent anywhere."
pb "Set :ITSAppUsesNonExemptEncryption bool false"
pb "Set :CFBundleDisplayName string Cable"

# App icon: the 512 px web icon, scaled to 1024 and flattened (the App Store rejects an alpha channel).
ICON=ios/App/App/Assets.xcassets/AppIcon.appiconset/AppIcon-512@2x.png
SRC=../web-app/src/wasmJsMain/resources/icons/icon-512.png
if [ -f "$ICON" ]; then
  sips -z 1024 1024 -s format jpeg "$SRC" --out /tmp/icon.jpg >/dev/null
  sips -s format png /tmp/icon.jpg --out "$ICON" >/dev/null
fi
echo "iOS project ready"
