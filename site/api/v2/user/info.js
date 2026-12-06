// GET /api/v2/user/info → { email, subscription, subscriptionDue, name, photo, providers, emailVerified, customName }
//   name: the name chosen on the account page, else the Google name, else "" (never the email)
//   photo: the chosen photo, else the Google photo (https), else null
//   providers: how the account signs in, e.g. ["google.com"], ["password"] or both
// "subscription" is only read by app builds from before it was removed; sync is free, so it is always true.
import { requireUser } from "../../_lib/deps.js";
import { route, sendJson } from "../../_lib/http.js";
import { userInfo } from "../../_lib/profile.js";

export default route(["GET"], async (req, res) => {
  const user = await requireUser(req);
  sendJson(res, 200, await userInfo(user));
});
