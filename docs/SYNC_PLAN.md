# Optional login + cloud sync (planned for update 2.1)

Decision (2026-12-25): the first App Store / Play release ships WITHOUT sync, so the privacy labels stay "Data Not Collected". Sync follows as an update. Nothing in `sync-backend/` is deployed or used by the apps yet.

## Rules
- Local data stays the source of truth; the app works fully without an account. Export/import is unchanged.
- Web, Android and iOS get sync in the same PR (WEB = APP).
- No Google/Apple login, so Sign in with Apple is not required. Login is an e-mail code.

## Steps
1. Pick the API host (e.g. a subdomain on a Cloudflare zone) and a sending domain (SPF/DKIM). Keep the web app origin unchanged: localStorage is per origin.
2. `cd sync-backend`; create D1 `cable-sync` and KV `CODES`; fill ids in `wrangler.jsonc`; `npm run db:init`.
3. Set secrets with `wrangler secret put` (EMAIL_API_KEY, TURNSTILE_SECRET). Never commit them.
4. Implement `sendCode` (Cloudflare Email Service or Resend) and add Turnstile on the login form.
5. Deploy the Worker; set ALLOWED_ORIGINS; add a Cloudflare rate limiting rule on `/auth/*`.
6. Client sync engine in shared code: push local changes, pull since cursor, last-write-wins by `updatedAt`, deletion markers.
7. UI: optional "Sign in to sync" in Settings, sync status, in-app "Delete account" (calls `DELETE /account`), plus a web page with a fixed deletion URL for the stores.
8. Store/legal updates (see below), then test on two devices (offline edits, conflicts, deletion) and release as 2.1.

## Knock-on changes at release 2.1 (not before)
- Privacy policy (`docs/privacy`): e-mail address and workout data stored on Cloudflare when the user signs in; deletion via the app or URL.
- Play Data safety: collects e-mail (account) and fitness/workout data; encrypted in transit; users can request deletion.
- App Store privacy labels: Contact Info (e-mail) and Health & Fitness, linked to the user, not used for tracking.
- Review notes: login is optional; give a demo account; account deletion path in Settings.
- Note in-app that a profile PIN only locks the local app and does not protect the cloud copy.

## API (sync-backend/src/index.ts)
`POST /auth/request`, `POST /auth/verify`, `POST /auth/logout`, `DELETE /account`, `POST /sync/push`, `GET /sync/pull?since=`.

## Status (2026-12-25)
Niels chose a separate Cable backend (not Treck). Deployed (not used by any app yet): Worker `cable-sync` at https://cable-sync.nielsscholtes91.workers.dev, D1 `cable-sync`, KV `cable-sync-codes`. Login mail goes through Cloudflare Email Sending from `noreply@mail.treckfood.app` (the Treck sending domain); the account quota is 200 mails a day. Turnstile is off until `TURNSTILE_SECRET` is set; turn it on before 2.1, because anyone can request codes and use up the mail quota. Do not paste secrets in chat; use the Cloudflare dashboard (Workers > cable-sync > Settings > Variables and Secrets).
