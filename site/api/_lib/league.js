// The weekly league: pure rules shared by the routes, the Postgres store and the tests.
//
// Learners who opt in are put in a league of up to 30 when their first points of a week arrive.
// Leagues belong to one week (Monday to Sunday, UTC), so everyone is sorted again each week.
// The points are the reviews the app counted this week; the app sends its own count.

import { HttpError } from "./http.js";

export const LEAGUE_SIZE = 30;
export const MAX_POINTS = 5000; // far more than a week of real reviews; anything above is capped
const DAY_MS = 86_400_000;

/** The ISO week of [date] in UTC, as "2026-W49". */
export function weekKey(date = new Date()) {
  const day = new Date(Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate()));
  const weekday = day.getUTCDay() || 7; // Monday 1 … Sunday 7
  day.setUTCDate(day.getUTCDate() + 4 - weekday); // the Thursday of this week decides the year
  const yearStart = Date.UTC(day.getUTCFullYear(), 0, 1);
  const week = Math.ceil(((day - yearStart) / DAY_MS + 1) / 7);
  return `${day.getUTCFullYear()}-W${String(week).padStart(2, "0")}`;
}

/** When the week of [date] ends: the next Monday, 00:00 UTC, in milliseconds. */
export function weekEnd(date = new Date()) {
  const weekday = date.getUTCDay() || 7;
  return Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate() + 8 - weekday);
}

/** The key of the week before [date]'s, for clearing out older weeks. */
export function previousWeekKey(date = new Date()) {
  return weekKey(new Date(date.getTime() - 7 * DAY_MS));
}

/** A whole number of points from the app, 0 to MAX_POINTS; anything that isn't a number is refused. */
export function capPoints(value) {
  if (typeof value !== "number" || !Number.isFinite(value)) throw new HttpError(400, "points must be a number");
  return Math.min(MAX_POINTS, Math.max(0, Math.floor(value)));
}

/** Only the first word of the account's name is shown; "Learner" when it has none. */
export function firstName(displayName) {
  const first = String(displayName || "").trim().split(/\s+/)[0] || "";
  return first ? first.slice(0, 40) : "Learner";
}

/** The account photo, if it is an https link; nothing else is shown. */
export function photoUrl(url) {
  return typeof url === "string" && /^https:\/\//i.test(url) && url.length <= 2000 ? url : null;
}

/**
 * Which league a newcomer joins this week: the first one with room, else a new one.
 * [leagues] is [{ league, members }]; league numbers start at 1.
 */
export function pickLeague(leagues, size = LEAGUE_SIZE) {
  const sorted = [...leagues].sort((a, b) => a.league - b.league);
  const open = sorted.find((l) => l.members < size);
  if (open) return open.league;
  return sorted.length ? sorted.at(-1).league + 1 : 1;
}

/**
 * A league's table for the app: most points first, equal points share a rank, and the
 * signed-in user is marked. The uid itself never leaves the server.
 */
export function standings(rows, uid) {
  const sorted = [...rows].sort((a, b) => b.points - a.points || a.name.localeCompare(b.name));
  return sorted.map((row) => ({
    rank: 1 + sorted.filter((other) => other.points > row.points).length,
    name: row.name,
    photo: row.photo || null,
    points: row.points,
    me: row.uid === uid,
  }));
}
