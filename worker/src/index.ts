/**
 * Bear In Mind notify Worker.
 *
 * POST /notify  { "reminderId": "..." }   with   Authorization: Bearer <Firebase ID token>
 *
 * Checks the caller is signed in and is a member of the reminder, then sends a silent
 * "sync" push to every member's phones. The phones fetch the latest reminders and set or
 * cancel their own alarms. Nothing about the reminder itself goes through the push.
 */
import { createRemoteJWKSet, errors as joseErrors, importPKCS8, jwtVerify, SignJWT } from "jose";

export interface Env {
  /** Firebase project ID, e.g. "bear-in-mind-1a2b3". Set in wrangler.jsonc. */
  FIREBASE_PROJECT_ID: string;
  /** client_email from the service account JSON. Secret. */
  FIREBASE_CLIENT_EMAIL: string;
  /** private_key from the service account JSON. Secret. */
  FIREBASE_PRIVATE_KEY: string;
}

class HttpError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

// Google's public keys for Firebase ID tokens. jose caches them between requests.
const firebaseKeys = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"),
);

// Google access tokens last an hour. Reusing one skips the RSA signing step, which keeps
// requests well inside the free plan's 10 ms CPU limit.
let cachedAccessToken: { value: string; expiresAt: number } | null = null;

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname !== "/notify") return json(404, { error: "not found" });
    if (request.method !== "POST") return json(405, { error: "use POST" });

    try {
      const uid = await verifyCaller(request, env);

      const body = (await request.json().catch(() => null)) as { reminderId?: unknown } | null;
      const reminderId = body?.reminderId;
      if (typeof reminderId !== "string" || !/^[A-Za-z0-9]{1,64}$/.test(reminderId)) {
        throw new HttpError(400, "reminderId missing or invalid");
      }

      const accessToken = await getAccessToken(env);
      const reminder = await getDocument(env, accessToken, `reminders/${reminderId}`);
      if (!reminder) throw new HttpError(404, "reminder not found");

      const members = stringArray(reminder.fields?.members);
      if (!members.includes(uid)) throw new HttpError(403, "not a member of this reminder");

      // Every member, including the sender (their other phones should update too).
      const users = await Promise.all(
        members.filter(isSafeId).map((m) => getDocument(env, accessToken, `users/${m}`)),
      );
      const tokens = [...new Set(users.flatMap(deviceTokens))];

      const results = await Promise.all(tokens.map((t) => sendSyncPush(env, accessToken, t, reminderId)));
      return json(200, { devices: tokens.length, sent: results.filter(Boolean).length });
    } catch (e) {
      if (e instanceof HttpError) return json(e.status, { error: e.message });
      if (e instanceof joseErrors.JOSEError) return json(401, { error: "invalid sign-in token" });
      console.error(e);
      return json(500, { error: "internal error" });
    }
  },
} satisfies ExportedHandler<Env>;

/** Verifies the Firebase ID token and returns the user's ID. */
async function verifyCaller(request: Request, env: Env): Promise<string> {
  const match = /^Bearer (.+)$/.exec(request.headers.get("Authorization") ?? "");
  if (!match) throw new HttpError(401, "missing sign-in token");
  const { payload } = await jwtVerify(match[1], firebaseKeys, {
    issuer: `https://securetoken.google.com/${env.FIREBASE_PROJECT_ID}`,
    audience: env.FIREBASE_PROJECT_ID,
    algorithms: ["RS256"],
  });
  if (typeof payload.sub !== "string" || !isSafeId(payload.sub)) {
    throw new HttpError(401, "invalid sign-in token");
  }
  return payload.sub;
}

/** OAuth access token for the service account, with Firestore and FCM scopes. */
async function getAccessToken(env: Env): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cachedAccessToken && cachedAccessToken.expiresAt - 60 > now) return cachedAccessToken.value;

  // Secrets pasted from the JSON file sometimes keep literal "\n"s instead of line breaks.
  const pem = env.FIREBASE_PRIVATE_KEY.replace(/\\n/g, "\n").trim();
  const clientEmail = env.FIREBASE_CLIENT_EMAIL.trim();
  const key = await importPKCS8(pem, "RS256");
  const assertion = await new SignJWT({
    scope: "https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/firebase.messaging",
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(clientEmail)
    .setSubject(clientEmail)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);

  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion }),
  });
  if (!res.ok) throw new Error(`token exchange failed: ${res.status} ${await res.text()}`);
  const data = (await res.json()) as { access_token: string; expires_in: number };
  cachedAccessToken = { value: data.access_token, expiresAt: now + data.expires_in };
  return data.access_token;
}

// ---------------------------------------------------------------- Firestore REST helpers

type FirestoreValue = {
  stringValue?: string;
  arrayValue?: { values?: FirestoreValue[] };
  mapValue?: { fields?: Record<string, FirestoreValue> };
};
type FirestoreDocument = { fields?: Record<string, FirestoreValue> };

async function getDocument(env: Env, accessToken: string, path: string): Promise<FirestoreDocument | null> {
  const url = `https://firestore.googleapis.com/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents/${path}`;
  const res = await fetch(url, { headers: { Authorization: `Bearer ${accessToken}` } });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`Firestore read ${path} failed: ${res.status} ${await res.text()}`);
  return (await res.json()) as FirestoreDocument;
}

function stringArray(value: FirestoreValue | undefined): string[] {
  return (value?.arrayValue?.values ?? [])
    .map((v) => v.stringValue)
    .filter((s): s is string => typeof s === "string");
}

/** users/{uid}.devices is a map of installId → FCM token, one per phone. */
function deviceTokens(user: FirestoreDocument | null): string[] {
  const devices = user?.fields?.devices?.mapValue?.fields ?? {};
  return Object.values(devices)
    .map((v) => v.stringValue)
    .filter((s): s is string => typeof s === "string" && s.length > 0);
}

function isSafeId(id: string): boolean {
  return /^[A-Za-z0-9_-]{1,128}$/.test(id);
}

// ---------------------------------------------------------------- FCM

async function sendSyncPush(env: Env, accessToken: string, token: string, reminderId: string): Promise<boolean> {
  const res = await fetch(`https://fcm.googleapis.com/v1/projects/${env.FIREBASE_PROJECT_ID}/messages:send`, {
    method: "POST",
    headers: { Authorization: `Bearer ${accessToken}`, "Content-Type": "application/json" },
    body: JSON.stringify({
      message: {
        token,
        data: { type: "sync", reminderId },
        // High priority wakes the phone from Doze; collapse_key merges a burst of edits into one push.
        android: { priority: "HIGH", collapse_key: "sync" },
      },
    }),
  });
  if (!res.ok) {
    // 404 UNREGISTERED usually means the app was uninstalled from that phone. Harmless.
    console.warn(`FCM send failed: ${res.status} ${await res.text()}`);
  }
  return res.ok;
}

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}
