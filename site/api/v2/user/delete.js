// POST /api/v2/user/delete → removes the backup, the user record and the account.
// Called by the website's account page (nihonjo.arkhins.com/account?delete=true).
import { requireUser, store } from "../../_lib/deps.js";
import { route, sendEmpty } from "../../_lib/http.js";

export default route(["POST"], async (req, res) => {
  const user = await requireUser(req);
  await (await store()).deleteUser(user.uid);
  sendEmpty(res, 200);
});
