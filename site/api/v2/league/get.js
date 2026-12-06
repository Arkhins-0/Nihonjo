// GET /api/v2/league/get → this week's league of the signed-in user:
//
//   { joined, week: "2026-W49", endsAt: <ms, next Monday 00:00 UTC>,
//     members: [{ rank, name, photo, points, me }] }
//
// members is empty when the user hasn't joined, or hasn't sent points yet this week.
import { now, requireUser, store } from "../../_lib/deps.js";
import { route, sendJson } from "../../_lib/http.js";
import { standings, weekEnd, weekKey } from "../../_lib/league.js";

/** The league table as the app reads it; shared by the league routes. */
export async function table(db, uid) {
  const date = now();
  const week = weekKey(date);
  const joined = await db.leagueIsMember(uid);
  const rows = joined ? await db.leagueRows(week, uid) : [];
  return { joined, week, endsAt: weekEnd(date), members: standings(rows, uid) };
}

export default route(["GET"], async (req, res) => {
  const user = await requireUser(req);
  sendJson(res, 200, await table(await store(), user.uid));
});
