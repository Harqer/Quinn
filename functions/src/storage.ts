import { getStorage } from "firebase-admin/storage";
import { v4 as uuidv4 } from "uuid";

const SIGNED_URL_TTL_MS = 60 * 60 * 1000;

export async function saveGeneratedMedia(
  uid: string,
  prefix: string,
  extension: string,
  contentType: string,
  data: Buffer,
): Promise<{ path: string; url: string }> {
  const objectPath = `generated/${uid}/${prefix}_${uuidv4()}.${extension}`;
  const file = getStorage().bucket().file(objectPath);

  await file.save(data, {
    resumable: false,
    metadata: {
      contentType,
      cacheControl: "private, max-age=3600",
    },
  });

  const [url] = await file.getSignedUrl({
    action: "read",
    expires: Date.now() + SIGNED_URL_TTL_MS,
  });

  return { path: objectPath, url };
}

export function requireText(value: unknown, field: string, maxLength = 2000): string {
  if (typeof value !== "string" || value.trim().length === 0) {
    throw new Error(`${field} must be a non-empty string`);
  }
  const result = value.trim();
  if (result.length > maxLength) {
    throw new Error(`${field} exceeds the maximum length of ${maxLength}`);
  }
  return result;
}

export function optionalUrl(value: unknown, field: string): string | undefined {
  if (value === undefined || value === null || value === "") return undefined;
  if (typeof value !== "string") throw new Error(`${field} must be a URL`);
  try {
    const url = new URL(value);
    if (url.protocol !== "https:") throw new Error("unsupported protocol");
    return url.toString();
  } catch {
    throw new Error(`${field} must be a valid HTTPS URL`);
  }
}
