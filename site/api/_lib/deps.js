// The two outside services the routes use. The local tests swap them for fakes.

import { HttpError } from "./http.js";

const deps = {
  verifyIdToken: async (token) => (await import("./firebase.js")).verifyIdToken(token),
  store: null, // loaded on first use, so routes that don't need the database never load it
};

export function setDeps(overrides) {
  Object.assign(deps, overrides);
}

export async function store() {
  if (!deps.store) deps.store = (await import("./store.js")).postgresStore;
  return deps.store;
}

/** The signed-in user from "Authorization: Bearer <Firebase ID token>", or 401. */
export async function requireUser(req) {
  const header = req.headers["authorization"] || "";
  const match = /^Bearer\s+(.+)$/i.exec(header);
  if (!match) throw new HttpError(401, "Sign in required");
  return deps.verifyIdToken(match[1].trim());
}
