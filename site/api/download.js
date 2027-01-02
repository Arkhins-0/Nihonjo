// GET /download/<file> (rewritten to /api/download?file=<file>) → the file from the latest
// GitHub release, so a download button starts the download straight from nihonjo.arkhins.com.
//
//   file: apk | msi | win-zip | dmg-arm | dmg-intel | appimage
//
// Release file names carry the version (Nihonjo-1.0.0.msi), so the latest release is looked up
// and the browser is redirected to that file. GitHub sends it as an attachment, so the browser
// downloads it and stays on the page. With no release or no such file yet, it goes back to the
// downloads page, which says the file isn't out yet.
//
// win-zip is the Windows app written for Windows (Nihonjo-Windows-0.1.0.zip). It has its own version
// and is added to a release by hand, so when the latest release doesn't hold it yet, the newest
// older release that does is used.
import { route } from "./_lib/http.js";

const REPO = "Arkhins-0/Nihonjo";

// Matches the names .github/workflows/build-all.yml gives each file.
export const MATCHERS = {
  "apk": (n) => /\.apk$/i.test(n) && !/debug/i.test(n),
  "msi": (n) => /\.msi$/i.test(n),
  "win-zip": (n) => /windows.*\.zip$/i.test(n),
  "dmg-arm": (n) => /-arm.*\.dmg$/i.test(n),
  "dmg-intel": (n) => /-intel.*\.dmg$/i.test(n),
  "appimage": (n) => /\.appimage$/i.test(n),
};

// One function instance serves many clicks; GitHub allows 60 unauthenticated API calls an hour.
const CACHE_MS = 5 * 60 * 1000;
let cached = null; // { at, assets }

async function latestAssets() {
  if (cached && Date.now() - cached.at < CACHE_MS) return cached.assets;
  const res = await fetch(`https://api.github.com/repos/${REPO}/releases/latest`, {
    headers: { "Accept": "application/vnd.github+json", "User-Agent": "nihonjo-site" },
  });
  // 404 means there is no full release yet (pre-releases don't count as latest).
  const assets = res.ok ? ((await res.json()).assets || []) : res.status === 404 ? [] : null;
  if (assets === null) throw new Error(`GitHub API ${res.status}`);
  cached = { at: Date.now(), assets };
  return assets;
}

// Files that may be missing from the latest release and are then taken from an older one.
const KEPT_FROM_OLDER = new Set(["win-zip"]);
let cachedOlder = null; // { at, assets }

// The files of the recent full releases, newest release first.
async function recentAssets() {
  if (cachedOlder && Date.now() - cachedOlder.at < CACHE_MS) return cachedOlder.assets;
  const res = await fetch(`https://api.github.com/repos/${REPO}/releases?per_page=100`, {
    headers: { "Accept": "application/vnd.github+json", "User-Agent": "nihonjo-site" },
  });
  if (!res.ok) throw new Error(`GitHub API ${res.status}`);
  const assets = fullReleaseAssets(await res.json());
  cachedOlder = { at: Date.now(), assets };
  return assets;
}

export function fullReleaseAssets(releases) {
  return releases.filter((r) => !r.draft && !r.prerelease).flatMap((r) => r.assets || []);
}

export function pickAsset(assets, file) {
  const match = MATCHERS[file];
  return match ? assets.find((a) => match(a.name)) || null : null;
}

function redirect(res, location, cacheSeconds) {
  res.statusCode = 302;
  res.setHeader("Location", location);
  // Let Vercel's edge reuse the answer for a few minutes; a new release shows up soon after.
  res.setHeader("Cache-Control", cacheSeconds ? `public, s-maxage=${cacheSeconds}, max-age=0` : "no-store");
  res.end();
}

export default route(["GET", "HEAD"], async (req, res) => {
  const file = new URL(req.url, "http://localhost").searchParams.get("file") || "";
  if (!MATCHERS[file]) return redirect(res, "/downloads/", 0);

  let assets;
  try {
    assets = await latestAssets();
  } catch {
    // GitHub unreachable or rate-limited: the release page still works.
    return redirect(res, `https://github.com/${REPO}/releases/latest`, 0);
  }

  let asset = pickAsset(assets, file);
  if (!asset && KEPT_FROM_OLDER.has(file)) {
    try {
      asset = pickAsset(await recentAssets(), file);
    } catch {
      return redirect(res, `https://github.com/${REPO}/releases`, 0);
    }
  }
  if (!asset) return redirect(res, `/downloads/?soon=${encodeURIComponent(file)}`, 60);
  redirect(res, asset.browser_download_url, 300);
});
