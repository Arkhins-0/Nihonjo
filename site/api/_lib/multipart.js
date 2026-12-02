// Minimal multipart/form-data parser for the sync upload (the body is already in
// memory and at most 4.5 MB). Lenient about how Ktor writes part headers: a part
// may carry Content-Disposition twice ("form-data; name=data" and
// 'filename="data.zip"'), and names may be quoted or not.

import { HttpError } from "./http.js";

export function boundaryOf(contentType) {
  const match = /boundary=(?:"([^"]+)"|([^;\s]+))/i.exec(contentType || "");
  if (!/^multipart\/form-data/i.test(contentType || "") || !match) {
    throw new HttpError(400, "Expected multipart/form-data");
  }
  return match[1] || match[2];
}

function parseHeaders(text) {
  const headers = [];
  for (const line of text.split("\r\n")) {
    const i = line.indexOf(":");
    if (i > 0) headers.push([line.slice(0, i).trim().toLowerCase(), line.slice(i + 1).trim()]);
  }
  return headers;
}

function dispositionParam(headers, param) {
  const re = new RegExp(`(?:^|;)\\s*${param}\\s*=\\s*(?:"([^"]*)"|([^;]*))`, "i");
  for (const [name, value] of headers) {
    if (name !== "content-disposition") continue;
    const match = re.exec(value);
    if (match) return (match[1] ?? match[2] ?? "").trim();
  }
  return null;
}

/** Returns [{ name, filename, data: Buffer }]. */
export function parseMultipart(body, contentType) {
  const delimiter = Buffer.from(`--${boundaryOf(contentType)}`);
  const parts = [];
  let start = body.indexOf(delimiter);
  if (start < 0) throw new HttpError(400, "Malformed multipart body");

  while (true) {
    start += delimiter.length;
    if (body.subarray(start, start + 2).toString() === "--") break; // closing delimiter
    if (body.subarray(start, start + 2).toString() === "\r\n") start += 2;

    const headerEnd = body.indexOf("\r\n\r\n", start);
    if (headerEnd < 0) throw new HttpError(400, "Malformed multipart part");
    const next = body.indexOf(delimiter, headerEnd + 4);
    if (next < 0) throw new HttpError(400, "Unterminated multipart body");

    const headers = parseHeaders(body.subarray(start, headerEnd).toString("utf8"));
    let dataEnd = next;
    if (body.subarray(next - 2, next).toString() === "\r\n") dataEnd -= 2; // CRLF before delimiter
    parts.push({
      name: dispositionParam(headers, "name"),
      filename: dispositionParam(headers, "filename"),
      data: body.subarray(headerEnd + 4, dataEnd),
    });
    start = next;
  }
  return parts;
}
