<p align="center">
  <img src="docs/banner.svg" alt="Cable, a free unofficial app for the Vitruvian Trainer+ and V-Form" width="100%">
</p>

<p align="center">
  <a href="https://github.com/NielsNotsmurf/Cable-4-Vitruvian/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/NielsNotsmurf/Cable-4-Vitruvian?style=flat-square&color=000000&label=release"></a>
  <a href="https://github.com/NielsNotsmurf/Cable-4-Vitruvian/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/NielsNotsmurf/Cable-4-Vitruvian/total?style=flat-square&color=000000"></a>
  <img alt="Android 8+" src="https://img.shields.io/badge/Android-8%2B-000000?style=flat-square&logo=android&logoColor=white">
  <a href="LICENSE"><img alt="MIT licence" src="https://img.shields.io/badge/licence-MIT-000000?style=flat-square"></a>
  <a href="https://gofund.me/0a5d05a21"><img alt="Donate on GoFundMe" src="https://img.shields.io/badge/donate-GoFundMe-000000?style=flat-square"></a>
  <a href="https://github.com/sponsors/NielsNotsmurf"><img alt="Sponsor" src="https://img.shields.io/badge/sponsor-%E2%99%A5-000000?style=flat-square&logo=githubsponsors&logoColor=white"></a>
  <a href="https://github.com/ImranR98/Obtainium"><img alt="Get it on Obtainium" src="https://img.shields.io/badge/get%20it%20on-Obtainium-000000?style=flat-square"></a>
</p>

<h1 align="center">Cable: free app for the Vitruvian Trainer+ &amp; V-Form</h1>

<p align="center"><a href="https://cable.nielsscholtes.nl/"><strong>cable.nielsscholtes.nl — the official website of the independent Cable project</strong></a></p>

<p align="center">
  <b>Cable: an unofficial app for the Vitruvian V-Form &amp; Trainer+.</b><br>
  Train without a subscription. Not affiliated with Vitruvian.<br>
  Black and white, offline, no cloud accounts. Talks to the trainer directly over Bluetooth.<br>
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=nl.nielsnotsmurf.cable"><img alt="Get it on Google Play" src="https://img.shields.io/badge/Google%20Play-Get%20it%20now-000000?style=for-the-badge&logo=googleplay&logoColor=white"></a>
  <a href="https://apps.apple.com/app/id6847104797"><img alt="Download on the App Store" src="https://img.shields.io/badge/App%20Store-Get%20it%20now-000000?style=for-the-badge&logo=apple&logoColor=white"></a>
  <a href="https://nielsnotsmurf.github.io/Cable-4-Vitruvian/app/"><img alt="Open the web app" src="https://img.shields.io/badge/Web%20app-Open-000000?style=for-the-badge&logo=googlechrome&logoColor=white"></a>
</p>

<p align="center">
  <a href="https://cable.nielsscholtes.nl/">Website</a> · <a href="#install">Install</a> · <a href="#web-app-beta-iphone-ipad-and-any-browser">Web app (beta)</a> · <a href="https://nielsnotsmurf.github.io/Cable-4-Vitruvian/demo/">Live demo</a> · <a href="#features">Features</a> · <a href="#changelog">Changelog</a> · <a href="https://github.com/NielsNotsmurf/Cable-4-Vitruvian/issues/new?template=feedback.yml">Feedback</a>
</p>

> [!NOTE]
> Cable is an unofficial, independent community project for the Vitruvian V-Form and Trainer+.
> It is not affiliated with, made, endorsed or supported by Vitruvian. "Vitruvian", "V-Form" and
> "Trainer+" are trademarks of their owner and are only
> used here to say which hardware the app works with. Use it at your own risk.

> [!TIP]
> **Cable is live in the [App Store](https://apps.apple.com/app/id6847104797) and on [Google Play](https://play.google.com/store/apps/details?id=nl.nielsnotsmurf.cable).**
> For iPhone, iPad and Android.

## Cable website

Visit [cable.nielsscholtes.nl](https://cable.nielsscholtes.nl/) to discover Cable, the free, open-source alternative to the Vitruvian app for Trainer+ and V-Form. The site includes:

- [Cable features and workout modes](https://cable.nielsscholtes.nl/features)
- [Cable vs. Project Phoenix vs. the official Vitruvian app](https://cable.nielsscholtes.nl/cable-vs-project-phoenix)
- [Installation and getting started](https://cable.nielsscholtes.nl/getting-started) · [Frequently asked questions](https://cable.nielsscholtes.nl/faq)
- [Mission, vision and open-source origins](https://cable.nielsscholtes.nl/about) · [Support Cable](https://cable.nielsscholtes.nl/#support)

The native apps remain free to use; neither Cable nor its website is affiliated with Vitruvian.

## Why Cable

| | |
|---|---|
| **Free, not €35 a month** | Cable costs nothing, versus €35 a month for the official app. No ads, no tracking. MIT licensed. |
| **Offline first** | Everything stays on your device, unless you sign in to sync. Back up to a single JSON file. |
| **Train together** | Up to 4 lifters per session, sets rotate, each with their own 1RM and PIN. |
| **Smart loading** | Loads as a % of your 1RM, with estimated 1RMs for 362 exercises. |
| **Always up to date** | Google Play updates Cable for you. Prefer GitHub releases? Obtainium does the same. |

<!-- This README grows with the app: every change that adds or changes a feature also adds a line to Features and Changelog. -->

## Screenshots

<p align="center">
  <img src="docs/screenshots/welcome.png" width="23%" alt="Cable welcome screen">
  <img src="docs/screenshots/train.png" width="23%" alt="Training with a Vitruvian Trainer+ in Cable">
  <img src="docs/screenshots/exercises.png" width="23%" alt="Exercise list with loads per cable">
  <img src="docs/screenshots/analytics.png" width="23%" alt="Analytics body map with 1RM per muscle group">
</p>

**Try it in your browser:** the [live demo](https://nielsnotsmurf.github.io/Cable-4-Vitruvian/demo/) is a
clickable web version with a simulated trainer and example lifters. Nothing to install.

## Features

**Getting started**

| Feature | What it does |
| --- | --- |
| First launch | Short onboarding: pick or create your account, set a PIN, Garmin heart rate, app tour. |
| Local accounts | Every profile is an account. Optional 4 to 6 digit PIN (salted hash only), asked on open, before a protected profile joins a training and before deleting it. Its history stays hidden until unlocked. Forgot it? Reset with the phone's screen lock. |
| App tour | Arrows and a dimmed overlay explain every part, including heart rate pairing. Remembered per account; replay from Settings → Help. |
| Lifters | Up to 4 people train together, sets rotate between them. Each has a profile, colour and defaults. |

**Training**

| Feature | What it does |
| --- | --- |
| All trainer modes | Old School, Pump, TUT, TUT Beast, Eccentric Only and Echo. Per-set reps, weight, rest, AMRAP and timed sets. AMRAP is also a choice in every training-mode menu (single exercise, routine and per exercise), on Android and web. |
| % of 1RM loading | Each lifter's 1RM shows next to every exercise and loads default to a % of it. A guided 1RM test fills it in, and one tested lift estimates related ones (bench 25 kg ≈ incline 22.5 kg), marked "estimated" until tested. Ratios: `one_rep_max_map.json` in `clean-ui` assets. |
| 1RMs you control | Only the 1RM test or your own entry sets a 1RM. Tap one in Analytics to correct it. |
| Workout builder | Pick muscle groups and a time; the app builds the workout at each lifter's % of 1RM. Swap exercises for other equipment; same-equipment exercises are grouped to save switching. |
| Your routines | Save your own workouts (from scratch or from a built one), add or remove exercises, loads as % of each lifter's 1RM. Raise every load at once, or let it rise by itself every few weeks or after a session with all reps done. Pick a base training mode, give each exercise its own mode, sets and reps (Echo with its level and eccentric load), and reorder exercises (or group them by equipment). |
| Exercise library | Short descriptions, search by name, muscle or equipment, region and muscle filters, favourites and video demos. |
| During a workout | After each set the rest starts by itself (Skip rest), then a Continue screen shows the coming set: change its weight, reps or % of 1RM, skip or redo a set, or swipe to another exercise, also before the first set. The big counter shows the rep you're on, next to what the cables pull right now. End a set early, or pause and resume later. Changed weights or reps can be saved to the routine at the end. The screen stays on (web too), and the rest timer keeps running when you switch apps. |
| Live heart rate | Garmin watch broadcast or chest strap per lifter; shown during sets and in history. |
| Sounds | Synthesized bops for taps and screens, plus workout cues (countdown, reps, warm-up, set done, records, rest over, 1RM). Separate switches for menu sounds and workout beeps; music keeps playing. |

**Progress and data**

| Feature | What it does |
| --- | --- |
| History and analytics | Workouts, personal records and volume over time. Opens on a body map coloured by the measure (reps, volume, …) and period (week, year, …) you pick, with each region's heaviest load. Those filters drive the whole screen: trends, headline numbers, insights, balance and exercise cards. |
| Donation request | Once a month a short card compares the official app (€35 a month) with Cable and asks for a donation. Later asks again in a week; Don't show again leaves only the monthly one. |
| Old School resistance ramp (experimental) | Settings toggle (off by default): Old School with Eccentric Only's slow-drop setting (profile group 4 `-100/-50/20.0` instead of `-260/-110/0.0`). Untested on hardware, so start with a low weight and tell us what you feel. |
| Old School eccentric load and drop sets (experimental) | Settings: eccentric 100–150 % (scales the eccentric profile value, a guess, untested) and a drop amount: after a failed rep and a rest at the bottom the load drops by that amount and the set carries on (max 5 drops, reps add up). Untested on hardware. |
| Sync between devices | Settings → Sync between devices. Sign in with a code by e-mail and your profiles, workouts, 1RMs and routines are the same on every phone, tablet and browser. Free and optional; works offline and catches up later. PINs and settings stay on the device. Sign out or delete the account on the same screen. |
| Export and import | Settings → Export and import saves your profiles, workouts, routines, 1RMs and settings to one file you pick, and loads it again, on Android and the web alike. |
| Switch with Project Phoenix | Settings → Export and import reads a Project Phoenix backup and writes one for it, so you can try both apps and go back. Profiles, workouts, routines, 1RMs and favourites come along. |

**App**

| Feature | What it does |
| --- | --- |
| Web app (beta) | The same app in the browser and on the home screen of iPhone, iPad, Android and computers; see [Web app](#web-app-beta-iphone-ipad-and-any-browser). |
| Tablets and computers | From 600 dp wide the tabs become a rail on the left and screens stay readable. |
| Clean layout | The default screens, built in `:clean-ui`; [clean-ui/FEATURES.md](clean-ui/FEATURES.md) maps every feature to its code. |
| Theme | Black and white, light and dark mode. |
| Settings | Account, People, Training, Sound and video, Trainer lights (colour; normal, dim or off), Help, Data, and a folded-away Advanced (connection logs, protocol tester, classic layout). |

## Install

Pick your store. Cable is the same app everywhere, and your data stays on your device unless you choose to sync.

| | Platform | Status |
|---|---|---|
| <a href="https://play.google.com/store/apps/details?id=nl.nielsnotsmurf.cable"><img alt="Google Play" src="https://img.shields.io/badge/Google%20Play-000000?style=flat-square&logo=googleplay&logoColor=white"></a> | Android 8 or newer | **Available now.** [Get Cable on Google Play](https://play.google.com/store/apps/details?id=nl.nielsnotsmurf.cable). Updates arrive automatically. |
| <a href="https://apps.apple.com/app/id6847104797"><img alt="App Store" src="https://img.shields.io/badge/App%20Store-000000?style=flat-square&logo=apple&logoColor=white"></a> | iPhone and iPad | **Available now.** [Get Cable in the App Store](https://apps.apple.com/app/id6847104797). |
| <a href="https://github.com/ImranR98/Obtainium"><img alt="Obtainium" src="https://img.shields.io/badge/Obtainium-000000?style=flat-square"></a> | Android 8 or newer | **Available now.** Installs straight from GitHub releases, with updates. See below. |

### Android with Obtainium

> [!IMPORTANT]
> The Obtainium and GitHub version will soon stop getting updates. [Move to Google Play](https://cable.nielsscholtes.nl/move) and keep your data.

Prefer GitHub releases over Google Play? Obtainium installs and updates Cable from here.

1. Install [Obtainium](https://github.com/ImranR98/Obtainium/releases).
2. Tap **Add app**, paste `https://github.com/NielsNotsmurf/Cable-4-Vitruvian` and tap **Add**.
3. Install Cable. Obtainium tells you when a new release is out.

You can also download the APK from [GitHub Releases](https://github.com/NielsNotsmurf/Cable-4-Vitruvian/releases), but then updates are manual.

### Taking your data with you

Switching between Google Play, Obtainium or the web app takes two minutes, and everything keeps working: profiles, PINs, workouts, routines, 1RMs and settings all come along.

1. In your current Cable, open **Settings → Export and import** and tap **Export**. Save the file somewhere you can reach it.
2. Install Cable the new way (Google Play, Obtainium or web app).
3. In the new Cable, open **Settings → Export and import**, tap **Import** and pick the file.

> [!IMPORTANT]
> The Google Play and Obtainium builds are signed with different keys, so Android will not install one over the
> other. Export first, uninstall the old one, install the new one, then import. Pick one and you get its updates from then on.

> [!NOTE]
> **Installed Cable before 2026-10-29?** Cable now has its own app ID, so your old Cable stays as a separate app and no longer updates.
> In the old app use Settings → Backup and restore (saves to Download/Cable), then install Cable as above
> and import that file under Settings → Export and import.

### Web app (beta, iPhone, iPad and any browser)

> [!IMPORTANT]
> **The web app is a beta.** It has the same screens as the Android app, but it
> is new and has not been tested on every trainer, phone and browser yet. Expect rough edges,
> and please [report what you find](https://github.com/NielsNotsmurf/Cable-4-Vitruvian/issues/new?template=feedback.yml).
> The Android app (2.0) is a normal release; only the web app is still a beta.

Open [nielsnotsmurf.github.io/Cable-4-Vitruvian/app](https://nielsnotsmurf.github.io/Cable-4-Vitruvian/app/).
On first launch it explains itself and shows how to put it on your home screen.

| Device | Browser | Trainer and heart rate |
| --- | --- | --- |
| Android, Windows, Mac, Linux | Chrome or Edge, then **Install app** | Yes, over Bluetooth |
| iPhone, iPad | **Bluefy** (free) | Yes, over Bluetooth |
| iPhone, iPad | Safari, then Share, **Add to Home Screen** | No; sets run on a simulated trainer |
| Any | Firefox | No; simulated trainer |

**Training on iPhone or iPad with Bluefy.** Apple does not let Safari, or any app built on it,
use Bluetooth from a web page, so in Safari the web app can only show a simulated trainer.
[Bluefy](https://apps.apple.com/app/bluefy-web-ble-browser/id1492822055) is a free browser from
the App Store that adds this Bluetooth. Cable is not made by or affiliated with Bluefy.

1. Install **Bluefy – Web BLE Browser** from the App Store.
2. Open Bluefy and go to `nielsnotsmurf.github.io/Cable-4-Vitruvian/app`. Tip: in Safari's
   version of the web app, the intro has a **Copy this link** button.
3. Allow Bluetooth when Bluefy asks.
4. Start a set. Bluefy shows a list of devices; pick your trainer (its name starts with `Vee`
   or `Vitruvian`). Connect a heart rate strap the same way, from your profile.
5. Bookmark the page in Bluefy, or add it to Bluefy's favourites, to open it quickly next time.

Known limits of the beta:

- It can feel a little slower than the Android app, and Bluetooth in a browser can lag a bit.
- After reloading the page, the trainer and heart rate strap have to be picked again.
- Each browser keeps its own data on that device; Bluefy and Safari do not share it. Settings,
  Export and import saves it to a file you can load elsewhere.
- Screens that only exist in the classic Android layout are not on the web.

Every merge to `master` builds a signed APK and publishes it as a release. How the signing
works is in [docs/RELEASES.md](docs/RELEASES.md).

## FAQ

**Where are Echo and Eccentric?**
Open any cable exercise: the training modes (Old School, Pump, TUT, TUT Beast, Eccentric and Echo)
are the chips under "Training mode", with one line on what the chosen mode does. In a routine, pick
the base mode at the top, or tap Edit on one exercise to give it its own mode.

**How do I disconnect from the trainer?**
Tap the trainer's name at the top of Home or Settings, then Disconnect. Starting a set connects again.

**Is there a free alternative to the official Vitruvian app?**
Yes, Cable. It is a free, open-source Android app for the Vitruvian V-Form and Trainer+ that
connects to the trainer directly over Bluetooth, without a subscription or cloud account.

**Does it work with my V-Form or Trainer+?**
Cable is made for both and talks to them over the trainer's Bluetooth LE protocol. If something
does not work on your unit, please
[open an issue](https://github.com/NielsNotsmurf/Cable-4-Vitruvian/issues).

**Is it official?**
No. Cable is an independent community project, not affiliated with or endorsed by Vitruvian.

**iPhone?**
Yes. Cable is in the [App Store](https://apps.apple.com/app/id6847104797) for iPhone and iPad.
Prefer the browser? The web app is still there as a beta; see
[Web app](#web-app-beta-iphone-ipad-and-any-browser).

**Will I lose my data from the official app?**
Cable does not touch your Vitruvian account. Your Cable workouts stay on your phone and can be
backed up to a single JSON file.

## Build

```sh
./gradlew :app:assembleDebug
```

Modules: `:app` (trainer connection, data, classic screens) and `:clean-ui` (the Clean layout,
no imports from `:app`).

## Changelog

- **2.1:** Moving from Obtainium or GitHub to Google Play: the APK asks for it and guides you ([guide](https://cable.nielsscholtes.nl/move)). Import your data or sign in right on the first screen.
- **2.1:** Sync between devices (app and web): sign in with a code by e-mail and use the same profiles, workouts, 1RMs and
  routines everywhere. Free and optional; delete the account in the app or [on the web](https://nielsnotsmurf.github.io/Cable-4-Vitruvian/delete-account/).
- **2026-12-28:** Import from and export for Project Phoenix, in the app and the web app (Settings → Export and import).
- **2026-12-26:** Settings and the web intro now say Cable is free (app and web).
- **2026-12-25:** Calmer screens (app and web): explanations moved behind an (i), clearer grey text, bigger buttons and chips, readable equipment names.
- **2026-12-25:** Smoother feel (app and web): buttons and chips spring on touch, screens fade in softly. Sharper store texts.
- **2026-12-02:** Cable is available on Google Play. The rest timer now keeps running when you switch to another app.
- **2026-11-18:** A short donation request shows once a month, with Later and Don't show again (app and web).
- **2026-11-16:** Tester feedback: the rest starts by itself after a set, then a Continue screen to change
  the coming set's weight, reps and % (Autoplay in Settings skips it). Rest between sets in Settings.
  Swipe or step between exercises from the start. Rep counter shows the current rep, live load shown big.
  Echo level and eccentric load per exercise in routines. Save changed weights and reps to the routine.
  Web: the screen stays on during a workout and the rest timer keeps running in the background.
- **2026-11-16:** AMRAP mode is back as a choice in the training-mode menu, for a single exercise,
  a whole routine or one exercise in it. Every set then goes to failure and stops by itself. Android and web.
- **2026-11-11:** Routines: a base training mode plus each exercise's own mode, sets and reps; move
  exercises up or down, or group them by equipment. Disconnect from the trainer from Home or Settings.
  Training modes wrap onto the screen, so Eccentric and Echo are always visible. Web: delete all
  workouts in Settings. Donate on GoFundMe, no GitHub account needed.
- **2026-10-29:** Cable has its own app ID, so it installs next to Project Phoenix instead of replacing it.
  Coming from an older Cable? Back up, re-add it in Obtainium and restore (see [Install](#install)).
  The web app now shows a message instead of a white page when a browser can't run it (for example
  Bluefy on iOS older than 18.2).
- Settings → Warm-up reps (1 to 3) sets how many reps measure the range of motion. "Reset ROM" on the
  live screen starts the set over to measure it again. In the app and the web app.
- **2026-12-27:** Cable is live in the [App Store](https://apps.apple.com/app/id6847104797) for iPhone and iPad.
- **2.0, with the web app as a beta:** Cable as an installable web app for iPhone, iPad, tablets and computers,
  with the trainer and heart rate over Web Bluetooth, the same screens as the app, offline use
  and backups. On wide screens (also Android tablets) the tabs move to a rail on the left.
- **2026-10-26:** a small landing page on GitHub Pages and better image descriptions, so search engines find Cable.
- **2026-10-21:** new screenshots in the Cable look.
- **2026-10-20:** move through a workout: end a set early (6 of 8 reps still counts) and go on,
  skip or redo a set, or jump to the next exercise during rest. Back leaves the workout running so
  you can check Analytics, and a "Workout running" bar picks it up again. The % of 1RM slider stays
  on the lifting screen and changes every lifter's coming sets. Home groups the current training per
  exercise. Just Lift is gone from home. Every exercise has a short description, and search and
  filters find muscles such as forearms. A 1RM only changes through the 1RM test or by hand: tap a
  1RM in Analytics to correct it.
- **2026-10-19:** FAQ for people looking for an alternative Vitruvian app, and store listing
  text (fastlane) for F-Droid repos such as IzzyOnDroid.
- **2026-10-19:** rebranded to **Cable**, an unofficial app for the Vitruvian V-Form and Trainer+. New
  cable-and-pulley icon, splash and banner, and a red accent by default. Updates keep working.
- **2026-10-16:** Settings has a "Training load · % of 1RM" slider (default 60%) that every exercise and
  built workout starts at. Built workouts let you change sets, reps and each lifter's load before you
  start. While the trainer gets ready, counts down or does the warm-up reps you can change the weight
  (during warm-up the warm-up restarts). The exercise video now loads in the background, so it plays
  by the time the countdown starts.
- **2026-10-16:** sounds everywhere: taps, screen changes and dialogs bop (Settings › Menu
  sounds), and the live workout and 1RM test now beep for countdown, reps, set done, records and
  end of rest (Settings › Workout beeps).
- **2026-10-16:** sets and reps per exercise come only from Settings ("Sets per exercise",
  "Reps per set"), never from what you did last time; change them on the set-up screen just before
  you start. The live screen plays the exercise video during get-ready, countdown and warm-up reps,
  and the "Classic" view button is gone.
- **2026-10-16:** new Train home: one dark "Build a workout" card as the main action, then One
  exercise / Just Lift, "Do again" chips and one 1RM card (test + re-tests). The separate muscle
  groups screen and duplicate buttons are gone.
- **2026-10-16:** workout builder by muscle group and time, with equipment-aware swaps. Reps per
  set come from Settings, and only the 1RM test changes a tested 1RM (normal sets no longer do).
  The body map shows chest and back 1RMs as total load (both cables).
- **2026-10-14:** the body map shows each region's best 1RM as total load (both cables), and the
  1RM list shows totals with the per-cable load next to them.
- **2026-10-14:** estimated 1RMs for 362 exercises, scaled from your tested lifts.
- **2026-10-13:** first-launch onboarding, local accounts with a PIN, an arrow-and-overlay app
  tour, and Settings regrouped. The Clean layout is now on by default for new installs.
- **2026-10-13:** new Analytics screen with a body map, measure and period filters, trend
  bars, insights and exercise cards. Clean lifting screen during a set.
- **2026-10-13:** rebranded to vitruvian-. New black and white theme, a "V-" icon and splash,
  and no more Phoenix branding.
- **2026-10-13:** signed APK releases on every master push, and live Garmin heart rate.
- **2026-10-12:** Clean layout, per-lifter 1RM and % loading.

## Support

Cable is free, versus €35 a month for the official app. If it saves you a subscription and you want to say thanks,
you can **[donate on GoFundMe](https://gofund.me/0a5d05a21)** (no account needed) or
[sponsor me on GitHub](https://github.com/sponsors/NielsNotsmurf). The app links to GoFundMe
too, under Settings, "Support Cable". Stars, bug reports
and sharing the app with other Vitruvian owners help just as much.

Cable is now in both stores. Donations help cover the Apple Developer Program ($99 per year) and ongoing development.

## Credits

Cable started as a fork of the MIT-licensed
[Vitruvian Project Phoenix](https://github.com/9thLevelSoftware/VitruvianProjectPhoenix)
Android app, and thanks everyone who reverse-engineered the trainer's BLE protocol. The
original licence notice is kept in [LICENSE](LICENSE).
