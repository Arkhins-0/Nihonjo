// POST /api/v2/feedback { topic, text, user } → saved to the "feedback" table (no sign-in needed)
import { store } from "../_lib/deps.js";
import { HttpError, readJson, route, sendEmpty } from "../_lib/http.js";

export default route(["POST"], async (req, res) => {
  const body = await readJson(req, 50_000);
  const topic = typeof body.topic === "string" ? body.topic.trim().slice(0, 200) : "";
  const text = typeof body.text === "string" ? body.text.trim().slice(0, 10_000) : "";
  if (!text) throw new HttpError(400, "Feedback text is empty");
  const user = body.user && typeof body.user === "object" && !Array.isArray(body.user) ? body.user : {};
  await (await store()).addFeedback({ topic, text, user });
  sendEmpty(res, 200);
});
