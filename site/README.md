# Nihonjo website

The site for **nihonjo.arkhins.com**. Plain HTML, CSS and JavaScript, with no build step: upload this folder as-is to any static host.

| Path | Page |
|---|---|
| `/` | Home: features, platforms, FAQ |
| `/downloads/` | Download links for every platform |
| `/privacy/` | Privacy policy |
| `/account/` | Sign-in for the app, and account deletion |
| `404.html` | Not-found page |

## Preview locally

The pages use paths that start with `/`, so open them through a local server, not by double-clicking the file:

```powershell
cd site
python -m http.server 8080
```

Then open http://localhost:8080.

## Hosting

Any static host works: Cloudflare Pages, Netlify, Vercel or GitHub Pages. Set the output or publish directory to `site`; there is no build command.

- **Domain:** point `nihonjo.arkhins.com` at the host with a `CNAME` DNS record. The host's dashboard shows the target to use.
- **`CNAME` file:** only GitHub Pages reads it. Other hosts ignore it.
- **`/account` without a trailing slash:** the app opens `/account?…`. Static hosts serve `account/index.html` for it or redirect to `/account/`, keeping the query string, so both work.

## Downloads

The buttons point to the latest GitHub release of `Arkhins-0/Nihonjo`. When the page loads, `assets/js/downloads.js` asks GitHub for the latest release and swaps in direct links to each file, plus the version number. Before the first release exists, the buttons open the releases page.

The file matching relies on the names CI produces (`.github/workflows/build-all.yml`): `*.apk`, `*.msi`, `*-arm*.dmg`, `*-intel*.dmg` and `*.AppImage`.

## Account page: setup

The app signs in through this page:

| The app opens | The page then |
|---|---|
| `/account?callbackPort=N` (desktop) | POSTs `{refreshToken, idToken}` to `http://localhost:N/` |
| `/account?deepLinkAuth=true` (Android) | opens `nihonjo://signin?refreshToken=…&idToken=…` |
| `/account?delete=true` | deletes the signed-in Firebase account |

Until it is configured, the page says "Sign-in hasn't been set up". To set it up in the [Firebase console](https://console.firebase.google.com/project/nihonjo-arkhins):

1. **Add a web app:** Project settings → General → Your apps → Add app → Web. Copy `apiKey` and `appId` into `assets/js/firebase-config.js`.
2. **Turn on sign-in methods:** Authentication → Sign-in method → enable **Google** and **Email/Password**.
3. **Authorise the domain:** Authentication → Settings → Authorised domains → add `nihonjo.arkhins.com`. Add `localhost` too, for local testing.

These Firebase values aren't secrets; every Firebase web app sends them to the browser.

Deleting an account (`/account?delete=true`) goes through `/api/v2/user/delete`, which removes the sync
backup and the account together.

## API server (`api/`)

Vercel turns `api/` into serverless functions next to the pages; `api/_lib/` is shared code (never served).

| Path | What |
|---|---|
| `/api/v2/user/info`, `user/id`, `user/delete` | Account, checked with the Firebase ID token (`Authorization: Bearer …`) |
| `/api/v2/sync/info`, `sync/get`, `sync/update` | Progress backup, stored in Neon Postgres (≤ 4.5 MB per upload) |
| `/api/v2/league/join`, `league/leave`, `league/points`, `league/get` | Weekly league (opt-in): this week's points and the league table; leaving deletes the user's league data |
| `/api/v2/feedback`, `donations` | Feedback (stored), donations (empty list) |

**Vercel → Settings → Environment Variables (Production), then redeploy.** `.env.example` lists them:

- `FIREBASE_SERVICE_ACCOUNT`: the whole JSON from Firebase → Project settings → Service accounts →
  **Generate new private key** (checks sign-ins, deletes accounts). Never commit it.
- `DATABASE_URL_POOLED`: the Neon pooled connection string (`DATABASE_URL` is read too, for older setups). Tables (`sync_backups`, `feedback`, `league_members`, `league_entries`) are created on first use.

Tests (no Firebase or database needed): `npm install && npm test`.

## Credits

- Stroke paths in the home page animation are from [KanjiVG](https://kanjivg.tagaini.net/) (CC BY-SA 3.0), taken from the app's own database.
- The style follows the Arkhime house style: true black, rose `#FF4F6D`, Plus Jakarta Sans.
