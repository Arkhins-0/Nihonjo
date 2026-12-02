// Small helpers shared by every API route. Plain Node req/res, so the routes run
// the same on Vercel and in the local tests.

export const MAX_BODY_BYTES = 4_500_000; // Vercel's request size limit for functions

export class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

export function sendJson(res, status, value) {
  const body = Buffer.from(JSON.stringify(value));
  res.statusCode = status;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Content-Length", body.length);
  res.setHeader("Cache-Control", "no-store");
  res.end(body);
}

export function sendText(res, status, text) {
  const body = Buffer.from(text);
  res.statusCode = status;
  res.setHeader("Content-Type", "text/plain; charset=utf-8");
  res.setHeader("Content-Length", body.length);
  res.setHeader("Cache-Control", "no-store");
  res.end(body);
}

export function sendEmpty(res, status) {
  res.statusCode = status;
  res.setHeader("Cache-Control", "no-store");
  res.end();
}

/** Reads the raw request body (never touches Vercel's lazy req.body parser). */
export async function readBody(req, limit = MAX_BODY_BYTES) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > limit) throw new HttpError(413, `Request body larger than ${limit} bytes`);
    chunks.push(chunk);
  }
  return Buffer.concat(chunks);
}

export async function readJson(req, limit = 100_000) {
  const raw = await readBody(req, limit);
  try {
    return JSON.parse(raw.toString("utf8") || "{}");
  } catch {
    throw new HttpError(400, "Body is not valid JSON");
  }
}

/**
 * Wraps a route: checks the method, turns thrown HttpErrors into responses and
 * hides unexpected errors behind a 500 (details go to the Vercel function log).
 */
export function route(methods, handler) {
  return async function (req, res) {
    try {
      if (!methods.includes(req.method)) {
        res.setHeader("Allow", methods.join(", "));
        throw new HttpError(405, `Use ${methods.join(" or ")}`);
      }
      await handler(req, res);
    } catch (error) {
      if (error instanceof HttpError) {
        if (error.status === 401) res.setHeader("WWW-Authenticate", 'Bearer realm="nihonjo"');
        sendText(res, error.status, error.message);
      } else {
        console.error(error);
        sendText(res, 500, "Server error");
      }
    }
  };
}
