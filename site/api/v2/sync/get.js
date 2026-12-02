// GET /api/v2/sync/get → the backup, in the framing the app reads (ApplyRemoteSyncDataUseCase):
//
//   int32 (big-endian)  length of the info JSON
//   int16 (big-endian)  length of the info JSON in bytes
//   info JSON           {"dataId", "dataVersion", "dataTimestamp"} of this backup
//   the backup file     data.zip, to the end of the body
import { requireUser, store } from "../../_lib/deps.js";
import { HttpError, route } from "../../_lib/http.js";

export function frame(info, data) {
  const json = Buffer.from(JSON.stringify({
    dataId: info.dataId, dataVersion: info.dataVersion, dataTimestamp: info.dataTimestamp ?? null,
  }));
  const header = Buffer.alloc(6);
  header.writeInt32BE(json.length, 0);
  header.writeInt16BE(json.length, 4);
  return Buffer.concat([header, json, data]);
}

export default route(["GET"], async (req, res) => {
  const user = await requireUser(req);
  const db = await store();
  // One read, so the info and the file always belong to the same upload.
  const backup = await db.getSyncBackup(user.uid);
  if (!backup) throw new HttpError(404, "No backup uploaded yet");
  const body = frame(backup.info, backup.data);
  res.statusCode = 200;
  res.setHeader("Content-Type", "application/octet-stream");
  res.setHeader("Content-Length", body.length);
  res.setHeader("Cache-Control", "no-store");
  res.end(body);
});
