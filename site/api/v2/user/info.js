// GET /api/v2/user/info → { email, subscription, subscriptionDue }
// "subscription" is only read by app builds from before it was removed; sync is free, so it is always true.
import { requireUser } from "../../_lib/deps.js";
import { route, sendJson } from "../../_lib/http.js";

export default route(["GET"], async (req, res) => {
  const user = await requireUser(req);
  sendJson(res, 200, { email: user.email, subscription: true, subscriptionDue: null });
});
