// The photo a user chose on the account page.
//   GET    ?id=<photo id>  the image, public (the league shows it), cached for good: each upload gets a new id
//   POST   raw JPEG, PNG or WebP body, up to 300 KB → answers like user/info
//   DELETE removes it → answers like user/info (the Google photo shows again, if any)
import { requireUser, store } from "../../_lib/deps.js";
import { HttpError, readBody, route, sendJson } from "../../_lib/http.js";
import { imageType, MAX_PHOTO_BYTES, newPhotoId, refreshLeagueRow, requireConfirmed, userInfo } from "../../_lib/profile.js";

export default route(["GET", "POST", "DELETE"], async (req, res) => {
  const db = await store();

  if (req.method === "GET") {
    const id = new URL(req.url || "/", "http://x").searchParams.get("id") || "";
    const photo = /^[\w-]{8,64}$/.test(id) ? await db.getUserPhoto(id) : null;
    if (!photo) throw new HttpError(404, "No such photo");
    res.statusCode = 200;
    res.setHeader("Content-Type", photo.type);
    res.setHeader("Content-Length", photo.data.length);
    res.setHeader("Cache-Control", "public, max-age=31536000, immutable");
    res.end(photo.data);
    return;
  }

  const user = await requireUser(req);
  await requireConfirmed(user.uid);
  if (req.method === "POST") {
    const data = await readBody(req, MAX_PHOTO_BYTES);
    const type = imageType(data);
    if (!type) throw new HttpError(400, "Send a JPEG, PNG or WebP image");
    await db.setUserPhoto(user.uid, data, type, newPhotoId());
  } else {
    await db.deleteUserPhoto(user.uid);
  }
  await refreshLeagueRow(user.uid);
  sendJson(res, 200, await userInfo(user));
});
