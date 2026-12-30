# Store listing texts (Google Play and App Store)

Follows docs/cable-overdracht.md. Limits checked by length. No brand names in name, subtitle or keywords; "unofficial, not affiliated with Vitruvian" stays in the description.

| Field | Google Play | App Store |
|---|---|---|
| Name (30) | `Cable: Home Gym Workout Log` | `Cable Trainer: Workout Log` |
| Short / subtitle (80 / 30) | `Pick a lift. Cable sets the load from your 1RM and tracks every rep, set by set.` | `Lift by 1RM, track every rep` |
| Promotional text (170) | n/a | `Every weight starts from your 1RM. Pick an exercise, set the load and lift, alone or with up to four people. See which muscles you trained.` |
| Keywords (100) | n/a | `gym,strength,weights,resistance,routine,muscle,bluetooth,fitness,sets,logbook,amrap,heart rate` |
| Description | `fastlane/metadata/android/en-US/full_description.txt` | same text, sent by `ios-app/scripts/app-store-release.py` |

Category: Health & Fitness.

## Product URLs

- Marketing / developer website: https://cable.nielsscholtes.nl/
- Support: https://cable.nielsscholtes.nl/support
- Source and issue tracker: https://github.com/NielsNotsmurf/Cable-4-Vitruvian
- Privacy policy: https://cable.nielsscholtes.nl/privacy (the GitHub Pages copy stays for older app versions)
- Data deletion: https://cable.nielsscholtes.nl/delete-data


## Images

Made by `node store/maak.cjs` (output in `store/out/en/`): iPhone 6.9", 6.5" and 6.3", iPad 13", Google Play phone and the feature graphic. The App Store set is copied to `ios-app/store/`. Order: promise, loads from 1RM, live set, muscle map, workout builder, training together.
