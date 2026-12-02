// GET /api/v2/sync/info → { dataId, dataVersion, dataTimestamp }, or 204 when there is no backup yet
// (the app treats 204 as "nothing uploaded" and uploads its local data).
import { requireUser, store } from "../../_lib/deps.js";
import { route, sendEmpty, sendJson } from "../../_lib/http.js";

export default route(["GET"], async (req, res) => {
  const user = await requireUser(req);
  const info = await (await store()).getSyncInfo(user.uid);
  if (!info) return sendEmpty(res, 204);
  sendJson(res, 200, { dataId: info.dataId, dataVersion: info.dataVersion, dataTimestamp: info.dataTimestamp ?? null });
});
