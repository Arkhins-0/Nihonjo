// POST /api/v2/sync/update (multipart): "info" = JSON { dataId, dataVersion, dataTimestamp },
// "data" = the backup file (data.zip). Replaces the user's backup.
import { requireUser, store } from "../../_lib/deps.js";
import { HttpError, readBody, route, sendEmpty } from "../../_lib/http.js";
import { parseMultipart } from "../../_lib/multipart.js";

function parseInfo(text) {
  let info;
  try {
    info = JSON.parse(text);
  } catch {
    throw new HttpError(400, "info is not valid JSON");
  }
  const okTimestamp = info.dataTimestamp === undefined || info.dataTimestamp === null || Number.isInteger(info.dataTimestamp);
  if (typeof info.dataId !== "string" || !info.dataId || !Number.isInteger(info.dataVersion) || !okTimestamp) {
    throw new HttpError(400, "info needs dataId (text), dataVersion (number) and an optional dataTimestamp (number)");
  }
  return { dataId: info.dataId, dataVersion: info.dataVersion, dataTimestamp: info.dataTimestamp ?? null };
}

export default route(["POST"], async (req, res) => {
  const user = await requireUser(req);

  const parts = parseMultipart(await readBody(req), req.headers["content-type"]);
  const infoPart = parts.find((p) => p.name === "info");
  const dataPart = parts.find((p) => p.name === "data") || parts.find((p) => p.filename);
  if (!infoPart || !dataPart) throw new HttpError(400, "Expected the parts \"info\" and \"data\"");
  if (!dataPart.data.length) throw new HttpError(400, "The backup file is empty");

  await (await store()).putSyncData(user.uid, user.email, parseInfo(infoPart.data.toString("utf8")), Buffer.from(dataPart.data));
  sendEmpty(res, 200);
});
