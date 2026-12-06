// The name and photo a user is shown with: what they chose on the account page first,
// then what Google gave the account. Shared by user/info, user/name, user/photo and the league.
import { randomBytes } from "node:crypto";
import { now, profileOf, store } from "./deps.js";
import { HttpError } from "./http.js";
import { firstName, photoUrl, weekKey } from "./league.js";

export const PHOTO_BASE = "https://nihonjo.arkhins.com/api/v2/user/photo?id=";
export const MAX_PHOTO_BYTES = 300_000;

/** { name, photo, customName, providers, emailVerified }; name is "" when there is none. */
export async function resolveProfile(uid) {
  const db = await store();
  const [account, chosen] = await Promise.all([profileOf(uid), db.getUserProfile(uid)]);
  const name = chosen?.name || String(account.displayName || "").trim();
  const photo = chosen?.photoId ? PHOTO_BASE + chosen.photoId : photoUrl(account.photoURL);
  return {
    name,
    photo,
    customName: Boolean(chosen?.name),
    providers: Array.isArray(account.providers) ? account.providers : [],
    emailVerified: Boolean(account.emailVerified),
  };
}

/** What GET user/info answers, also the answer to every profile change. */
export async function userInfo(user) {
  const p = await resolveProfile(user.uid);
  return {
    email: user.email,
    subscription: true, // only read by app builds from before it was removed; sync is free
    subscriptionDue: null,
    name: p.name,
    photo: p.photo,
    providers: p.providers,
    emailVerified: p.emailVerified,
    customName: p.customName,
  };
}

/** The name and photo for the league table: never the email, "Learner" without a name. */
export async function leagueProfile(uid) {
  const p = await resolveProfile(uid);
  return { name: firstName(p.name), photo: p.photo };
}

/** After a change, this week's league row (if any) shows the new name and photo. */
export async function refreshLeagueRow(uid) {
  const { name, photo } = await leagueProfile(uid);
  await (await store()).leagueUpdateProfile(weekKey(now()), uid, name, photo);
}

/** Letters of any script, digits, spaces, _ - . ; 2 to 24 characters. Empty means "remove". */
export function checkName(value) {
  if (typeof value !== "string") throw new HttpError(400, "name must be text");
  const name = value.trim().replace(/\s+/g, " ");
  if (!name) return null;
  const length = [...name].length;
  if (length < 2 || length > 24) throw new HttpError(400, "A name is 2 to 24 characters");
  if (!/^[\p{L}\p{M}\p{N} _.\-]+$/u.test(name)) throw new HttpError(400, "Use letters, numbers, spaces, _ - or .");
  return name;
}

/** The image type from its first bytes (JPEG, PNG or WebP), or null. */
export function imageType(data) {
  if (data.length >= 3 && data[0] === 0xff && data[1] === 0xd8 && data[2] === 0xff) return "image/jpeg";
  if (data.length >= 4 && data[0] === 0x89 && data[1] === 0x50 && data[2] === 0x4e && data[3] === 0x47) return "image/png";
  if (data.length >= 12 && data.subarray(0, 4).toString("latin1") === "RIFF" && data.subarray(8, 12).toString("latin1") === "WEBP") return "image/webp";
  return null;
}

export const newPhotoId = () => randomBytes(16).toString("base64url");

/**
 * An email-and-password account changes its name or photo only once its email is confirmed
 * (Google accounts are confirmed by Google). 403 otherwise.
 */
export async function requireConfirmed(uid) {
  const p = await resolveProfile(uid);
  const emailOnly = p.providers.includes("password") && !p.providers.includes("google.com");
  if (emailOnly && !p.emailVerified) throw new HttpError(403, "Confirm your email first: open the link we sent you");
}
