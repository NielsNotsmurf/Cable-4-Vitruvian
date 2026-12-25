# Optional login + cloud sync (planned for update 2.1)

Decision (2026-12-25): the first App Store / Play release ships WITHOUT sync, so the privacy labels stay "Data Not Collected". Sync follows as an update. Nothing in `sync-backend/` is deployed or used by the apps yet.

## Rules
- Local data stays the source of truth; the app works fully without an account. Export/import is unchanged.
- Web, Android and iOS get sync in the same PR (WEB = APP).
- No Google/Apple login, so Sign in with Apple is not required. Login is an e-mail code.

## Where things are
- Backend: `sync-backend/` (Worker `cable-sync`, D1 `cable-sync`; see its README for tests and deploying).
- App and web: `clean-ui/.../sync/` (engine, API, state), `CloudSyncScreen.kt`, and `syncSnapshot`/`applySync` in both gateways.
- Deleting an account without the app: `docs/delete-account/`, the deletion URL for the stores.

## How it works
- Synced: profiles (name, colour), workouts with average and highest heart rate, 1RMs, routines. Not synced: PINs, settings, sensors, rep-by-rep data.
- Each record has `updatedAt`; the last change wins. Deletions are sent as markers. A device pulls everything after its cursor.
- First sign-in merges: profiles with the same name become one, and what is already in the cloud wins over the same record on the device.
- Bot check: the app does a small proof of work (no Turnstile, so no third-party script in the apps). Limits are counted atomically in D1; KV can't do that, and parallel guesses could get past it.

## Release checklist for 2.1 (only when the first store versions are live)
1. Merge the 2.1 pull request, then merge master into `play-store`.
2. Play Console: change Data safety to the 2.1 answers in `docs/PLAY_STORE.md`, with the deletion URL.
3. App Store Connect, App Privacy: from "Data Not Collected" to these, all linked to the user, not used for tracking, purpose App Functionality: Contact Info > Email Address; Health & Fitness > Fitness and Health (heart rate); User Content > Other User Content (profile names, routines); Identifiers > User ID.
4. Review notes: "Signing in is optional and only syncs data between devices. Settings > Sync between devices." Set `REVIEW_EMAIL` and `REVIEW_CODE` as Worker secrets and give that login to the reviewer. Account deletion is on the same screen.
5. Try it on two real devices: offline edits, a conflict, a deletion.
6. Login mail: check that it doesn't land in spam. Best with a sending domain of Cable's own.

## API (sync-backend/src/index.ts)
`POST /auth/request`, `POST /auth/verify`, `POST /auth/logout`, `DELETE /account`, `POST /sync/push`, `GET /sync/pull?since=`.
