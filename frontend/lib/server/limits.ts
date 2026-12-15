// How much one request may bring. Caddy lets 10 MB through because pictures need it; everything else is small.
const REFRESH_TOKEN = /^[A-Za-z0-9_-]{43}$/;
const IMAGE_UPLOAD = /^\/api\/products\/\d+\/images\/upload$/;

/** Far above the largest order or product text. */
export const MAX_BODY = 256 * 1024;
export const MAX_UPLOAD = 10 * 1024 * 1024;
/** Uploads are held in memory, and the container has 512 MB. */
export const PARALLEL_UPLOADS = 4;

/** Has the shape of the backend's refresh tokens (32 random bytes). Says nothing about whether it works. */
export const isRefreshToken = (value: string | undefined): value is string =>
  value !== undefined && value.length === 43 && REFRESH_TOKEN.test(value);

export function bodyLimit(method: string, path: string, refreshToken: string | undefined): number {
  return method === "POST" && IMAGE_UPLOAD.test(path) && isRefreshToken(refreshToken) ? MAX_UPLOAD : MAX_BODY;
}

/** The body, or null as soon as it is larger than allowed. */
export async function readBody(req: Request, limit: number): Promise<ArrayBuffer | null> {
  if (Number(req.headers.get("content-length") ?? 0) > limit) return null;
  if (!req.body) return new ArrayBuffer(0);
  const reader = req.body.getReader();
  const parts: Uint8Array[] = [];
  let size = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.byteLength;
    if (size > limit) {
      await reader.cancel().catch(() => {});
      return null;
    }
    parts.push(value);
  }
  const body = new Uint8Array(size);
  let at = 0;
  for (const part of parts) {
    body.set(part, at);
    at += part.byteLength;
  }
  return body.buffer;
}

/** The JSON object of a session form; an empty one when it is too large or not an object. */
// eslint-disable-next-line @typescript-eslint/no-explicit-any -- as req.json(): the caller checks the fields
export async function readJson(req: Request): Promise<Record<string, any>> {
  try {
    const body = await readBody(req, MAX_BODY);
    const value = body && JSON.parse(new TextDecoder().decode(body));
    return value && typeof value === "object" && !Array.isArray(value) ? value : {};
  } catch {
    return {};
  }
}

let uploads = 0;

/** A place for one large upload, to be given back by calling the answer; null when all are taken. */
export function startUpload(): (() => void) | null {
  if (uploads >= PARALLEL_UPLOADS) return null;
  uploads++;
  let open = true;
  return () => {
    if (open) uploads--;
    open = false;
  };
}
