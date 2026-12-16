import test from "node:test";
import assert from "node:assert/strict";
import { createPaymentApp } from "../src/index.mjs";
import { FirestoreConflictError, decodeFirestoreFields } from "../src/firestoreRest.mjs";

function createInMemoryFirestoreStore(seed = {}) {
  const collections = new Map();
  let version = 1;

  for (const [col, docs] of Object.entries(seed)) {
    const colMap = new Map();
    for (const [id, data] of Object.entries(docs)) {
      colMap.set(id, { id, updateTime: `v${version++}`, data: structuredClone(data) });
    }
    collections.set(col, colMap);
  }

  function ensureCol(name) {
    if (!collections.has(name)) collections.set(name, new Map());
    return collections.get(name);
  }

  return {
    _collections: collections,
    docPath(collection, docId) {
      return `projects/test-proj/databases/test-db/documents/${collection}/${docId}`;
    },
    async getDoc(collection, docId) {
      const doc = ensureCol(collection).get(docId);
      return doc ? { ...doc, data: structuredClone(doc.data) } : null;
    },
    async listCollection(collection) {
      return Array.from(ensureCol(collection).values()).map((d) => ({
        ...d,
        data: structuredClone(d.data),
      }));
    },
    async createIfAbsent(collection, docId, data) {
      const col = ensureCol(collection);
      if (col.has(docId)) {
        throw new FirestoreConflictError(`Document ${collection}/${docId} already exists`);
      }
      col.set(docId, { id: docId, updateTime: `v${version++}`, data: structuredClone(data) });
    },
    async updatePatchIfMatch(collection, docId, patchData, updateTime) {
      const col = ensureCol(collection);
      const existing = col.get(docId);
      if (!existing) throw new FirestoreConflictError(`Missing ${collection}/${docId}`);
      if (updateTime && existing.updateTime !== updateTime) {
        throw new FirestoreConflictError(`Stale updateTime on ${collection}/${docId}`);
      }
      col.set(docId, {
        id: docId,
        updateTime: `v${version++}`,
        data: { ...existing.data, ...structuredClone(patchData) },
      });
    },
    async commitWrites(writes) {
      // Pre-validate all preconditions atomically
      for (const write of writes) {
        const parts = write.update.name.split("/");
        const docId = parts.pop();
        const colName = parts.pop();
        const col = ensureCol(colName);
        const existing = col.get(docId);
        if (write.currentDocument?.exists === false && existing) {
          throw new FirestoreConflictError(`ALREADY_EXISTS: ${colName}/${docId}`);
        }
        if (write.currentDocument?.exists === true && !existing) {
          throw new FirestoreConflictError(`NOT_FOUND: ${colName}/${docId}`);
        }
        if (write.currentDocument?.updateTime && existing?.updateTime !== write.currentDocument.updateTime) {
          throw new FirestoreConflictError(`PRECONDITION_FAILED: ${colName}/${docId}`);
        }
      }
      // Apply writes
      for (const write of writes) {
        const parts = write.update.name.split("/");
        const docId = parts.pop();
        const colName = parts.pop();
        const col = ensureCol(colName);
        const decoded = decodeFirestoreFields(write.update.fields || {});
        const existing = col.get(docId);
        const nextData = write.updateMask && existing
          ? { ...existing.data, ...decoded }
          : decoded;
        col.set(docId, {
          id: docId,
          updateTime: `v${version++}`,
          data: nextData,
        });
      }
      return { writeResults: writes.map(() => ({ updateTime: `v${version}` })) };
    },
  };
}

const baseEnv = {
  FIREBASE_PROJECT_ID: "test-proj",
  FIRESTORE_DATABASE_ID: "test-db",
  PAYMENT_TTL_SECONDS: "180",
};

const baseSeed = {
  menu_items: {
    chapati: { code: "chapati", title: "Chapati", subtitle: "Flaky", basePrice: 600, isAvailable: true },
    beans: { code: "beans", title: "Beans", subtitle: "Yellow beans", basePrice: 500, isAvailable: true },
  },
  business_settings: {
    delivery_pricing: { isConfigured: true, baseDeliveryFee: 1000, freeDeliveryThreshold: 5000 },
    service_fee: { enabled: true, fee: 200 },
  },
};

test("Default unconfigured AzamPay gateway fails closed with 501 AZAMPAY_DOCS_REQUIRED and never creates PAID orders", async () => {
  const store = createInMemoryFirestoreStore(baseSeed);
  const app = createPaymentApp({
    store,
    verifyFirebaseIdToken: async () => ({ uid: "alice_1", email: "alice@test.tz", emailVerified: true }),
  });

  const health = await app.fetch(new Request("https://worker.local/health"), baseEnv);
  assert.equal(health.status, 200);
  const healthJson = await health.json();
  assert.equal(healthJson.azampayConfigured, false);
  assert.deepEqual(healthJson.supportedProviders, ["MIXX_BY_YAS", "MPESA"]);

  const initResp = await app.fetch(
    new Request("https://worker.local/payments/azampay/initiate", {
      method: "POST",
      headers: {
        Authorization: "Bearer valid_token",
        "Idempotency-Key": "idem-unconfigured-1",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        provider: "M-Pesa",
        phone: "0712345678",
        fulfillmentType: "DELIVERY",
        items: [{ menuItemCode: "chapati", quantity: 2 }],
      }),
    }),
    baseEnv
  );
  assert.equal(initResp.status, 501);
  const initJson = await initResp.json();
  assert.equal(initJson.error, "AZAMPAY_DOCS_REQUIRED");
  assert.equal(store._collections.get("orders")?.size || 0, 0);

  const cbResp = await app.fetch(
    new Request("https://worker.local/payments/azampay/callback", {
      method: "POST",
      body: JSON.stringify({ externalId: "tx_fake" }),
    }),
    baseEnv
  );
  assert.equal(cbResp.status, 501);
});

test("Rejects unsupported providers (only Mixx by Yas and M-Pesa allowed) and invalid phones", async () => {
  const store = createInMemoryFirestoreStore(baseSeed);
  const app = createPaymentApp({
    store,
    verifyFirebaseIdToken: async () => ({ uid: "alice_1" }),
    gateway: {
      isConfigured: () => true,
      assertConfigured: () => {},
      initiateStkPush: async () => ({ gatewayReference: "GW-1" }),
    },
  });

  const badProvider = await app.fetch(
    new Request("https://worker.local/payments/azampay/initiate", {
      method: "POST",
      headers: {
        Authorization: "Bearer valid_token",
        "Idempotency-Key": "idem-bad-provider-1",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        provider: "Airtel Money",
        phone: "0712345678",
        fulfillmentType: "DELIVERY",
        items: [{ menuItemCode: "chapati", quantity: 1 }],
      }),
    }),
    baseEnv
  );
  assert.equal(badProvider.status, 400);
  assert.equal((await badProvider.json()).error, "UNSUPPORTED_PROVIDER");

  const badPhone = await app.fetch(
    new Request("https://worker.local/payments/azampay/initiate", {
      method: "POST",
      headers: {
        Authorization: "Bearer valid_token",
        "Idempotency-Key": "idem-bad-phone-1",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        provider: "Mixx by Yas",
        phone: "123",
        fulfillmentType: "DELIVERY",
        items: [{ menuItemCode: "chapati", quantity: 1 }],
      }),
    }),
    baseEnv
  );
  assert.equal(badPhone.status, 400);
  assert.equal((await badPhone.json()).error, "INVALID_PHONE");
});

test("Computes authoritative server pricing (ignoring client price tampering), enforces idempotency, and protects callbacks from forgery/duplicates", async () => {
  const store = createInMemoryFirestoreStore(baseSeed);
  let stkCalls = 0;
  let requeryCount = 0;
  let clockMs = 1_750_000_000_000;

  let mockedRequeryResult = { status: "PAID", amountTzs: 2400, currency: "TZS", gatewayReference: "AZM-999" };

  const mockGateway = {
    isConfigured: () => true,
    assertConfigured: () => {},
    async initiateStkPush(req) {
      stkCalls++;
      return { gatewayReference: `AZM-${req.externalId}` };
    },
    async verifyAndParseCallback(request) {
      if (request.headers.get("X-Test-Sig") !== "valid-secret") {
        const err = new Error("Invalid webhook signature");
        err.status = 401;
        throw err;
      }
      const data = await request.json();
      return { externalId: data.externalId, gatewayReference: data.gatewayReference };
    },
    async requeryTransaction() {
      requeryCount++;
      return mockedRequeryResult;
    },
  };

  const app = createPaymentApp({
    store,
    verifyFirebaseIdToken: async (tok) => ({ uid: tok === "bob_tok" ? "bob_2" : "alice_1" }),
    gateway: mockGateway,
    now: () => clockMs,
  });

  // Client tries to spoof unitPrice=1 and totalSpent=1 for 2 Chapati (2*600 + 1000 delivery + 200 service = 2400)
  const payload = {
    provider: "Lipa Namba Mixx by Yas",
    phone: "0712345678",
    fulfillmentType: "DELIVERY",
    senderName: "Alice",
    items: [{ menuItemCode: "chapati", quantity: 2, unitPrice: 1, totalPrice: 1 }],
    totalSpent: 1,
  };

  const resp1 = await app.fetch(
    new Request("https://worker.local/payments/azampay/initiate", {
      method: "POST",
      headers: {
        Authorization: "Bearer alice_tok",
        "Idempotency-Key": "idem-alice-order-1",
        "Content-Type": "application/json",
      },
      body: JSON.stringify(payload),
    }),
    baseEnv
  );
  assert.equal(resp1.status, 200);
  const json1 = await resp1.json();
  assert.equal(json1.amountTzs, 2400);
  assert.equal(json1.paymentStatus, "PROCESSING");
  assert.equal(json1.orderNumber, "#0001");
  assert.equal(stkCalls, 1);

  // Duplicate retry with same Idempotency-Key MUST NOT trigger a second STK push or second order
  const resp2 = await app.fetch(
    new Request("https://worker.local/payments/azampay/initiate", {
      method: "POST",
      headers: {
        Authorization: "Bearer alice_tok",
        "Idempotency-Key": "idem-alice-order-1",
        "Content-Type": "application/json",
      },
      body: JSON.stringify(payload),
    }),
    baseEnv
  );
  assert.equal(resp2.status, 200);
  const json2 = await resp2.json();
  assert.equal(json2.idempotent, true);
  assert.equal(json2.transactionId, json1.transactionId);
  assert.equal(stkCalls, 1);

  // Another user (Bob) cannot check Alice's payment status
  const bobStatus = await app.fetch(
    new Request(`https://worker.local/payments/azampay/status?transactionId=${json1.transactionId}`, {
      headers: { Authorization: "Bearer bob_tok" },
    }),
    baseEnv
  );
  assert.equal(bobStatus.status, 403);

  // Forged callback without valid signature must fail closed
  const forgedCb = await app.fetch(
    new Request("https://worker.local/payments/azampay/callback", {
      method: "POST",
      headers: { "X-Test-Sig": "forged", "Content-Type": "application/json" },
      body: JSON.stringify({ externalId: json1.transactionId }),
    }),
    baseEnv
  );
  assert.equal(forgedCb.status, 401);
  assert.equal((await store.getDoc("orders", json1.orderId)).data.paymentStatus, "PROCESSING");

  // Underpaid requery result MUST be rejected with 422 and NOT mark PAID
  mockedRequeryResult = { status: "PAID", amountTzs: 500, currency: "TZS", gatewayReference: "AZM-LOW" };
  const underpaidCb = await app.fetch(
    new Request("https://worker.local/payments/azampay/callback", {
      method: "POST",
      headers: { "X-Test-Sig": "valid-secret", "Content-Type": "application/json" },
      body: JSON.stringify({ externalId: json1.transactionId }),
    }),
    baseEnv
  );
  assert.equal(underpaidCb.status, 422);
  assert.equal((await store.getDoc("orders", json1.orderId)).data.paymentStatus, "PROCESSING");

  // Exact verified settlement marks order PAID & PAYMENT_VERIFIED
  mockedRequeryResult = { status: "PAID", amountTzs: 2400, currency: "TZS", gatewayReference: "AZM-OK" };
  const okCb = await app.fetch(
    new Request("https://worker.local/payments/azampay/callback", {
      method: "POST",
      headers: { "X-Test-Sig": "valid-secret", "Content-Type": "application/json" },
      body: JSON.stringify({ externalId: json1.transactionId, gatewayReference: "AZM-OK" }),
    }),
    baseEnv
  );
  assert.equal(okCb.status, 200);
  const okCbJson = await okCb.json();
  assert.equal(okCbJson.paymentStatus, "PAID");
  assert.equal(okCbJson.idempotent, false);

  const paidOrder = await store.getDoc("orders", json1.orderId);
  assert.equal(paidOrder.data.paymentStatus, "PAID");
  assert.equal(paidOrder.data.status, "PAYMENT_VERIFIED");
  assert.equal(paidOrder.data.paidAmountTzs, 2400);

  // Duplicate callback is cleanly idempotent and does not re-hit requery or mutate count
  const requeriesBeforeDup = requeryCount;
  const dupCb = await app.fetch(
    new Request("https://worker.local/payments/azampay/callback", {
      method: "POST",
      headers: { "X-Test-Sig": "valid-secret", "Content-Type": "application/json" },
      body: JSON.stringify({ externalId: json1.transactionId, gatewayReference: "AZM-OK" }),
    }),
    baseEnv
  );
  assert.equal(dupCb.status, 200);
  const dupJson = await dupCb.json();
  assert.equal(dupJson.idempotent, true);
  assert.equal(dupJson.paymentStatus, "PAID");
  assert.equal(requeryCount, requeriesBeforeDup);
});

test("Status endpoint expires stale PROCESSING transaction after TTL", async () => {
  let clockMs = 1_750_000_000_000;
  const store = createInMemoryFirestoreStore({
    ...baseSeed,
    orders: {
      ord_exp_1: {
        orderId: "ord_exp_1",
        orderNumber: "#0001",
        userId: "alice_1",
        status: "PENDING_PAYMENT",
        paymentStatus: "PROCESSING",
        totalSpent: 2400,
        paymentTransactionId: "tx_exp_1",
      },
    },
    payment_transactions: {
      tx_exp_1: {
        transactionId: "tx_exp_1",
        orderId: "ord_exp_1",
        orderNumber: "#0001",
        userId: "alice_1",
        status: "PROCESSING",
        amountTzs: 2400,
        expiresAtMillis: clockMs + 180_000,
      },
    },
  });

  const app = createPaymentApp({
    store,
    verifyFirebaseIdToken: async () => ({ uid: "alice_1" }),
    gateway: { isConfigured: () => false, assertConfigured: () => {} },
    now: () => clockMs + 200_000,
  });

  const resp = await app.fetch(
    new Request("https://worker.local/payments/azampay/status?transactionId=tx_exp_1", {
      headers: { Authorization: "Bearer alice_tok" },
    }),
    baseEnv
  );
  assert.equal(resp.status, 200);
  const body = await resp.json();
  assert.equal(body.paymentStatus, "EXPIRED");
  assert.equal((await store.getDoc("orders", "ord_exp_1")).data.paymentStatus, "EXPIRED");
});
