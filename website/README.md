# Cable product website

Standalone Cloudflare Worker for https://cable.nielsscholtes.nl. It uses no build dependencies, database, paid add-ons or analytics scripts. It does not replace the Android/iOS builds or the existing cable-sync Worker.

- Edit `gym.js` to change the homepage virtual gym, then run `node build-gym.mjs` to refresh the embedded script in the standalone Worker. The gym uses WebGL with antialiasing, a depth buffer and procedural material shading where supported, or a high-resolution Canvas 2D fallback. The virtual camera follows scrolling; app screenshots are separate HTML images, avoiding distorted projected text or UI. Reduced-motion preferences and disabled JavaScript fall back to normal HTML.
- Run `node test.mjs` to validate HTML routes, canonical, structured data, robots and sitemap.
- From this directory use `npx wrangler deploy` in an authorized Cloudflare account to publish updates.
- All pages are server-rendered, crawlable and listed in /sitemap.xml.
- /app/ and /demo/ temporarily serve the existing GitHub Pages app and demo. They are excluded from the sitemap and send X-Robots-Tag: noindex. The app proxy forwards no client cookies or authentication headers. Its service worker is restricted to /app/. The original GitHub Pages build must remain published for this to work. A separate static deployment is needed before removing it upstream.
- Browser storage is isolated by domain. Existing web-app users should export from the original domain and import on the new domain if they want to switch.
- If the web app is retired, replace the proxy with a friendly retirement page and remove its marketing links; keep the rest of the site intact.
- Screenshots are from docs/screenshots on the public Cable repository. The website serves and caches them under /images/.
- Update SEO title/descriptions and features as app versions change.
- /move is the guide from GitHub/Obtainium to Google Play; the app's notice links to it.
- /privacy, /support and /delete-data are linked from the App Store, Google Play and the app. Keep their addresses, keep them free of donation links, and update /privacy whenever the app handles data differently (for example cloud sync).
