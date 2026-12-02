// GET /api/v2/donations → recent donations shown on the sponsor screen. None are tracked: [].
import { route, sendJson } from "../_lib/http.js";

export default route(["GET"], async (req, res) => {
  sendJson(res, 200, []);
});
