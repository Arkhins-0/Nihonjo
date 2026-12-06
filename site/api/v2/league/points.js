// POST /api/v2/league/points { week: "2026-W49", points } → saves this week's points; answers like league/get.
//
// The points are the reviews the app counted this week, capped at MAX_POINTS. Only the current
// week (ISO, Monday start, UTC) is taken: 409 for any other. The first name and photo come from
// the account (the ones chosen on the account page, else Google's), never from the app. 403 when
// the user hasn't joined.
import { now, requireUser, store } from "../../_lib/deps.js";
import { HttpError, readJson, route, sendJson } from "../../_lib/http.js";
import { capPoints, previousWeekKey, weekKey } from "../../_lib/league.js";
import { leagueProfile } from "../../_lib/profile.js";
import { table } from "./get.js";

export default route(["POST"], async (req, res) => {
  const user = await requireUser(req);
  const body = await readJson(req, 1_000);
  const db = await store();
  if (!(await db.leagueIsMember(user.uid))) throw new HttpError(403, "Join the league first");

  const date = now();
  const week = weekKey(date);
  if (body.week !== week) throw new HttpError(409, `Only points for this week (${week}) are taken`);
  const points = capPoints(body.points);

  const profile = await leagueProfile(user.uid);
  await db.leagueSubmit({
    week,
    oldestWeek: previousWeekKey(date),
    uid: user.uid,
    points,
    name: profile.name,
    photo: profile.photo,
  });
  sendJson(res, 200, await table(db, user.uid));
});
