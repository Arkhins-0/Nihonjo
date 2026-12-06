// firebase-admin set up once per function instance, from the FIREBASE_SERVICE_ACCOUNT
// environment variable (the service account key JSON, raw or base64-encoded).

import { cert, getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { HttpError } from "./http.js";

export function serviceAccount() {
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT;
  if (!raw) throw new Error("FIREBASE_SERVICE_ACCOUNT is not set");
  const text = raw.trim().startsWith("{") ? raw : Buffer.from(raw, "base64").toString("utf8");
  return JSON.parse(text);
}

function app() {
  if (getApps().length) return getApps()[0];
  return initializeApp({ credential: cert(serviceAccount()) });
}

export const auth = () => getAuth(app());

/** Checks a Firebase ID token; returns { uid, email }. */
export async function verifyIdToken(token) {
  try {
    // checkRevoked also asks Firebase whether the account still exists and is enabled.
    // Without it a deleted account's token kept working until it expired (up to an hour),
    // so the app still showed the account as signed in after it was deleted.
    const decoded = await auth().verifyIdToken(token, true);
    return { uid: decoded.uid, email: decoded.email || "" };
  } catch (error) {
    // Expired/revoked/garbage tokens: 401 makes the app refresh its token and retry.
    if (String(error?.code || "").startsWith("auth/")) throw new HttpError(401, "Invalid or expired sign-in");
    throw error;
  }
}

/**
 * The name and photo on the account (from Google sign-in), the ways it can sign in and whether its
 * email is checked; read here rather than taken from the app.
 */
export async function getProfile(uid) {
  const user = await auth().getUser(uid);
  return {
    displayName: user.displayName || "",
    photoURL: user.photoURL || "",
    providers: (user.providerData || []).map((p) => p.providerId),
    emailVerified: Boolean(user.emailVerified),
  };
}
