// Local tests for the API routes: in-memory store and fake sign-in, no Firebase needed.
//   cd website && node test/run.mjs

import assert from "node:assert/strict";
import { Readable } from "node:stream";
import { setDeps } from "../api/_lib/deps.js";
import { HttpError } from "../api/_lib/http.js";
import { parseMultipart } from "../api/_lib/multipart.js";

// ---------------------------------------------------------------- fakes

const users = new Map(); // uid -> { email, sync, data }
const feedback = [];
setDeps({
  verifyIdToken: async (token) => {
    if (token === "token-alice") return { uid: "alice", email: "alice@example.com" };
    throw new HttpError(401, "Invalid or expired sign-in");
  },
  store: {
    async getSyncInfo(uid) { return users.get(uid)?.sync ?? null; },
    async getSyncData(uid) { return users.get(uid)?.data ?? null; },
    async getSyncBackup(uid) {
      const u = users.get(uid);
      return u?.sync && u?.data ? { info: u.sync, data: u.data } : null;
    },
    async putSyncData(uid, email, info, data) { users.set(uid, { email, sync: info, data }); },
    async addFeedback(entry) { feedback.push(entry); },
    async deleteUser(uid) { users.delete(uid); },
    async deleteSyncData(uid) { const u = users.get(uid); if (u) { delete u.sync; delete u.data; } },
  },
});

async function call(route, { method = "GET", token, headers = {}, body } = {}) {
  const handler = (await import(`../api/${route}.js`)).default;
  const req = Readable.from(body === undefined ? [] : [Buffer.isBuffer(body) ? body : Buffer.from(body)]);
  req.method = method;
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
  assert.deepEqual(JSON.parse(res.body), { email: "alice@example.com", subscription: true, subscriptionDue: null });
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

test("user/delete removes the backup", async () => {
  assert.equal((await call("v2/user/delete", { method: "POST", token: "token-alice" })).statusCode, 200);
  assert.equal((await call("v2/sync/info", { token: "token-alice" })).statusCode, 204);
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
