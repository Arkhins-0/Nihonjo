// POST /api/v2/league/leave → opts out and deletes everything the league kept about the user.
import { requireUser, store } from "../../_lib/deps.js";
import { route, sendEmpty } from "../../_lib/http.js";

export default route(["POST"], async (req, res) => {
  const user = await requireUser(req);
  await (await store()).leagueLeave(user.uid);
  sendEmpty(res, 200);
});
