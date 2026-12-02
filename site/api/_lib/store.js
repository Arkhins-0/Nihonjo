// Where user data lives: Neon Postgres (DATABASE_URL). Tables are created on first use.
//
//   sync_backups  one row per user: the backup file (data.zip) and its version info
//   feedback      messages sent from the app
//
// Replacing a backup is a single-row upsert, so a failed upload never leaves a half-written backup.

import pg from "pg";
import { auth } from "./firebase.js";

let pool;
let ready;

function db() {
  const url = process.env.DATABASE_URL || process.env.POSTGRES_URL;
  if (!url) throw new Error("DATABASE_URL is not set");
  // One connection per function instance; Neon's pooled endpoint handles the fan-out.
  // SSL comes from the connection string (Neon adds sslmode=require).
  pool ??= new pg.Pool({ connectionString: url, max: 1 });
  ready ??= pool.query(`
    CREATE TABLE IF NOT EXISTS sync_backups (
      uid            TEXT PRIMARY KEY,
      email          TEXT,
      data_id        TEXT        NOT NULL,
      data_version   BIGINT      NOT NULL,
      data_timestamp BIGINT,
      data           BYTEA       NOT NULL,
      size           INTEGER     NOT NULL,
      updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    CREATE TABLE IF NOT EXISTS feedback (
      id         BIGSERIAL   PRIMARY KEY,
      topic      TEXT,
      text       TEXT        NOT NULL,
      user_data  JSONB,
      created_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
  `).catch((e) => {
    ready = undefined; // retry table creation on the next request
    throw e;
  });
  return ready.then(() => pool);
}

const toNumber = (v) => (v === null || v === undefined ? null : Number(v)); // BIGINT arrives as text

export const postgresStore = {
  async getSyncInfo(uid) {
    const { rows } = await (await db()).query(
      "SELECT data_id, data_version, data_timestamp FROM sync_backups WHERE uid = $1", [uid]);
    if (!rows.length) return null;
    return { dataId: rows[0].data_id, dataVersion: toNumber(rows[0].data_version), dataTimestamp: toNumber(rows[0].data_timestamp) };
  },

  /** Info and file from one row in one query, so an upload landing in between can't mix them. */
  async getSyncBackup(uid) {
    const { rows } = await (await db()).query(
      "SELECT data_id, data_version, data_timestamp, data FROM sync_backups WHERE uid = $1", [uid]);
    if (!rows.length || !rows[0].data) return null;
    const r = rows[0];
    return {
      info: { dataId: r.data_id, dataVersion: toNumber(r.data_version), dataTimestamp: toNumber(r.data_timestamp) },
      data: r.data,
    };
  },

  async getSyncData(uid) {
    const { rows } = await (await db()).query("SELECT data FROM sync_backups WHERE uid = $1", [uid]);
    return rows.length ? rows[0].data : null;
  },

  async putSyncData(uid, email, info, data) {
    await (await db()).query(
      `INSERT INTO sync_backups (uid, email, data_id, data_version, data_timestamp, data, size, updated_at)
       VALUES ($1, $2, $3, $4, $5, $6, $7, now())
       ON CONFLICT (uid) DO UPDATE SET
         email = EXCLUDED.email, data_id = EXCLUDED.data_id, data_version = EXCLUDED.data_version,
         data_timestamp = EXCLUDED.data_timestamp, data = EXCLUDED.data, size = EXCLUDED.size, updated_at = now()`,
      [uid, email, info.dataId, info.dataVersion, info.dataTimestamp, data, data.length]);
  },

  async addFeedback(entry) {
    await (await db()).query(
      "INSERT INTO feedback (topic, text, user_data) VALUES ($1, $2, $3)",
      [entry.topic, entry.text, JSON.stringify(entry.user || {})]);
  },

  /** Removes the backup and the sign-in account itself. */
  /** The backup only; the account and its sign-in stay. */
  async deleteSyncData(uid) {
    await (await db()).query("DELETE FROM sync_backups WHERE uid = $1", [uid]);
  },

  async deleteUser(uid) {
    await (await db()).query("DELETE FROM sync_backups WHERE uid = $1", [uid]);
    await auth().deleteUser(uid).catch((e) => {
      if (e?.code !== "auth/user-not-found") throw e;
    });
  },
};
