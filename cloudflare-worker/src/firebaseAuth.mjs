/**
 * WebCrypto Firebase ID Token (RS256) verifier compatible with Cloudflare Workers Free plan.
 * Zero external runtime dependencies to stay well within Worker CPU/bundle budgets.
 */

const FIREBASE_JWK_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

let cachedJwks = null;
let cachedJwksExpiresAtMs = 0;

function base64UrlToUint8Array(input) {
  const padded = input.replace(/-/g, "+").replace(/_/g, "/") +
    "=".repeat((4 - (input.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function decodeJwtPart(segment) {
  const bytes = base64UrlToUint8Array(segment);
  const json = new TextDecoder().decode(bytes);
  return JSON.parse(json);
}

function parseMaxAgeSeconds(cacheControl) {
  if (!cacheControl) return 3600;
  const match = /max-age=(\d+)/i.exec(cacheControl);
  if (!match) return 3600;
  const parsed = Number.parseInt(match[1], 10);
  return Number.isFinite(parsed) && parsed > 60 ? parsed : 3600;
}

async function fetchFirebasePublicKeys(fetchImpl = fetch) {
  const now = Date.now();
  if (cachedJwks && now < cachedJwksExpiresAtMs) {
    return cachedJwks;
  }
  const resp = await fetchImpl(FIREBASE_JWK_URL, {
    headers: { Accept: "application/json" },
  });
  if (!resp.ok) {
    throw new Error(`Unable to fetch Firebase public JWKs: HTTP ${resp.status}`);
  }
  const body = await resp.json();
  if (!body || !Array.isArray(body.keys)) {
    throw new Error("Malformed Firebase JWK payload");
  }
  const maxAge = parseMaxAgeSeconds(resp.headers.get("cache-control"));
  cachedJwks = body.keys;
  cachedJwksExpiresAtMs = now + maxAge * 1000;
  return cachedJwks;
}

export class AuthVerificationError extends Error {
  constructor(message, status = 401) {
    super(message);
    this.name = "AuthVerificationError";
    this.status = status;
  }
}

export async function verifyFirebaseIdToken(
  idToken,
  projectId,
  options = {}
) {
  if (!idToken || typeof idToken !== "string") {
    throw new AuthVerificationError("Missing bearer token");
  }
  if (!projectId) {
    throw new AuthVerificationError("Server misconfigured: missing FIREBASE_PROJECT_ID", 500);
  }
  const parts = idToken.trim().split(".");
  if (parts.length !== 3) {
    throw new AuthVerificationError("Invalid JWT structure");
  }

  let header;
  let claims;
  try {
    header = decodeJwtPart(parts[0]);
    claims = decodeJwtPart(parts[1]);
  } catch {
    throw new AuthVerificationError("Malformed JWT encoding");
  }

  if (header.alg !== "RS256" || !header.kid) {
    throw new AuthVerificationError("Unsupported JWT algorithm or missing kid");
  }

  const keys = await fetchFirebasePublicKeys(options.fetchImpl);
  const jwk = keys.find((k) => k.kid === header.kid);
  if (!jwk) {
    // Force refresh once in case Google rotated keys
    cachedJwks = null;
    cachedJwksExpiresAtMs = 0;
    const refreshed = await fetchFirebasePublicKeys(options.fetchImpl);
    const refreshedJwk = refreshed.find((k) => k.kid === header.kid);
    if (!refreshedJwk) {
      throw new AuthVerificationError("Unknown signing key id");
    }
    return verifyWithJwk(parts, refreshedJwk, claims, projectId, options.nowSec);
  }

  return verifyWithJwk(parts, jwk, claims, projectId, options.nowSec);
}

async function verifyWithJwk(parts, jwk, claims, projectId, nowSecOverride) {
  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const signingInput = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const signatureBytes = base64UrlToUint8Array(parts[2]);
  const validSignature = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    signatureBytes,
    signingInput
  );
  if (!validSignature) {
    throw new AuthVerificationError("Invalid Firebase token signature");
  }

  const nowSec = typeof nowSecOverride === "number"
    ? nowSecOverride
    : Math.floor(Date.now() / 1000);
  const expectedIssuer = `https://securetoken.google.com/${projectId}`;

  if (claims.aud !== projectId) {
    throw new AuthVerificationError("Firebase token audience mismatch");
  }
  if (claims.iss !== expectedIssuer) {
    throw new AuthVerificationError("Firebase token issuer mismatch");
  }
  if (typeof claims.sub !== "string" || claims.sub.length === 0 || claims.sub.length > 128) {
    throw new AuthVerificationError("Invalid Firebase token subject");
  }
  if (typeof claims.exp !== "number" || claims.exp <= nowSec) {
    throw new AuthVerificationError("Firebase token expired");
  }
  if (typeof claims.iat !== "number" || claims.iat > nowSec + 300) {
    throw new AuthVerificationError("Firebase token issued in the future");
  }
  if (typeof claims.auth_time === "number" && claims.auth_time > nowSec + 300) {
    throw new AuthVerificationError("Firebase auth_time invalid");
  }

  return {
    uid: claims.sub,
    email: typeof claims.email === "string" ? claims.email : null,
    emailVerified: claims.email_verified === true,
  };
}
