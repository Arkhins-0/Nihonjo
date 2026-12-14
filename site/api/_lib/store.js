// Where user data lives: Neon Postgres (DATABASE_URL_POOLED). Tables are created on first use.
//
//   sync_backups  one row per user: the backup file (data.zip) and its version info
//   feedback      messages sent from the app
//   league_members  who opted in to the weekly league
//   league_entries  one row per member per week: their league that week, points, first name and photo
//   user_profiles   a name and photo the user chose on the account page (photo bytes kept here, like backups)
//
// Replacing a backup is a single-row upsert, so a failed upload never leaves a half-written backup.

import pg from "pg";
import { auth } from "./firebase.js";
import { pickLeague } from "./league.js";

let pool;
let ready;

function db() {
  // DATABASE_URL_POOLED is the name on the hosting; the older names still work, so a local .env needs no change.
  const url = process.env.DATABASE_URL_POOLED || process.env.DATABASE_URL || process.env.POSTGRES_URL;
  if (!url) throw new Error("DATABASE_URL_POOLED is not set");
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
    CREATE TABLE IF NOT EXISTS league_members (
      uid       TEXT        PRIMARY KEY,
      joined_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    CREATE TABLE IF NOT EXISTS league_entries (
      week       TEXT        NOT NULL,
      uid        TEXT        NOT NULL,
      league     INTEGER     NOT NULL,
      points     INTEGER     NOT NULL,
      name       TEXT        NOT NULL,
      photo      TEXT,
      updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
      PRIMARY KEY (week, uid)
    );
    CREATE INDEX IF NOT EXISTS league_entries_league ON league_entries (week, league);
    CREATE TABLE IF NOT EXISTS user_profiles (
      uid        TEXT        PRIMARY KEY,
      name       TEXT,
      photo      BYTEA,
      photo_type TEXT,
      photo_id   TEXT        UNIQUE,
      updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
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

  /** The backup only; the account and its sign-in stay. */
  async deleteSyncData(uid) {
    await (await db()).query("DELETE FROM sync_backups WHERE uid = $1", [uid]);
  },

  /** Removes the backup, the league data and the sign-in account itself. */
  async deleteUser(uid) {
    await (await db()).query("DELETE FROM sync_backups WHERE uid = $1", [uid]);
    await (await db()).query("DELETE FROM user_profiles WHERE uid = $1", [uid]);
    await postgresStore.leagueLeave(uid);
    await auth().deleteUser(uid).catch((e) => {
      if (e?.code !== "auth/user-not-found") throw e;
    });
  },

  // ------------------------------------------------------------ profile (name and photo)

  /** The chosen name and photo id: { name, photoId }, or null when nothing was chosen. */
  async getUserProfile(uid) {
    const { rows } = await (await db()).query("SELECT name, photo_id FROM user_profiles WHERE uid = $1", [uid]);
    if (!rows.length) return null;
    return { name: rows[0].name || null, photoId: rows[0].photo_id || null };
  },

  /** [name] null removes the chosen name. */
  async setUserName(uid, name) {
    await (await db()).query(
      `INSERT INTO user_profiles (uid, name) VALUES ($1, $2)
       ON CONFLICT (uid) DO UPDATE SET name = EXCLUDED.name, updated_at = now()`, [uid, name]);
  },

  async setUserPhoto(uid, data, type, photoId) {
    await (await db()).query(
      `INSERT INTO user_profiles (uid, photo, photo_type, photo_id) VALUES ($1, $2, $3, $4)
       ON CONFLICT (uid) DO UPDATE SET photo = EXCLUDED.photo, photo_type = EXCLUDED.photo_type,
         photo_id = EXCLUDED.photo_id, updated_at = now()`, [uid, data, type, photoId]);
  },

  async deleteUserPhoto(uid) {
    await (await db()).query(
      "UPDATE user_profiles SET photo = NULL, photo_type = NULL, photo_id = NULL, updated_at = now() WHERE uid = $1", [uid]);
  },

  /** A photo by its public id: { data, type }, or null. */
  async getUserPhoto(photoId) {
    const { rows } = await (await db()).query(
      "SELECT photo, photo_type FROM user_profiles WHERE photo_id = $1 AND photo IS NOT NULL", [photoId]);
    return rows.length ? { data: rows[0].photo, type: rows[0].photo_type } : null;
  },

  /** A new name or photo shows in this week's league at once, if the user is in it. */
  async leagueUpdateProfile(week, uid, name, photo) {
    await (await db()).query(
      "UPDATE league_entries SET name = $3, photo = $4, updated_at = now() WHERE week = $1 AND uid = $2",
      [week, uid, name, photo]);
  },

  // ------------------------------------------------------------ weekly league

  async leagueJoin(uid) {
    await (await db()).query("INSERT INTO league_members (uid) VALUES ($1) ON CONFLICT (uid) DO NOTHING", [uid]);
  },

  async leagueIsMember(uid) {
    const { rows } = await (await db()).query("SELECT 1 FROM league_members WHERE uid = $1", [uid]);
    return rows.length > 0;
  },

  /** Leaving removes everything the league kept: the opt-in and every week's row. */
  async leagueLeave(uid) {
    const pool = await db();
    await pool.query("DELETE FROM league_entries WHERE uid = $1", [uid]);
    await pool.query("DELETE FROM league_members WHERE uid = $1", [uid]);
  },

  /**
   * Saves this week's points. A member's first points of a week place them in a league with room;
   * later ones replace the points with the app's latest count (lower too: deleted progress takes
   * its reviews away; the app syncs when it opens, so devices agree), the name and the photo.
   * Weeks before last week are cleared out.
   */
  async leagueSubmit({ week, oldestWeek, uid, points, name, photo }) {
    const client = await (await db()).connect();
    try {
      await client.query("BEGIN");
      // One placement at a time per week, so two newcomers can't both take a league's last place.
      await client.query("SELECT pg_advisory_xact_lock(hashtext($1))", [`league:${week}`]);
      const updated = await client.query(
        `UPDATE league_entries SET points = $3, name = $4, photo = $5, updated_at = now()
         WHERE week = $1 AND uid = $2`, [week, uid, points, name, photo]);
      if (!updated.rowCount) {
        const { rows } = await client.query(
          "SELECT league, COUNT(*)::int AS members FROM league_entries WHERE week = $1 GROUP BY league", [week]);
        await client.query(
          "INSERT INTO league_entries (week, uid, league, points, name, photo) VALUES ($1, $2, $3, $4, $5, $6)",
          [week, uid, pickLeague(rows), points, name, photo]);
      }
      await client.query("DELETE FROM league_entries WHERE week < $1", [oldestWeek]);
      await client.query("COMMIT");
    } catch (e) {
      await client.query("ROLLBACK").catch(() => {});
      throw e;
    } finally {
      client.release();
    }
  },

  /** Everyone in the user's league this week: [{ uid, name, photo, points }], or [] before their first points. */
  async leagueRows(week, uid) {
    const { rows } = await (await db()).query(
      `SELECT e.uid, e.name, e.photo, e.points FROM league_entries e
       JOIN league_entries mine ON mine.week = e.week AND mine.league = e.league
       WHERE e.week = $1 AND mine.uid = $2`, [week, uid]);
    return rows;
  },
};
