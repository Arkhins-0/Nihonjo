// POST /api/v2/user/name { name } → sets the name shown on the account and in the league;
// "" removes it (a Google account then shows its Google name again). Answers like user/info.
import { requireUser, store } from "../../_lib/deps.js";
import { readJson, route, sendJson } from "../../_lib/http.js";
import { checkName, refreshLeagueRow, requireConfirmed, userInfo } from "../../_lib/profile.js";

export default route(["POST"], async (req, res) => {
  const user = await requireUser(req);
  await requireConfirmed(user.uid);
  const body = await readJson(req, 2_000);
  const name = checkName(body.name);
  await (await store()).setUserName(user.uid, name);
  await refreshLeagueRow(user.uid);
  sendJson(res, 200, await userInfo(user));
});
