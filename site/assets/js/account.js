// Account page: Firebase sign-in, handing the sign-in to the Nihonjo app, the account's name, photo
// and ways to sign in, and account deletion.
//
// The app opens this page in one of these ways (see AccountScreenContract.kt):
//   /account?callbackPort=N&state=S   desktop: POST {refreshToken, idToken, state} to http://localhost:N/
//   /account?deepLinkAuth=true&state=S  phones: open nihonjo://signin?refreshToken=…&idToken=…&state=S
// "state" is a one-time code the app made when Sign in was tapped. It is handed back untouched,
// and the app refuses a sign-in without its own code, so other pages can't sign it in.
//   /account?delete=true      delete the signed-in account
//   /account                  plain account page

import { firebaseConfig } from "./firebase-config.js";

window.__nihonjoAccountReady = true;

const FIREBASE = "https://www.gstatic.com/firebasejs/11.0.2";
const DEEP_LINK = "nihonjo://signin";

const params = new URLSearchParams(location.search);
const port = Number(params.get("callbackPort"));
const signInState = params.get("state") || "";
const mode =
  Number.isInteger(port) && port > 0 && port < 65536 ? "desktop"
  : params.get("deepLinkAuth") === "true" ? "android"
  : params.get("delete") === "true" ? "delete"
  : "account";

const $ = (id) => document.getElementById(id);
const VIEWS = ["loading", "error", "signin", "account", "continue", "handoff", "delete", "deleted"];

function show(name) {
  for (const v of VIEWS) $("view-" + v).hidden = v !== name;
}

function showError(text) {
  $("error-text").textContent = text;
  show("error");
}

if (!firebaseConfig.apiKey || !firebaseConfig.appId) {
  showError("Sign-in hasn't been set up on this site yet. Please check back later.");
  throw new Error("firebase-config.js: apiKey and appId are empty");
}

let fb;
try {
  const [app, auth] = await Promise.all([
    import(`${FIREBASE}/firebase-app.js`),
    import(`${FIREBASE}/firebase-auth.js`)
  ]);
  fb = { ...app, ...auth };
} catch (e) {
  console.error(e);
  showError("The sign-in service couldn't be loaded. Check your connection or disable content blockers for this page, then reload.");
  throw e;
}

const auth = fb.getAuth(fb.initializeApp(firebaseConfig));
auth.useDeviceLanguage();

// ---------- Sign-in view ----------

const SIGNIN_COPY = {
  desktop: ["Sign in", "Sign in to connect the Nihonjo desktop app."],
  android: ["Sign in", "Sign in to connect the Nihonjo app."],
  delete: ["Delete account", "Sign in to the account you want to delete."],
  account: ["Sign in", "Sign in to your Nihonjo account."]
};

let creating = false; // email form: sign in or create an account
let justSignedIn = false; // signed in on this visit, not from an earlier session
let pendingNote = null; // message for the next time the sign-in view appears

function setSigninMode(create) {
  creating = create;
  $("email-submit").textContent = create ? "Create account" : "Sign in";
  $("mode-toggle").textContent = create ? "I already have an account" : "Create an account";
  $("password").autocomplete = create ? "new-password" : "current-password";
  $("reset-btn").hidden = create;
}

function signinMessage(kind, text) {
  const el = $(kind === "error" ? "signin-error" : "signin-note");
  el.textContent = text || "";
  el.hidden = !text;
}

function showSignin(note) {
  const [title, sub] = SIGNIN_COPY[mode];
  $("signin-title").textContent = title;
  $("signin-sub").textContent = sub;
  signinMessage("error", "");
  signinMessage("note", note || "");
  show("signin");
}

const ERRORS = {
  "auth/invalid-email": "That email address doesn't look right.",
  "auth/missing-password": "Enter your password.",
  "auth/weak-password": "Use a password with at least 6 characters.",
  "auth/email-already-in-use": "There's already an account with this email. Sign in instead.",
  "auth/invalid-credential": "Wrong email or password.",
  "auth/wrong-password": "Wrong email or password.",
  "auth/user-not-found": "There's no account with this email.",
  "auth/user-disabled": "This account has been disabled.",
  "auth/too-many-requests": "Too many attempts. Wait a moment and try again.",
  "auth/popup-blocked": "Your browser blocked the sign-in window. Allow pop-ups for this site and try again.",
  "auth/network-request-failed": "Couldn't connect. Check your internet connection.",
  "auth/unauthorized-domain": "Sign-in isn't enabled for this website yet.",
  "auth/operation-not-allowed": "This sign-in method isn't enabled yet.",
  "auth/credential-already-in-use": "That Google account already belongs to another Nihonjo account.",
  "auth/provider-already-linked": "This way to sign in is already connected.",
  "auth/requires-recent-login": "For your security, sign out and sign in again, then try once more."
};

function errorText(e) {
  return ERRORS[e && e.code] || "Something went wrong. Please try again.";
}

function busy(button, on) {
  button.disabled = on;
}

$("google-btn").addEventListener("click", async () => {
  signinMessage("error", "");
  busy($("google-btn"), true);
  try {
    const provider = new fb.GoogleAuthProvider();
    provider.setCustomParameters({ prompt: "select_account" });
    justSignedIn = true;
    await fb.signInWithPopup(auth, provider);
  } catch (e) {
    justSignedIn = false;
    if (e.code !== "auth/popup-closed-by-user" && e.code !== "auth/cancelled-popup-request") {
      signinMessage("error", errorText(e));
    }
  } finally {
    busy($("google-btn"), false);
  }
});

$("email-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  signinMessage("error", "");
  const email = $("email").value.trim();
  const password = $("password").value;
  busy($("email-submit"), true);
  try {
    justSignedIn = true;
    if (creating) {
      const created = await fb.createUserWithEmailAndPassword(auth, email, password);
      // Firebase sends a link to confirm the address; nothing waits on it.
      fb.sendEmailVerification(created.user).catch((e) => console.error(e));
    } else {
      await fb.signInWithEmailAndPassword(auth, email, password);
    }
  } catch (e) {
    justSignedIn = false;
    signinMessage("error", errorText(e));
  } finally {
    busy($("email-submit"), false);
  }
});

$("mode-toggle").addEventListener("click", () => {
  setSigninMode(!creating);
  signinMessage("error", "");
});

$("reset-btn").addEventListener("click", async () => {
  const email = $("email").value.trim();
  if (!email) {
    signinMessage("error", "Enter your email above, then tap Forgot password again.");
    $("email").focus();
    return;
  }
  try {
    await fb.sendPasswordResetEmail(auth, email);
    signinMessage("error", "");
    signinMessage("note", "If there's an account for " + email + ", we've sent a link to reset its password.");
  } catch (e) {
    signinMessage("error", errorText(e));
  }
});

// ---------- Signed-in views ----------

const PHOTO_BASE = "https://nihonjo.arkhins.com/api/v2/user/photo?id=";
let info = null; // GET /api/v2/user/info for the signed-in user, once loaded

function providersOf(user) {
  return info?.providers || user.providerData.map((p) => p.providerId);
}

/** A call to the site's API as the signed-in user. */
async function api(path, options = {}) {
  const user = auth.currentUser;
  if (!user) throw new Error("Signed out");
  const res = await fetch(path, {
    ...options,
    headers: { ...(options.headers || {}), Authorization: `Bearer ${await user.getIdToken()}` }
  });
  if (!res.ok) throw Object.assign(new Error((await res.text()) || `Server error ${res.status}`), { status: res.status });
  return res.json();
}

async function loadInfo(user) {
  try {
    info = await api("/api/v2/user/info");
  } catch (e) {
    console.error(e);
    info = null; // the page still works from what Firebase knows
  }
  renderAccount(user);
}

function renderAccount(user) {
  const providers = providersOf(user);
  const google = providers.includes("google.com");
  const password = providers.includes("password");
  const name = info?.name || user.displayName || (user.email || "").split("@")[0] || "Signed in";
  const photo = info ? info.photo : user.photoURL;

  document.querySelectorAll("[data-account]").forEach((row) => {
    row.replaceChildren();

    const avatar = document.createElement("div");
    avatar.className = "avatar";
    if (photo) {
      const img = document.createElement("img");
      img.src = photo;
      img.alt = "";
      img.referrerPolicy = "no-referrer";
      avatar.append(img);
    } else {
      avatar.textContent = name.trim().charAt(0).toUpperCase() || "?";
    }

    const who = document.createElement("div");
    who.className = "who";
    const strong = document.createElement("strong");
    strong.textContent = name;
    who.append(strong);
    if (user.email) {
      const email = document.createElement("span");
      email.textContent = user.email;
      who.append(email);
    }
    const tag = document.createElement("span");
    tag.className = "tag";
    tag.textContent = google && password ? "Google + Email" : google ? "Google" : "Email";
    who.append(tag);

    row.append(avatar, who);
  });

  // Confirming the email: only for accounts that sign in with a password.
  const unverified = password && !user.emailVerified && !(info && info.emailVerified);
  document.querySelectorAll("[data-verify]").forEach((el) => { el.hidden = !unverified; });

  // An email account opens its name, photo and sign-in options only once its email is confirmed.
  $("profile-box").hidden = unverified;
  document.querySelectorAll("#view-account .ways").forEach((el) => { el.hidden = unverified; });
  $("password-box").hidden = unverified || !password;
  $("delete-password-field").hidden = !password;

  // Any account can choose its name; left empty, a Google account shows its Google name.
  $("name-form").hidden = false;
  if (document.activeElement !== $("name-input")) $("name-input").value = info?.customName ? info.name : "";
  $("photo-remove").hidden = !(photo && photo.startsWith(PHOTO_BASE));

  $("way-google-on").hidden = !google;
  $("link-google").hidden = google;
  $("way-password-on").hidden = !password;
  $("link-password-form").hidden = password || !user.email;
  $("link-email").textContent = user.email || "";
}

function profileMessage(kind, text) {
  const el = $(kind === "error" ? "profile-error" : "profile-note");
  el.textContent = text || "";
  el.hidden = !text;
}

$("name-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  profileMessage("error", "");
  profileMessage("note", "");
  busy($("name-save"), true);
  try {
    info = await api("/api/v2/user/name", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name: $("name-input").value })
    });
    $("name-input").blur();
    renderAccount(auth.currentUser);
    profileMessage("note", info.customName ? "Name saved." : "Name removed.");
  } catch (e) {
    profileMessage("error", e.status ? e.message : errorText(e));
  } finally {
    busy($("name-save"), false);
  }
});

/** The picked image as a 256×256 JPEG, cut from its middle. */
async function squareJpeg(file) {
  const bitmap = await createImageBitmap(file);
  const side = Math.min(bitmap.width, bitmap.height);
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = 256;
  canvas.getContext("2d").drawImage(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side, 0, 0, 256, 256);
  bitmap.close?.();
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error("Couldn't read that image"))), "image/jpeg", 0.85));
}

$("photo-input").addEventListener("change", async () => {
  const file = $("photo-input").files[0];
  $("photo-input").value = "";
  if (!file) return;
  profileMessage("error", "");
  profileMessage("note", "Uploading…");
  try {
    const blob = await squareJpeg(file);
    info = await api("/api/v2/user/photo", { method: "POST", headers: { "Content-Type": "image/jpeg" }, body: blob });
    renderAccount(auth.currentUser);
    profileMessage("note", "Photo saved.");
  } catch (e) {
    profileMessage("note", "");
    profileMessage("error", e.status ? e.message : "Couldn't use that image. Try a JPEG or PNG photo.");
  }
});

$("photo-remove").addEventListener("click", async () => {
  profileMessage("error", "");
  busy($("photo-remove"), true);
  try {
    info = await api("/api/v2/user/photo", { method: "DELETE" });
    renderAccount(auth.currentUser);
    profileMessage("note", "Photo removed.");
  } catch (e) {
    profileMessage("error", e.status ? e.message : errorText(e));
  } finally {
    busy($("photo-remove"), false);
  }
});

// ---------- Ways to sign in: both open the same account, so no progress moves ----------

function waysError(text) {
  $("ways-error").textContent = text || "";
  $("ways-error").hidden = !text;
}

async function afterLink() {
  await auth.currentUser.reload();
  await loadInfo(auth.currentUser);
}

$("link-google").addEventListener("click", async () => {
  waysError("");
  busy($("link-google"), true);
  try {
    const provider = new fb.GoogleAuthProvider();
    provider.setCustomParameters({ prompt: "select_account" });
    await fb.linkWithPopup(auth.currentUser, provider);
    await afterLink();
  } catch (e) {
    if (e.code !== "auth/popup-closed-by-user" && e.code !== "auth/cancelled-popup-request") waysError(errorText(e));
  } finally {
    busy($("link-google"), false);
  }
});

$("link-password-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  waysError("");
  const user = auth.currentUser;
  busy($("link-password-btn"), true);
  try {
    const credential = fb.EmailAuthProvider.credential(user.email, $("link-password").value);
    await fb.linkWithCredential(user, credential);
    $("link-password").value = "";
    await afterLink();
  } catch (e) {
    waysError(errorText(e));
  } finally {
    busy($("link-password-btn"), false);
  }
});

document.querySelectorAll('[data-action="check-verify"]').forEach((button) =>
  button.addEventListener("click", async () => {
    const user = auth.currentUser;
    if (!user) return;
    busy(button, true);
    try {
      await user.reload();               // Firebase learns the email was confirmed
      await user.getIdToken(true);       // and the server sees it in the next request
      await loadInfo(auth.currentUser);
      if (!auth.currentUser.emailVerified) button.textContent = "Not yet: open the link in the email";
    } catch (e) {
      console.error(e);
    } finally {
      busy(button, false);
    }
  })
);

/** Asks the person to prove it's them again: their password, or Google's pop-up. */
async function confirmItsYou(user, password) {
  const providers = providersOf(user);
  if (providers.includes("password")) {
    if (!password) throw Object.assign(new Error("Enter your password."), { code: "auth/missing-password" });
    await fb.reauthenticateWithCredential(user, fb.EmailAuthProvider.credential(user.email, password));
  } else {
    await fb.reauthenticateWithPopup(user, new fb.GoogleAuthProvider());
  }
}

$("password-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const user = auth.currentUser;
  if (!user) return;
  $("password-error").hidden = true;
  $("password-note").hidden = true;
  busy($("password-save"), true);
  try {
    await confirmItsYou(user, $("current-password").value);
    await fb.updatePassword(user, $("new-password").value);
    $("password-form").reset();
    $("password-note").textContent = "Password changed.";
    $("password-note").hidden = false;
  } catch (e) {
    $("password-error").textContent = errorText(e);
    $("password-error").hidden = false;
  } finally {
    busy($("password-save"), false);
  }
});

document.querySelectorAll('[data-action="send-verify"]').forEach((button) =>
  button.addEventListener("click", async () => {
    busy(button, true);
    try {
      await fb.sendEmailVerification(auth.currentUser);
      button.textContent = "Sent";
    } catch (e) {
      button.textContent = e.code === "auth/too-many-requests" ? "Try later" : "Couldn't send";
      busy(button, false);
    }
  })
);

document.querySelectorAll('[data-action="sign-out"]').forEach((button) =>
  button.addEventListener("click", async () => {
    await fb.signOut(auth);
    if (mode === "delete") location.href = "/account/";
  })
);

document.querySelectorAll('[data-action="switch"]').forEach((button) =>
  button.addEventListener("click", () => fb.signOut(auth))
);

// ---------- Handing the sign-in to the app ----------

async function tokens(user) {
  return { refreshToken: user.refreshToken, idToken: await user.getIdToken(true) };
}

function handoffView({ icon, title, text, retry = false, openApp = null }) {
  const iconEl = $("handoff-icon");
  iconEl.className = "auth-icon" + (icon === "ok" ? " ok" : icon === "warn" ? " warn" : "");
  iconEl.innerHTML = icon === "ok"
    ? '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12.5 4.5 4.5L19 7.5"/></svg>'
    : icon === "warn"
      ? '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 8v5m0 3.5v.01M10.3 3.9 2.4 17.6A2 2 0 0 0 4.1 20.6h15.8a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z"/></svg>'
      : '<div class="spinner" style="width:24px;height:24px;margin:0"></div>';
  $("handoff-title").textContent = title;
  $("handoff-text").textContent = text;
  $("retry-btn").hidden = !retry;
  $("open-app").hidden = !openApp;
  if (openApp) $("open-app").href = openApp;
  show("handoff");
}

async function handoffDesktop(user) {
  handoffView({ title: "Connecting…", text: "Sending your sign-in to the Nihonjo app on this computer." });
  try {
    const body = JSON.stringify({ ...(await tokens(user)), state: signInState });
    // text/plain keeps this a "simple" request: the app's local server doesn't answer CORS preflights.
    const res = await fetch(`http://localhost:${port}/`, {
      method: "POST",
      headers: { "Content-Type": "text/plain" },
      body
    });
    if (!res.ok) throw new Error("App responded " + res.status);
    handoffView({
      icon: "ok",
      title: "You're signed in",
      text: "Nihonjo is now connected to your account. You can close this tab and go back to the app."
    });
  } catch (e) {
    console.error(e);
    handoffView({
      icon: "warn",
      title: "Couldn't reach the app",
      text: "Keep Nihonjo open on this computer, then try again. If your browser asks to allow access to apps on this device, choose Allow. If it still fails, start sign-in again from the app.",
      retry: true
    });
  }
}

async function handoffAndroid(user) {
  handoffView({ title: "Opening Nihonjo…", text: "Sending your sign-in to the app." });
  try {
    const t = await tokens(user);
    const url = `${DEEP_LINK}?refreshToken=${encodeURIComponent(t.refreshToken)}&idToken=${encodeURIComponent(t.idToken)}` +
      `&state=${encodeURIComponent(signInState)}`;
    handoffView({
      icon: "ok",
      title: "Almost done",
      text: "If Nihonjo didn't open by itself, tap the button below.",
      openApp: url
    });
    location.href = url;
  } catch (e) {
    console.error(e);
    handoffView({ icon: "warn", title: "Something went wrong", text: errorText(e), retry: true });
  }
}

function handoff(user) {
  return mode === "desktop" ? handoffDesktop(user) : handoffAndroid(user);
}

$("retry-btn").addEventListener("click", () => auth.currentUser && handoff(auth.currentUser));
$("continue-btn").addEventListener("click", () => auth.currentUser && handoff(auth.currentUser));

// ---------- Deleting the account ----------

$("delete-btn").addEventListener("click", async () => {
  const user = auth.currentUser;
  if (!user) return;
  $("delete-error").hidden = true;
  busy($("delete-btn"), true);
  try {
    // Always confirm it's them first: their password, or Google's pop-up.
    await confirmItsYou(user, $("delete-password").value);
    // The server deletes the sync backup and the account together.
    const res = await fetch("/api/v2/user/delete", {
      method: "POST",
      headers: { Authorization: `Bearer ${await user.getIdToken(true)}` }
    });
    if (res.status === 404) {
      await fb.deleteUser(user); // no server deployed: only the account can be deleted
    } else if (!res.ok) {
      throw new Error((await res.text()) || `Server error ${res.status}`);
    }
    show("deleted"); // before signing out, so the confirmation stays on screen
    await fb.signOut(auth).catch(() => {});
  } catch (e) {
    if (e.code === "auth/requires-recent-login") {
      // Firebase only deletes an account right after a fresh sign-in.
      pendingNote = "For your security, sign in again to delete your account.";
      await fb.signOut(auth);
    } else {
      $("delete-error").textContent = errorText(e);
      $("delete-error").hidden = false;
    }
  } finally {
    busy($("delete-btn"), false);
  }
});

// ---------- Routing ----------

fb.onAuthStateChanged(auth, (user) => {
  if (!user) {
    if (!$("view-deleted").hidden) return; // just deleted: keep the confirmation on screen
    showSignin(pendingNote);
    pendingNote = null;
    return;
  }

  info = null;
  renderAccount(user);
  loadInfo(user);

  if (mode === "desktop" || mode === "android") {
    // A fresh sign-in goes straight to the app; an earlier browser session asks first.
    if (justSignedIn) handoff(user);
    else show("continue");
  } else if (mode === "delete") {
    show("delete");
  } else {
    show("account");
  }
  justSignedIn = false;
});

setSigninMode(false);
