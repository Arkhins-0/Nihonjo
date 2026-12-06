// POST /api/v2/league/join → opts the signed-in user in to the weekly league; answers like league/get.
// They are placed in a league when their first points of the week arrive (league/points).
import { requireUser, store } from "../../_lib/deps.js";
import { route, sendJson } from "../../_lib/http.js";
import { table } from "./get.js";

export default route(["POST"], async (req, res) => {
  const user = await requireUser(req);
  const db = await store();
  await db.leagueJoin(user.uid);
  sendJson(res, 200, await table(db, user.uid));
});
