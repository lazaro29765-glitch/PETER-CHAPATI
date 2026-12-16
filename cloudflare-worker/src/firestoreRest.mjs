/**
 * Minimal Firestore REST v1 client authenticated via Google Service Account JWT (RS256 WebCrypto).
 * Explicitly targets the project's named Firestore database on Firebase Spark.
 */

let cachedAccessToken = null;
let cachedAccessTokenExpiresAtMs = 0;

function toBase64Url(bytes) {
  let binary = "";
  const arr = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  for (let i = 0; i < arr.length; i++) {
    binary += String.fromCharCode(arr[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function encodeJsonBase64Url(obj) {
  return toBase64Url(new TextEncoder().encode(JSON.stringify(obj)));
}

function pemToArrayBuffer(pem) {
  const clean = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

export async function getGoogleAccessToken(serviceAccountJson, fetchImpl = fetch) {
  const nowMs = Date.now();
  if (cachedAccessToken && nowMs < cachedAccessTokenExpiresAtMs - 60_000) {
    return cachedAccessToken;
  }

  const creds = typeof serviceAccountJson === "string"
    ? JSON.parse(serviceAccountJson)
    : serviceAccountJson;

  if (!creds?.client_email || !creds?.private_key) {
    throw new Error("Invalid FIREBASE_SERVICE_ACCOUNT_JSON: missing client_email or private_key");
  }

  const nowSec = Math.floor(nowMs / 1000);
  const header = { alg: "RS256", typ: "JWT" };
  const payload = {
    iss: creds.client_email,
    scope: "https://www.googleapis.com/auth/datastore",
    aud: creds.token_uri || "https://oauth2.googleapis.com/token",
    iat: nowSec,
    exp: nowSec + 3600,
  };

  const signingInput = `${encodeJsonBase64Url(header)}.${encodeJsonBase64Url(payload)}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(creds.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(signingInput)
  );
  const assertion = `${signingInput}.${toBase64Url(signature)}`;

  const tokenResp = await fetchImpl(creds.token_uri || "https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!tokenResp.ok) {
    const errText = await tokenResp.text();
    throw new Error(`OAuth token exchange failed (${tokenResp.status}): ${errText}`);
  }
  const tokenData = await tokenResp.json();
  cachedAccessToken = tokenData.access_token;
  cachedAccessTokenExpiresAtMs = nowMs + (tokenData.expires_in || 3600) * 1000;
  return cachedAccessToken;
}

export function encodeFirestoreValue(val) {
  if (val === null || val === undefined) {
    return { nullValue: null };
  }
  if (val instanceof Date) {
    return { timestampValue: val.toISOString() };
  }
  if (typeof val === "boolean") {
    return { booleanValue: val };
  }
  if (typeof val === "number") {
    if (Number.isInteger(val)) {
      return { integerValue: String(val) };
    }
    return { doubleValue: val };
  }
  if (typeof val === "string") {
    return { stringValue: val };
  }
  if (Array.isArray(val)) {
    return {
      arrayValue: {
        values: val.map((item) => encodeFirestoreValue(item)),
      },
    };
  }
  if (typeof val === "object") {
    const fields = {};
    for (const [k, v] of Object.entries(val)) {
      if (v !== undefined) {
        fields[k] = encodeFirestoreValue(v);
      }
    }
    return { mapValue: { fields } };
  }
  return { stringValue: String(val) };
}

export function decodeFirestoreValue(v) {
  if (!v || typeof v !== "object") return null;
  if ("nullValue" in v) return null;
  if ("booleanValue" in v) return Boolean(v.booleanValue);
  if ("integerValue" in v) return Number.parseInt(v.integerValue, 10);
  if ("doubleValue" in v) return Number(v.doubleValue);
  if ("stringValue" in v) return v.stringValue;
  if ("timestampValue" in v) return v.timestampValue;
  if ("arrayValue" in v) {
    return (v.arrayValue?.values || []).map((item) => decodeFirestoreValue(item));
  }
  if ("mapValue" in v) {
    return decodeFirestoreFields(v.mapValue?.fields || {});
  }
  return null;
}

export function decodeFirestoreFields(fields = {}) {
  const out = {};
  for (const [k, v] of Object.entries(fields)) {
    out[k] = decodeFirestoreValue(v);
  }
  return out;
}

export function encodeFirestoreDocument(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v !== undefined) {
      fields[k] = encodeFirestoreValue(v);
    }
  }
  return { fields };
}

export class FirestoreConflictError extends Error {
  constructor(message) {
    super(message);
    this.name = "FirestoreConflictError";
    this.status = 409;
  }
}

export function createFirestoreRestClient({
  projectId,
  databaseId,
  serviceAccountJson,
  fetchImpl = fetch,
}) {
  const docRoot = `projects/${projectId}/databases/${databaseId}/documents`;
  const apiBase = `https://firestore.googleapis.com/v1/${docRoot}`;
  const commitUrl = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/${databaseId}/documents:commit`;

  async function authHeaders() {
    const token = await getGoogleAccessToken(serviceAccountJson, fetchImpl);
    return {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    };
  }

  return {
    docPath(collection, docId) {
      return `${docRoot}/${collection}/${docId}`;
    },

    async getDoc(collection, docId) {
      const resp = await fetchImpl(`${apiBase}/${collection}/${encodeURIComponent(docId)}`, {
        headers: await authHeaders(),
      });
      if (resp.status === 404) return null;
      if (!resp.ok) {
        throw new Error(`Firestore getDoc(${collection}/${docId}) failed: ${resp.status}`);
      }
      const raw = await resp.json();
      return {
        id: docId,
        name: raw.name,
        updateTime: raw.updateTime,
        data: decodeFirestoreFields(raw.fields || {}),
      };
    },

    async listCollection(collection, pageSize = 100) {
      const resp = await fetchImpl(`${apiBase}/${collection}?pageSize=${pageSize}`, {
        headers: await authHeaders(),
      });
      if (resp.status === 404) return [];
      if (!resp.ok) {
        throw new Error(`Firestore listCollection(${collection}) failed: ${resp.status}`);
      }
      const raw = await resp.json();
      return (raw.documents || []).map((doc) => ({
        id: doc.name.split("/").pop(),
        name: doc.name,
        updateTime: doc.updateTime,
        data: decodeFirestoreFields(doc.fields || {}),
      }));
    },

    async commitWrites(writes) {
      const resp = await fetchImpl(commitUrl, {
        method: "POST",
        headers: await authHeaders(),
        body: JSON.stringify({ writes }),
      });
      if (resp.status === 409 || resp.status === 412 || resp.status === 400) {
        const errBody = await resp.text();
        if (
          resp.status === 409 ||
          resp.status === 412 ||
          errBody.includes("ALREADY_EXISTS") ||
          errBody.includes("FAILED_PRECONDITION") ||
          errBody.includes("ABORTED")
        ) {
          throw new FirestoreConflictError(errBody);
        }
        throw new Error(`Firestore commit failed (${resp.status}): ${errBody}`);
      }
      if (!resp.ok) {
        const errBody = await resp.text();
        throw new Error(`Firestore commit failed (${resp.status}): ${errBody}`);
      }
      return resp.json();
    },

    async createIfAbsent(collection, docId, data) {
      return this.commitWrites([
        {
          currentDocument: { exists: false },
          update: {
            name: this.docPath(collection, docId),
            ...encodeFirestoreDocument(data),
          },
        },
      ]);
    },

    async updatePatchIfMatch(collection, docId, patchData, updateTime) {
      const fieldPaths = Object.keys(patchData);
      const write = {
        updateMask: { fieldPaths },
        update: {
          name: this.docPath(collection, docId),
          ...encodeFirestoreDocument(patchData),
        },
      };
      if (updateTime) {
        write.currentDocument = { updateTime };
      } else {
        write.currentDocument = { exists: true };
      }
      return this.commitWrites([write]);
    },
  };
}
