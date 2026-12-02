// GET /api/v2/user/id → the user's id as plain text
import { requireUser } from "../../_lib/deps.js";
import { route, sendText } from "../../_lib/http.js";

export default route(["GET"], async (req, res) => {
  const user = await requireUser(req);
  sendText(res, 200, user.uid);
});
