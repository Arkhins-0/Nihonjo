// Local tests for the API routes: in-memory store and fake sign-in, no Firebase needed.
//   cd website && node test/run.mjs

import assert from "node:assert/strict";
import { Readable } from "node:stream";
import { setDeps } from "../api/_lib/deps.js";
import { HttpError } from "../api/_lib/http.js";
import { parseMultipart } from "../api/_lib/multipart.js";
import { fullReleaseAssets, pickAsset } from "../api/download.js";
import { capPoints, firstName, MAX_POINTS, photoUrl, pickLeague, standings, weekEnd, weekKey } from "../api/_lib/league.js";

// ---------------------------------------------------------------- fakes

const users = new Map(); // uid -> { email, sync, data }
const feedback = [];
const leagueMembers = new Set();
const leagueEntries = []; // { week, uid, league, points, name, photo }
const profiles = new Map([
  ["alice", { displayName: "Alice  Liddell", photoURL: "https://example.com/alice.jpg", providers: ["google.com"], emailVerified: true }],
  ["bob", { displayName: "", photoURL: "", providers: ["password"], emailVerified: true }],
  ["carol", { displayName: "", photoURL: "", providers: ["password"], emailVerified: false }],
]);
const userProfiles = new Map(); // uid -> { name, photo, photoType, photoId }
let clock = new Date("2026-12-09T12:00:00Z"); // a Wednesday in 2026-W50
setDeps({
  // "token-<uid>" signs in as <uid>, so the league tests can have many learners.
  verifyIdToken: async (token) => {
    const match = /^token-(\w+)$/.exec(token);
    if (match) return { uid: match[1], email: `${match[1]}@example.com` };
    throw new HttpError(401, "Invalid or expired sign-in");
  },
  getProfile: async (uid) => profiles.get(uid) ?? { displayName: "", photoURL: "", providers: [], emailVerified: false },
  now: () => clock,
  store: {
    async getSyncInfo(uid) { return users.get(uid)?.sync ?? null; },
    async getSyncData(uid) { return users.get(uid)?.data ?? null; },
    async getSyncBackup(uid) {
      const u = users.get(uid);
      return u?.sync && u?.data ? { info: u.sync, data: u.data } : null;
    },
    async putSyncData(uid, email, info, data) { users.set(uid, { email, sync: info, data }); },
    async addFeedback(entry) { feedback.push(entry); },
    async deleteUser(uid) { users.delete(uid); userProfiles.delete(uid); await this.leagueLeave(uid); },
    async getUserProfile(uid) {
      const p = userProfiles.get(uid);
      return p ? { name: p.name ?? null, photoId: p.photoId ?? null } : null;
    },
    async setUserName(uid, name) { userProfiles.set(uid, { ...userProfiles.get(uid), name }); },
    async setUserPhoto(uid, data, photoType, photoId) { userProfiles.set(uid, { ...userProfiles.get(uid), photo: data, photoType, photoId }); },
    async deleteUserPhoto(uid) { const p = userProfiles.get(uid); if (p) { p.photo = null; p.photoType = null; p.photoId = null; } },
    async getUserPhoto(photoId) {
      for (const p of userProfiles.values()) if (p.photoId === photoId && p.photo) return { data: p.photo, type: p.photoType };
      return null;
    },
    async leagueUpdateProfile(week, uid, name, photo) {
      const e = leagueEntries.find((x) => x.week === week && x.uid === uid);
      if (e) Object.assign(e, { name, photo });
    },
    async deleteSyncData(uid) { const u = users.get(uid); if (u) { delete u.sync; delete u.data; } },
    async leagueJoin(uid) { leagueMembers.add(uid); },
    async leagueIsMember(uid) { return leagueMembers.has(uid); },
    async leagueLeave(uid) {
      leagueMembers.delete(uid);
      for (let i = leagueEntries.length - 1; i >= 0; i--) if (leagueEntries[i].uid === uid) leagueEntries.splice(i, 1);
    },
    async leagueSubmit({ week, oldestWeek, uid, points, name, photo }) {
      const mine = leagueEntries.find((e) => e.week === week && e.uid === uid);
      if (mine) Object.assign(mine, { points, name, photo });
      else {
        const counts = new Map();
        for (const e of leagueEntries) if (e.week === week) counts.set(e.league, (counts.get(e.league) ?? 0) + 1);
        const league = pickLeague([...counts].map(([l, members]) => ({ league: l, members })));
        leagueEntries.push({ week, uid, league, points, name, photo });
      }
      for (let i = leagueEntries.length - 1; i >= 0; i--) if (leagueEntries[i].week < oldestWeek) leagueEntries.splice(i, 1);
    },
    async leagueRows(week, uid) {
      const mine = leagueEntries.find((e) => e.week === week && e.uid === uid);
      return mine ? leagueEntries.filter((e) => e.week === week && e.league === mine.league) : [];
    },
  },
});

async function call(route, { method = "GET", token, headers = {}, body, url } = {}) {
  const handler = (await import(`../api/${route}.js`)).default;
  const req = Readable.from(body === undefined ? [] : [Buffer.isBuffer(body) ? body : Buffer.from(body)]);
  req.method = method;
  req.url = url ?? `/api/${route}`;
  req.headers = { ...headers, ...(token ? { authorization: `Bearer ${token}` } : {}) };
  const res = {
    statusCode: 200, headers: {}, body: Buffer.alloc(0),
    setHeader(k, v) { this.headers[k.toLowerCase()] = v; },
    end(b) { this.body = b ? Buffer.from(b) : Buffer.alloc(0); },
  };
  await handler(req, res);
  return res;
}

/** A multipart body the way the app's Ktor client writes it (Content-Disposition twice on the file part). */
function ktorMultipart(infoJson, data, boundary = "a1b2c3-ktor-boundary") {
  const head = (lines) => Buffer.from(lines.join("\r\n") + "\r\n\r\n");
  const body = Buffer.concat([
    Buffer.from(`--${boundary}\r\n`),
    head(["Content-Disposition: form-data; name=info", "Content-Length: " + Buffer.byteLength(infoJson)]),
    Buffer.from(infoJson), Buffer.from(`\r\n--${boundary}\r\n`),
    head(["Content-Disposition: form-data; name=data", 'Content-Disposition: filename="data.zip"']),
    data, Buffer.from(`\r\n--${boundary}--\r\n`),
  ]);
  return { body, contentType: `multipart/form-data; boundary=${boundary}` };
}

/** What ApplyRemoteSyncDataUseCase does: readInt, readShort, that many bytes of JSON, the rest is the zip. */
function readLikeTheApp(body) {
  body.readInt32BE(0);                     // jsonLength (logged, unused)
  const jsonBytes = body.readInt16BE(4);   // jsonLengthBytes
  const info = JSON.parse(body.subarray(6, 6 + jsonBytes).toString("utf8"));
  return { info, zip: body.subarray(6 + jsonBytes) };
}

// ---------------------------------------------------------------- tests

const tests = [];
const test = (name, fn) => tests.push([name, fn]);

test("signed-out requests get 401 with a Bearer challenge", async () => {
  for (const r of ["v2/user/info", "v2/user/id", "v2/sync/info", "v2/sync/get"]) {
    const res = await call(r);
    assert.equal(res.statusCode, 401, r);
    assert.match(res.headers["www-authenticate"], /^Bearer/);
  }
  assert.equal((await call("v2/user/info", { token: "garbage" })).statusCode, 401);
});

test("user/info reports every signed-in user as subscribed (sync is free)", async () => {
  const res = await call("v2/user/info", { token: "token-alice" });
  assert.equal(res.statusCode, 200);
  assert.deepEqual(JSON.parse(res.body), {
    email: "alice@example.com", subscription: true, subscriptionDue: null,
    name: "Alice  Liddell", photo: "https://example.com/alice.jpg", providers: ["google.com"], emailVerified: true, customName: false,
  });
});

test("user/id returns the uid as text", async () => {
  const res = await call("v2/user/id", { token: "token-alice" });
  assert.equal(res.body.toString(), "alice");
});

test("sync/info is 204 before the first upload", async () => {
  assert.equal((await call("v2/sync/info", { token: "token-alice" })).statusCode, 204);
});

test("sync/update stores a Ktor-style upload; info and get return it", async () => {
  const zip = Buffer.from([0x50, 0x4b, 0x03, 0x04, 0x0d, 0x0a, 0x2d, 0x2d, 0xff, 0x00, 0x0d, 0x0a]); // CRLF and -- inside data
  const info = { dataId: "local-1", dataVersion: 11, dataTimestamp: 1764660000000 };
  const { body, contentType } = ktorMultipart(JSON.stringify(info), zip);
  const up = await call("v2/sync/update", { method: "POST", token: "token-alice", headers: { "content-type": contentType }, body });
  assert.equal(up.statusCode, 200, up.body.toString());

  const got = await call("v2/sync/info", { token: "token-alice" });
  assert.deepEqual(JSON.parse(got.body), info);
  const data = await call("v2/sync/get", { token: "token-alice" });
  assert.deepEqual(readLikeTheApp(data.body), { info, zip });
});

test("sync/update rejects bad input", async () => {
  const bad = ktorMultipart('{"dataId": 5}', Buffer.from("x"));
  const r1 = await call("v2/sync/update", { method: "POST", token: "token-alice", headers: { "content-type": bad.contentType }, body: bad.body });
  assert.equal(r1.statusCode, 400);
  const r2 = await call("v2/sync/update", { method: "POST", token: "token-alice", headers: { "content-type": "application/json" }, body: "{}" });
  assert.equal(r2.statusCode, 400);
  assert.equal((await call("v2/sync/update", { token: "token-alice" })).statusCode, 405);
});

test("multipart parser handles quoted names and a quoted boundary", () => {
  const b = "XyZ";
  const body = Buffer.from(`--${b}\r\nContent-Disposition: form-data; name="info"\r\n\r\n{}\r\n--${b}\r\n` +
    `Content-Disposition: form-data; name="data"; filename="data.zip"\r\nContent-Type: application/zip\r\n\r\nABC\r\n--${b}--\r\n`);
  const parts = parseMultipart(body, `multipart/form-data; boundary="${b}"`);
  assert.deepEqual(parts.map((p) => [p.name, p.filename, p.data.toString()]), [["info", null, "{}"], ["data", "data.zip", "ABC"]]);
});

test("feedback is stored without sign-in; empty text is refused", async () => {
  const ok = await call("v2/feedback", { method: "POST", headers: { "content-type": "application/json" },
    body: JSON.stringify({ topic: "Bug", text: " crashes on start ", user: { platform: "android" } }) });
  assert.equal(ok.statusCode, 200);
  assert.deepEqual(feedback.at(-1), { topic: "Bug", text: "crashes on start", user: { platform: "android" } });
  const empty = await call("v2/feedback", { method: "POST", body: JSON.stringify({ topic: "x", text: "" }) });
  assert.equal(empty.statusCode, 400);
});

test("donations is an empty list", async () => {
  assert.deepEqual(JSON.parse((await call("v2/donations")).body), []);
});

test("sync/delete removes only the backup", async () => {
  assert.equal((await call("v2/sync/delete", { method: "POST", token: "token-alice" })).statusCode, 200);
  assert.equal((await call("v2/sync/info", { token: "token-alice" })).statusCode, 204);
  assert.equal((await call("v2/user/info", { token: "token-alice" })).statusCode, 200);
  assert.equal((await call("v2/sync/delete", { method: "POST" })).statusCode, 401);
});

// ---------------------------------------------------------------- weekly league

const json = (res) => JSON.parse(res.body.toString());
const sendPoints = (uid, points, week = weekKey(clock)) => call("v2/league/points", {
  method: "POST", token: `token-${uid}`, headers: { "content-type": "application/json" }, body: JSON.stringify({ week, points }),
});

test("downloads: each button finds its release file; the Windows zip may come from an older full release", () => {
  const latest = [
    { name: "Nihonjo-1.2.0.0.msi" }, { name: "nihonjo-release.apk" }, { name: "Nihonjo-arm-1.2.0.0.dmg" },
    { name: "Nihonjo-intel-1.2.0.0.dmg" }, { name: "Nihonjo-x86_64.AppImage" }, { name: "SHA256SUMS" },
  ];
  assert.equal(pickAsset(latest, "msi").name, "Nihonjo-1.2.0.0.msi");
  assert.equal(pickAsset(latest, "apk").name, "nihonjo-release.apk");
  assert.equal(pickAsset(latest, "win-zip"), null);
  assert.equal(pickAsset(latest, "nothing"), null);
  const older = fullReleaseAssets([
    { assets: latest },
    { prerelease: true, assets: [{ name: "Nihonjo-Windows-0.3.0.zip" }] },
    { draft: true, assets: [{ name: "Nihonjo-Windows-0.4.0.zip" }] },
    { assets: [{ name: "Nihonjo-1.1.0.0.msi" }, { name: "Nihonjo-Windows-0.1.0.zip" }] },
  ]);
  assert.equal(pickAsset(older, "win-zip").name, "Nihonjo-Windows-0.1.0.zip");
  assert.equal(pickAsset(older, "msi").name, "Nihonjo-1.2.0.0.msi");
});

test("week keys are ISO weeks, Monday to Sunday in UTC", () => {
  assert.equal(weekKey(new Date("2026-12-07T00:00:00Z")), "2026-W50"); // Monday
  assert.equal(weekKey(new Date("2026-12-13T23:59:59Z")), "2026-W50"); // Sunday
  assert.equal(weekKey(new Date("2026-12-14T00:00:00Z")), "2026-W51");
  assert.equal(weekKey(new Date("2027-01-01T12:00:00Z")), "2026-W53"); // a Friday: still 2026's last week
  assert.equal(weekKey(new Date("2025-12-29T12:00:00Z")), "2026-W01"); // a Monday: already 2026's first week
  assert.equal(weekEnd(new Date("2026-12-09T12:00:00Z")), Date.parse("2026-12-14T00:00:00Z"));
  assert.equal(weekEnd(new Date("2026-12-13T23:00:00Z")), Date.parse("2026-12-14T00:00:00Z"));
  assert.equal(weekEnd(new Date("2026-12-14T00:00:00Z")), Date.parse("2026-12-21T00:00:00Z"));
});

test("points are capped, names cut to the first word, photos https only", () => {
  assert.equal(capPoints(12.7), 12);
  assert.equal(capPoints(-5), 0);
  assert.equal(capPoints(10 ** 9), MAX_POINTS);
  assert.throws(() => capPoints("12"), HttpError);
  assert.equal(firstName("  Alice  Liddell "), "Alice");
  assert.equal(firstName(""), "Learner");
  assert.equal(firstName(null), "Learner");
  assert.equal(photoUrl("https://example.com/a.jpg"), "https://example.com/a.jpg");
  assert.equal(photoUrl("javascript:alert(1)"), null);
});

test("a newcomer takes the first league with room, else a new one", () => {
  assert.equal(pickLeague([]), 1);
  assert.equal(pickLeague([{ league: 1, members: 12 }]), 1);
  assert.equal(pickLeague([{ league: 1, members: 30 }]), 2);
  assert.equal(pickLeague([{ league: 2, members: 29 }, { league: 1, members: 30 }]), 2);
  assert.equal(pickLeague([{ league: 1, members: 30 }, { league: 2, members: 30 }]), 3);
});

test("standings: most points first, ties share a rank, uids stay on the server", () => {
  const rows = [
    { uid: "a", name: "Ann", photo: null, points: 5 },
    { uid: "b", name: "Bo", photo: null, points: 9 },
    { uid: "c", name: "Cy", photo: null, points: 5 },
  ];
  assert.deepEqual(standings(rows, "c"), [
    { rank: 1, name: "Bo", photo: null, points: 9, me: false },
    { rank: 2, name: "Ann", photo: null, points: 5, me: false },
    { rank: 2, name: "Cy", photo: null, points: 5, me: true },
  ]);
});

test("league: signed out is 401; points before joining are refused", async () => {
  assert.equal((await call("v2/league/get")).statusCode, 401);
  assert.equal((await call("v2/league/join", { method: "POST" })).statusCode, 401);
  const before = json(await call("v2/league/get", { token: "token-alice" }));
  assert.equal(before.joined, false);
  assert.deepEqual(before.members, []);
  assert.equal((await sendPoints("alice", 10)).statusCode, 403);
});

test("league: join, send points, see the table with the name and photo from the account", async () => {
  const joined = await call("v2/league/join", { method: "POST", token: "token-alice" });
  assert.equal(joined.statusCode, 200);
  assert.equal(json(joined).joined, true);
  assert.equal(json(joined).week, "2026-W50");
  assert.equal(json(joined).endsAt, Date.parse("2026-12-14T00:00:00Z"));

  const res = await sendPoints("alice", 40);
  assert.equal(res.statusCode, 200, res.body.toString());
  assert.deepEqual(json(res).members, [{ rank: 1, name: "Alice", photo: "https://example.com/alice.jpg", points: 40, me: true }]);

  // The latest count counts, lower too: deleting progress takes its reviews away.
  assert.equal(json(await sendPoints("alice", 25)).members[0].points, 25);
  assert.equal(json(await sendPoints("alice", 0)).members[0].points, 0);
  assert.equal(json(await sendPoints("alice", 99_999)).members[0].points, MAX_POINTS);
});

test("league: only the current week is taken, and points must be a number", async () => {
  assert.equal((await sendPoints("alice", 10, "2026-W49")).statusCode, 409);
  assert.equal((await sendPoints("alice", 10, null)).statusCode, 409);
  assert.equal((await sendPoints("alice", "lots")).statusCode, 400);
});

test("league: fills leagues to 30, then opens a new one; a new week sorts everyone again", async () => {
  for (let i = 1; i <= 40; i++) {
    await call("v2/league/join", { method: "POST", token: `token-l${i}` });
    assert.equal((await sendPoints(`l${i}`, i)).statusCode, 200);
  }
  const first = json(await call("v2/league/get", { token: "token-l1" }));
  assert.equal(first.members.length, 30); // alice and l1 to l29
  assert.equal(first.members.find((m) => m.me).name, "Learner"); // no name on the account
  const last = json(await call("v2/league/get", { token: "token-l40" }));
  assert.equal(last.members.length, 11);
  assert.deepEqual(last.members[0], { rank: 1, name: "Learner", photo: null, points: 40, me: true });

  // Next Monday: nobody is in a league until they send points again.
  clock = new Date("2026-12-14T08:00:00Z");
  assert.deepEqual(json(await call("v2/league/get", { token: "token-l40" })).members, []);
  assert.equal(json(await sendPoints("l40", 3)).members.length, 1);
  assert.equal(leagueEntries.some((e) => e.week === "2026-W50"), true); // last week is kept a while
  clock = new Date("2026-12-21T08:00:00Z");
  await sendPoints("l40", 1);
  assert.equal(leagueEntries.some((e) => e.week === "2026-W50"), false); // older weeks are cleared out
});

test("league: leaving deletes the user's league data", async () => {
  await sendPoints("l39", 7);
  assert.equal(leagueEntries.some((e) => e.uid === "l39"), true);
  assert.equal((await call("v2/league/leave", { method: "POST", token: "token-l39" })).statusCode, 200);
  assert.equal(leagueEntries.some((e) => e.uid === "l39"), false);
  assert.equal(json(await call("v2/league/get", { token: "token-l39" })).joined, false);
  assert.equal((await sendPoints("l39", 7)).statusCode, 403);
});

// ---------------------------------------------------------------- profile: name and photo

const JPEG = Buffer.concat([Buffer.from([0xff, 0xd8, 0xff, 0xe0]), Buffer.alloc(100, 1)]);
const PNG = Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), Buffer.alloc(50, 2)]);
const WEBP = Buffer.concat([Buffer.from("RIFF"), Buffer.alloc(4), Buffer.from("WEBP"), Buffer.alloc(20, 3)]);
const setName = (uid, name) => call("v2/user/name", {
  method: "POST", token: `token-${uid}`, headers: { "content-type": "application/json" }, body: JSON.stringify({ name }),
});
const upload = (uid, data, type = "image/jpeg") => call("v2/user/photo", {
  method: "POST", token: `token-${uid}`, headers: { "content-type": type }, body: data,
});

test("user/info for an email account: no name, no photo, unverified", async () => {
  const info = json(await call("v2/user/info", { token: "token-bob" }));
  assert.deepEqual(info, {
    email: "bob@example.com", subscription: true, subscriptionDue: null,
    name: "", photo: null, providers: ["password"], emailVerified: true, customName: false,
  });
});

test("user/name: any account, 2 to 24 characters, empty resets", async () => {
  // A Google account can pick its own name too; empty goes back to the Google name.
  const google = await setName("alice", "Al");
  assert.equal(google.statusCode, 200, google.body.toString());
  assert.equal(json(google).name, "Al");
  const back = json(await setName("alice", ""));
  assert.equal(back.customName, false);
  assert.match(back.name, /^Alice/);
  assert.equal((await setName("bob", "B")).statusCode, 400);
  assert.equal((await setName("bob", "x".repeat(25))).statusCode, 400);
  assert.equal((await setName("bob", "bob<script>")).statusCode, 400);
  assert.equal((await call("v2/user/name", { method: "POST", token: "token-bob", body: '{"name":5}' })).statusCode, 400);
  const set = await setName("bob", "  たろう  Bob ");
  assert.equal(set.statusCode, 200, set.body.toString());
  assert.equal(json(set).name, "たろう Bob");
  assert.equal(json(set).customName, true);
  const reset = json(await setName("bob", ""));
  assert.equal(reset.name, "");
  assert.equal(reset.customName, false);
  assert.equal((await call("v2/user/name", { method: "POST", body: '{"name":"Bob"}' })).statusCode, 401);
});

test("an email account must confirm its email before changing its name or photo", async () => {
  assert.equal((await setName("carol", "Carol")).statusCode, 403);
  assert.equal((await upload("carol", JPEG)).statusCode, 403);
  assert.equal((await call("v2/user/photo", { method: "DELETE", token: "token-carol" })).statusCode, 403);
  profiles.get("carol").emailVerified = true;
  assert.equal((await setName("carol", "Carol")).statusCode, 200);
});

test("user/photo: upload JPEG/PNG/WebP, serve it publicly, remove it", async () => {
  assert.equal((await upload("bob", Buffer.from("not an image"))).statusCode, 400);
  assert.equal((await upload("bob", Buffer.concat([JPEG, Buffer.alloc(300_000)]))).statusCode, 413);
  for (const [data, type] of [[PNG, "image/png"], [WEBP, "image/webp"], [JPEG, "image/jpeg"]]) {
    const res = await upload("bob", data, type);
    assert.equal(res.statusCode, 200, res.body.toString());
    const photo = json(res).photo;
    assert.match(photo, /^https:\/\/nihonjo\.arkhins\.com\/api\/v2\/user\/photo\?id=[\w-]+$/);
    const got = await call(`v2/user/photo`, { method: "GET", url: photo.slice(photo.indexOf("/api")) });
    assert.equal(got.statusCode, 200);
    assert.equal(got.headers["content-type"], type);
    assert.match(got.headers["cache-control"], /immutable/);
    assert.deepEqual(got.body, data);
  }
  const first = json(await call("v2/user/info", { token: "token-bob" })).photo;
  const second = json(await upload("bob", JPEG)).photo;
  assert.notEqual(first, second); // each upload gets a new address, so caches never show the old one
  assert.equal((await call("v2/user/photo", { method: "GET", url: first.slice(first.indexOf("/api")) })).statusCode, 404);

  const removed = await call("v2/user/photo", { method: "DELETE", token: "token-bob" });
  assert.equal(json(removed).photo, null);
  assert.equal((await call("v2/user/photo", { method: "GET", url: "/api/v2/user/photo?id=nope-nope-nope" })).statusCode, 404);
  assert.equal((await call("v2/user/photo", { method: "POST", body: JPEG })).statusCode, 401);
});

test("a new name and photo show in this week's league at once", async () => {
  await call("v2/league/join", { method: "POST", token: "token-bob" });
  assert.equal(json(await sendPoints("bob", 3)).members.find((m) => m.me).name, "Learner"); // never the email
  await setName("bob", "Bobby Tables");
  const photo = json(await upload("bob", PNG, "image/png")).photo;
  const me = json(await call("v2/league/get", { token: "token-bob" })).members.find((m) => m.me);
  assert.equal(me.name, "Bobby");
  assert.equal(me.photo, photo);
  assert.equal(json(await sendPoints("bob", 4)).members.find((m) => m.me).name, "Bobby"); // and on the next send
});

test("user/delete removes the backup and the league data", async () => {
  clock = new Date("2026-12-22T08:00:00Z");
  await call("v2/league/join", { method: "POST", token: "token-alice" });
  await sendPoints("alice", 5);
  assert.equal((await call("v2/user/delete", { method: "POST", token: "token-alice" })).statusCode, 200);
  assert.equal((await call("v2/sync/info", { token: "token-alice" })).statusCode, 204);
  assert.equal(leagueMembers.has("alice"), false);
  assert.equal(leagueEntries.some((e) => e.uid === "alice"), false);
  await upload("bob", JPEG);
  assert.equal((await call("v2/user/delete", { method: "POST", token: "token-bob" })).statusCode, 200);
  assert.equal(userProfiles.has("bob"), false);
});

let failed = 0;
for (const [name, fn] of tests) {
  try {
    await fn();
    console.log(`  ok   ${name}`);
  } catch (e) {
    failed++;
    console.log(`  FAIL ${name}\n       ${e.message}`);
  }
}
console.log(failed ? `\n${failed} of ${tests.length} failed` : `\nAll ${tests.length} passed`);
process.exit(failed ? 1 : 0);
