// POST /api/v2/sync/delete → removes the signed-in user's cloud backup; the account stays.
// Called from the app's Sync page ("Delete cloud backup").
import { requireUser, store } from "../../_lib/deps.js";
import { route, sendEmpty } from "../../_lib/http.js";

export default route(["POST"], async (req, res) => {
  const user = await requireUser(req);
  await (await store()).deleteSyncData(user.uid);
  sendEmpty(res, 200);
});
