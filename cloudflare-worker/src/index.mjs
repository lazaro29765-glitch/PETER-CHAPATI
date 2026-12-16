import { AuthVerificationError, verifyFirebaseIdToken } from "./firebaseAuth.mjs";
import { createFirestoreRestClient, FirestoreConflictError } from "./firestoreRest.mjs";
import {
  AzamPayNotConfiguredError,
  ValidationError,
  createFailClosedAzamPayGateway,
  normalizeSupportedProvider,
  normalizeTanzaniaPhone,
  providerDisplayName,
} from "./azampay.mjs";

const DEFAULT_APPROVED_CATALOG = {
  chapati: { title: "Chapati", subtitle: "Fresh handmade flaky chapati", basePrice: 600, isAvailable: true },
  beans: { title: "Beans", subtitle: "Slow-cooked spiced yellow beans", basePrice: 500, isAvailable: true },
  milk: { title: "Hot Milk", subtitle: "Steaming hot fresh whole milk", basePrice: 1000, isAvailable: true },
  juice: { title: "Fresh Juice", subtitle: "100% pure cold-pressed fruit juice", basePrice: 1000, isAvailable: true },
  maini: { title: "Maini Roast", subtitle: "Pan-roasted tender spiced liver", basePrice: 1500, isAvailable: true },
};

function jsonResponse(body, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...extraHeaders,
    },
  });
}

function formatSequentialOrderNumber(sequenceNumber) {
  return "#" + String(sequenceNumber).padStart(4, "0");
}

function formatEatTimeShort(nowMs) {
  try {
    return new Intl.DateTimeFormat("en-US", {
      timeZone: "Africa/Dar_es_Salaam",
      hour: "numeric",
      minute: "2-digit",
      hour12: true,
    }).format(new Date(nowMs));
  } catch {
    return "Just now";
  }
}

function sanitizeText(raw, maxLen) {
  if (typeof raw !== "string") return "";
  return raw.replace(/[\u0000-\u001F\u007F]/g, " ").trim().slice(0, maxLen);
}

function isValidId(value) {
  return typeof value === "string" && value.length > 0 && value.length <= 128 && /^[a-zA-Z0-9_.-]+$/.test(value);
}

async function sha256Hex(text) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export async function calculateServerPricing(store, rawItems, fulfillmentType) {
  if (!Array.isArray(rawItems) || rawItems.length === 0 || rawItems.length > 50) {
    throw new ValidationError("Order must contain between 1 and 50 items.");
  }

  const menuDocs = await store.listCollection("menu_items", 200);
  const menuMap = new Map();
  for (const doc of menuDocs) {
    const code = String(doc.data?.code || doc.id || "").trim().toLowerCase();
    if (code) menuMap.set(code, doc.data);
  }

  const resolvedItems = [];
  let itemsSubtotal = 0;

  for (const raw of rawItems) {
    const code = sanitizeText(raw?.menuItemCode || raw?.id || "", 64).toLowerCase();
    const quantity = Number(raw?.quantity);
    if (!code || !Number.isInteger(quantity) || quantity <= 0 || quantity > 100) {
      throw new ValidationError(`Invalid cart item quantity or code for '${code || "unknown"}'.`);
    }

    const menuRecord = menuMap.get(code) || DEFAULT_APPROVED_CATALOG[code];
    if (!menuRecord) {
      throw new ValidationError(`Unknown menu item '${code}'.`, "UNKNOWN_MENU_ITEM", 400);
    }
    if (menuRecord.isAvailable === false) {
      throw new ValidationError(`${menuRecord.title || code} is currently unavailable.`, "ITEM_UNAVAILABLE", 400);
    }

    const unitPrice = Number(menuRecord.basePrice);
    if (!Number.isInteger(unitPrice) || unitPrice < 0) {
      throw new Error(`Invalid menu basePrice on server for '${code}'.`);
    }

    itemsSubtotal += unitPrice * quantity;
    const itemEntry = {
      id: sanitizeText(raw?.id || code, 64) || code,
      menuItemCode: code,
      name: String(menuRecord.title || code),
      description: String(menuRecord.subtitle || ""),
      unitPrice,
      quantity,
    };
    const selectedOption = sanitizeText(raw?.selectedOption || "", 60);
    if (selectedOption) {
      itemEntry.selectedOption = selectedOption;
    }
    resolvedItems.push(itemEntry);
  }

  let deliveryFee = 0;
  if (fulfillmentType === "DELIVERY") {
    const deliveryDoc = await store.getDoc("business_settings", "delivery_pricing");
    const isConfigured = deliveryDoc?.data?.isConfigured === true;
    const baseFee = Number(deliveryDoc?.data?.baseDeliveryFee || 0);
    const threshold = Number(deliveryDoc?.data?.freeDeliveryThreshold || 0);
    if (isConfigured && Number.isInteger(baseFee) && baseFee > 0) {
      deliveryFee = threshold > 0 && itemsSubtotal >= threshold ? 0 : baseFee;
    }
  }

  let serviceFee = 0;
  const serviceFeeDoc = await store.getDoc("business_settings", "service_fee");
  if (serviceFeeDoc?.data?.enabled === true) {
    const configuredServiceFee = Number(serviceFeeDoc.data.fee || 0);
    if (Number.isInteger(configuredServiceFee) && configuredServiceFee > 0) {
      serviceFee = configuredServiceFee;
    }
  }

  const totalSpent = itemsSubtotal + deliveryFee + serviceFee;
  if (!Number.isInteger(totalSpent) || totalSpent <= 0) {
    throw new ValidationError("Order total must be greater than zero.");
  }

  return {
    resolvedItems,
    itemsSubtotal,
    deliveryFee,
    serviceFee,
    totalSpent,
  };
}

async function allocateOrderAndTransaction(store, {
  userId,
  canonicalProvider,
  displayProvider,
  canonicalPhone,
  senderName,
  fulfillmentType,
  deliveryAddress,
  deliveryDirections,
  reservationDate,
  reservationTime,
  partySize,
  specialInstructions,
  pricing,
  ttlSeconds,
  idempotencyKeyHash,
  nowMs,
}) {
  const maxAttempts = 5;
  for (let attempt = 0; attempt < maxAttempts; attempt++) {
    const counterDoc = await store.getDoc("counters", "orders");
    const currentNum = counterDoc ? Number(counterDoc.data?.currentNumber || 0) : 0;
    const nextNumber = currentNum + 1;
    const formattedOrderNumber = formatSequentialOrderNumber(nextNumber);
    const orderId = `ord_${crypto.randomUUID().replace(/-/g, "").slice(0, 20)}`;
    const transactionId = `tx_${crypto.randomUUID().replace(/-/g, "").slice(0, 22)}`;
    const expiresAtMs = nowMs + ttlSeconds * 1000;
    const nowDate = new Date(nowMs);

    const orderDoc = {
      orderId,
      orderNumber: formattedOrderNumber,
      refNumber: formattedOrderNumber,
      orderedTime: formatEatTimeShort(nowMs),
      status: "PENDING_PAYMENT",
      userId,
      items: pricing.resolvedItems,
      itemsSubtotal: pricing.itemsSubtotal,
      deliveryFee: pricing.deliveryFee,
      serviceFee: pricing.serviceFee,
      totalSpent: pricing.totalSpent,
      fulfillmentType,
      paymentProvider: displayProvider,
      senderName: senderName || "Customer",
      senderPhone: canonicalPhone,
      paymentStatus: "PROCESSING",
      paymentMethod: "AZAMPAY_STK",
      paymentTransactionId: transactionId,
      paymentInitiatedAtMillis: nowMs,
      paymentExpiresAtMillis: expiresAtMs,
      estimatedPrepMinutes: 20,
      createdAt: nowDate,
      updatedAt: nowDate,
    };

    if (deliveryAddress) orderDoc.deliveryAddress = deliveryAddress;
    if (deliveryDirections) orderDoc.deliveryDirections = deliveryDirections;
    if (reservationDate) orderDoc.reservationDate = reservationDate;
    if (reservationTime) orderDoc.reservationTime = reservationTime;
    if (partySize) orderDoc.partySize = partySize;
    if (specialInstructions) orderDoc.specialInstructions = specialInstructions;

    const txDoc = {
      transactionId,
      orderId,
      orderNumber: formattedOrderNumber,
      userId,
      provider: canonicalProvider,
      providerDisplay: displayProvider,
      msisdn: canonicalPhone,
      amountTzs: pricing.totalSpent,
      currency: "TZS",
      status: "PROCESSING",
      idempotencyKeyHash,
      initiatedAtMillis: nowMs,
      expiresAtMillis: expiresAtMs,
      callbackCount: 0,
      createdAt: nowDate,
      updatedAt: nowDate,
    };

    const counterWrite = counterDoc
      ? {
          currentDocument: { updateTime: counterDoc.updateTime },
          update: {
            name: store.docPath("counters", "orders"),
            fields: {
              currentNumber: { integerValue: String(nextNumber) },
              updatedAt: { timestampValue: nowDate.toISOString() },
            },
          },
        }
      : {
          currentDocument: { exists: false },
          update: {
            name: store.docPath("counters", "orders"),
            fields: {
              currentNumber: { integerValue: "1" },
              updatedAt: { timestampValue: nowDate.toISOString() },
            },
          },
        };

    // Build writes using firestoreRest encoding helper indirectly via full document write
    const { encodeFirestoreDocument } = await import("./firestoreRest.mjs");
    try {
      await store.commitWrites([
        counterWrite,
        {
          currentDocument: { exists: false },
          update: {
            name: store.docPath("orders", orderId),
            ...encodeFirestoreDocument(orderDoc),
          },
        },
        {
          currentDocument: { exists: false },
          update: {
            name: store.docPath("payment_transactions", transactionId),
            ...encodeFirestoreDocument(txDoc),
          },
        },
      ]);
      return { orderId, orderNumber: formattedOrderNumber, transactionId, expiresAtMs };
    } catch (err) {
      if (err instanceof FirestoreConflictError && attempt < maxAttempts - 1) {
        continue;
      }
      throw err;
    }
  }
  throw new FirestoreConflictError("Counter contention exceeded retries.");
}

export function createPaymentApp(deps = {}) {
  function getStore(env) {
    if (deps.store) return deps.store;
    if (!env?.FIREBASE_PROJECT_ID || !env?.FIRESTORE_DATABASE_ID || !env?.FIREBASE_SERVICE_ACCOUNT_JSON) {
      throw new Error("Server misconfigured: Firebase environment variables/secrets missing.");
    }
    return createFirestoreRestClient({
      projectId: env.FIREBASE_PROJECT_ID,
      databaseId: env.FIRESTORE_DATABASE_ID,
      serviceAccountJson: env.FIREBASE_SERVICE_ACCOUNT_JSON,
    });
  }

  function getGateway(env) {
    if (deps.gateway) return deps.gateway;
    return createFailClosedAzamPayGateway(env);
  }

  function verifyAuth(token, env) {
    if (deps.verifyFirebaseIdToken) {
      return deps.verifyFirebaseIdToken(token, env?.FIREBASE_PROJECT_ID);
    }
    return verifyFirebaseIdToken(token, env?.FIREBASE_PROJECT_ID);
  }

  function nowMillis() {
    return typeof deps.now === "function" ? deps.now() : Date.now();
  }

  async function requireAuth(request, env) {
    const authHeader = request.headers.get("Authorization") || "";
    const match = /^Bearer\s+(.+)$/i.exec(authHeader);
    if (!match) {
      throw new AuthVerificationError("Missing Authorization Bearer token");
    }
    return verifyAuth(match[1].trim(), env);
  }

  async function handleInitiate(request, env) {
    const authUser = await requireAuth(request, env);
    const idempotencyHeader = sanitizeText(request.headers.get("Idempotency-Key") || "", 128);
    if (idempotencyHeader.length < 8) {
      throw new ValidationError("Missing or short Idempotency-Key header.", "MISSING_IDEMPOTENCY_KEY", 400);
    }

    let body;
    try {
      body = await request.json();
    } catch {
      throw new ValidationError("Invalid JSON request body.");
    }

    const canonicalProvider = normalizeSupportedProvider(body?.provider);
    const displayProvider = providerDisplayName(canonicalProvider);
    const canonicalPhone = normalizeTanzaniaPhone(body?.phone);
    const fulfillmentType = String(body?.fulfillmentType || "DELIVERY").trim().toUpperCase();
    if (fulfillmentType !== "DELIVERY" && fulfillmentType !== "DINE_IN") {
      throw new ValidationError("Invalid fulfillmentType.");
    }

    const deliveryAddress = sanitizeText(body?.deliveryAddress || "", 300);
    const deliveryDirections = sanitizeText(body?.deliveryDirections || "", 300);
    const reservationDate = sanitizeText(body?.reservationDate || "", 40);
    const reservationTime = sanitizeText(body?.reservationTime || "", 40);
    const specialInstructions = sanitizeText(body?.specialInstructions || "", 500);
    const senderName = sanitizeText(body?.senderName || "", 120);
    const partySizeNum = body?.partySize != null ? Number(body.partySize) : null;
    if (partySizeNum !== null && (!Number.isInteger(partySizeNum) || partySizeNum < 1 || partySizeNum > 100)) {
      throw new ValidationError("Invalid partySize.");
    }

    const gateway = getGateway(env);
    // Fail closed BEFORE mutating orders/counters if official AzamPay docs & credentials aren't wired yet
    gateway.assertConfigured();

    const store = getStore(env);
    const keyHash = await sha256Hex(`${authUser.uid}:${idempotencyHeader}`);
    const lockId = `idem_${keyHash.slice(0, 48)}`;
    const nowMs = nowMillis();
    const ttlSeconds = Number.parseInt(env?.PAYMENT_TTL_SECONDS || "180", 10) || 180;

    // 1. Check / acquire idempotency lock BEFORE creating order or calling AzamPay
    try {
      await store.createIfAbsent("payment_idempotency", lockId, {
        userId: authUser.uid,
        status: "IN_PROGRESS",
        provider: canonicalProvider,
        msisdn: canonicalPhone,
        createdAtMillis: nowMs,
        updatedAt: new Date(nowMs),
      });
    } catch (err) {
      if (err instanceof FirestoreConflictError) {
        const existingLock = await store.getDoc("payment_idempotency", lockId);
        if (!existingLock || existingLock.data?.userId !== authUser.uid) {
          return jsonResponse({ ok: false, error: "IDEMPOTENCY_CONFLICT" }, 409);
        }
        if (existingLock.data?.orderId && existingLock.data?.transactionId) {
          const existingTx = await store.getDoc("payment_transactions", existingLock.data.transactionId);
          return jsonResponse({
            ok: true,
            idempotent: true,
            orderId: existingLock.data.orderId,
            orderNumber: existingLock.data.orderNumber,
            transactionId: existingLock.data.transactionId,
            paymentStatus: existingTx?.data?.status || "PROCESSING",
            amountTzs: existingTx?.data?.amountTzs || 0,
            expiresAtMillis: existingTx?.data?.expiresAtMillis || 0,
          }, 200);
        }
        return jsonResponse({
          ok: false,
          error: "REQUEST_IN_PROGRESS",
          message: "Payment initiation is already in progress. Please wait.",
        }, 409);
      }
      throw err;
    }

    // 2. Compute authoritative pricing server-side
    const pricing = await calculateServerPricing(store, body?.items, fulfillmentType);

    // 3. Allocate sequential order + transaction atomically
    const { orderId, orderNumber, transactionId, expiresAtMs } = await allocateOrderAndTransaction(store, {
      userId: authUser.uid,
      canonicalProvider,
      displayProvider,
      canonicalPhone,
      senderName,
      fulfillmentType,
      deliveryAddress,
      deliveryDirections,
      reservationDate,
      reservationTime,
      partySize: partySizeNum,
      specialInstructions,
      pricing,
      ttlSeconds,
      idempotencyKeyHash: keyHash,
      nowMs,
    });

    // Save reference onto idempotency lock for safe retries
    await store.updatePatchIfMatch("payment_idempotency", lockId, {
      orderId,
      orderNumber,
      transactionId,
      status: "DISPATCHED",
      updatedAt: new Date(nowMs),
    });

    // 4. Trigger AzamPay STK push
    try {
      const pushResult = await gateway.initiateStkPush({
        externalId: transactionId,
        orderId,
        orderNumber,
        provider: canonicalProvider,
        msisdn: canonicalPhone,
        amountTzs: pricing.totalSpent,
        currency: "TZS",
      });

      const txDoc = await store.getDoc("payment_transactions", transactionId);
      const orderDoc = await store.getDoc("orders", orderId);
      const patchAt = nowMillis();
      await store.commitWrites([
        {
          currentDocument: txDoc?.updateTime ? { updateTime: txDoc.updateTime } : { exists: true },
          updateMask: { fieldPaths: ["gatewayReference", "updatedAt"] },
          update: {
            name: store.docPath("payment_transactions", transactionId),
            fields: {
              gatewayReference: { stringValue: String(pushResult.gatewayReference || transactionId) },
              updatedAt: { timestampValue: new Date(patchAt).toISOString() },
            },
          },
        },
        {
          currentDocument: orderDoc?.updateTime ? { updateTime: orderDoc.updateTime } : { exists: true },
          updateMask: { fieldPaths: ["gatewayReference", "updatedAt"] },
          update: {
            name: store.docPath("orders", orderId),
            fields: {
              gatewayReference: { stringValue: String(pushResult.gatewayReference || transactionId) },
              updatedAt: { timestampValue: new Date(patchAt).toISOString() },
            },
          },
        },
      ]);

      return jsonResponse({
        ok: true,
        idempotent: false,
        orderId,
        orderNumber,
        transactionId,
        gatewayReference: pushResult.gatewayReference || transactionId,
        paymentStatus: "PROCESSING",
        amountTzs: pricing.totalSpent,
        itemsSubtotal: pricing.itemsSubtotal,
        deliveryFee: pricing.deliveryFee,
        serviceFee: pricing.serviceFee,
        expiresAtMillis: expiresAtMs,
      }, 200);
    } catch (err) {
      const failAt = nowMillis();
      const failureReason = sanitizeText(err?.message || "Payment prompt failed.", 280);
      await store.updatePatchIfMatch("payment_transactions", transactionId, {
        status: "FAILED",
        failureReason,
        updatedAt: new Date(failAt),
      });
      await store.updatePatchIfMatch("orders", orderId, {
        paymentStatus: "FAILED",
        paymentFailureReason: failureReason,
        updatedAt: new Date(failAt),
      });
      throw err;
    }
  }

  async function finalizeVerifiedPayment(store, {
    transactionDoc,
    verifiedStatus,
    verifiedAmountTzs,
    verifiedCurrency,
    gatewayReference,
    failureReason,
    nowMs,
  }) {
    const tx = transactionDoc.data;
    if (tx.status === "PAID") {
      return { alreadyProcessed: true, paymentStatus: "PAID", orderId: tx.orderId, transactionId: tx.transactionId };
    }

    const orderDoc = await store.getDoc("orders", tx.orderId);
    if (!orderDoc) {
      throw new ValidationError("Referenced order not found.", "ORDER_NOT_FOUND", 404);
    }

    if (verifiedStatus === "PAID") {
      if (String(verifiedCurrency || "").toUpperCase() !== "TZS") {
        throw new ValidationError("Currency mismatch on verified transaction.", "CURRENCY_MISMATCH", 422);
      }
      if (!Number.isFinite(verifiedAmountTzs) || verifiedAmountTzs < Number(tx.amountTzs)) {
        throw new ValidationError("Paid amount is less than expected order total.", "AMOUNT_MISMATCH", 422);
      }

      const txPatch = {
        status: "PAID",
        paidAmountTzs: verifiedAmountTzs,
        paidAtMillis: nowMs,
        gatewayReference: gatewayReference || tx.gatewayReference || tx.transactionId,
        callbackCount: Number(tx.callbackCount || 0) + 1,
        updatedAt: new Date(nowMs),
      };
      const orderPatch = {
        paymentStatus: "PAID",
        status: "PAYMENT_VERIFIED",
        paidAmountTzs: verifiedAmountTzs,
        paidAtMillis: nowMs,
        gatewayReference: gatewayReference || orderDoc.data.gatewayReference || tx.transactionId,
        updatedAt: new Date(nowMs),
      };

      const { encodeFirestoreDocument } = await import("./firestoreRest.mjs");
      await store.commitWrites([
        {
          currentDocument: { updateTime: transactionDoc.updateTime },
          updateMask: { fieldPaths: Object.keys(txPatch) },
          update: {
            name: store.docPath("payment_transactions", tx.transactionId),
            ...encodeFirestoreDocument(txPatch),
          },
        },
        {
          currentDocument: { updateTime: orderDoc.updateTime },
          updateMask: { fieldPaths: Object.keys(orderPatch) },
          update: {
            name: store.docPath("orders", tx.orderId),
            ...encodeFirestoreDocument(orderPatch),
          },
        },
      ]);

      return { alreadyProcessed: false, paymentStatus: "PAID", orderId: tx.orderId, transactionId: tx.transactionId };
    }

    const terminalStatus = verifiedStatus === "EXPIRED" ? "EXPIRED" : "FAILED";
    const txPatch = {
      status: terminalStatus,
      failureReason: sanitizeText(failureReason || "Payment was not completed.", 280),
      callbackCount: Number(tx.callbackCount || 0) + 1,
      updatedAt: new Date(nowMs),
    };
    const orderPatch = {
      paymentStatus: terminalStatus,
      paymentFailureReason: txPatch.failureReason,
      updatedAt: new Date(nowMs),
    };

    const { encodeFirestoreDocument } = await import("./firestoreRest.mjs");
    await store.commitWrites([
      {
        currentDocument: { updateTime: transactionDoc.updateTime },
        updateMask: { fieldPaths: Object.keys(txPatch) },
        update: {
          name: store.docPath("payment_transactions", tx.transactionId),
          ...encodeFirestoreDocument(txPatch),
        },
      },
      {
        currentDocument: { updateTime: orderDoc.updateTime },
        updateMask: { fieldPaths: Object.keys(orderPatch) },
        update: {
          name: store.docPath("orders", tx.orderId),
          ...encodeFirestoreDocument(orderPatch),
        },
      },
    ]);

    return { alreadyProcessed: false, paymentStatus: terminalStatus, orderId: tx.orderId, transactionId: tx.transactionId };
  }

  async function handleCallback(request, env) {
    const gateway = getGateway(env);
    gateway.assertConfigured();

    const parsed = await gateway.verifyAndParseCallback(request);
    if (!parsed || !isValidId(parsed.externalId)) {
      throw new ValidationError("Callback missing valid transaction reference.", "INVALID_CALLBACK", 400);
    }

    const store = getStore(env);
    const txDoc = await store.getDoc("payment_transactions", parsed.externalId);
    if (!txDoc) {
      return jsonResponse({ ok: false, error: "TRANSACTION_NOT_FOUND" }, 404);
    }

    // Duplicate callback guard: return idempotently without calling requery or double-mutating
    if (txDoc.data.status === "PAID") {
      return jsonResponse({
        ok: true,
        idempotent: true,
        paymentStatus: "PAID",
        orderId: txDoc.data.orderId,
        transactionId: txDoc.data.transactionId,
      }, 200);
    }

    // Server-to-server authoritative verification against AzamPay before trusting callback
    const verified = await gateway.requeryTransaction({
      externalId: txDoc.data.transactionId,
      gatewayReference: parsed.gatewayReference || txDoc.data.gatewayReference,
    });

    if (!verified || !["PAID", "FAILED", "EXPIRED"].includes(verified.status)) {
      return jsonResponse({
        ok: true,
        idempotent: false,
        paymentStatus: txDoc.data.status || "PROCESSING",
        orderId: txDoc.data.orderId,
        transactionId: txDoc.data.transactionId,
      }, 200);
    }

    try {
      const outcome = await finalizeVerifiedPayment(store, {
        transactionDoc: txDoc,
        verifiedStatus: verified.status,
        verifiedAmountTzs: verified.amountTzs,
        verifiedCurrency: verified.currency,
        gatewayReference: verified.gatewayReference || parsed.gatewayReference,
        failureReason: verified.reason || parsed.reason,
        nowMs: nowMillis(),
      });
      return jsonResponse({ ok: true, idempotent: outcome.alreadyProcessed, ...outcome }, 200);
    } catch (err) {
      if (err instanceof FirestoreConflictError) {
        const latestTx = await store.getDoc("payment_transactions", txDoc.data.transactionId);
        if (latestTx?.data?.status === "PAID") {
          return jsonResponse({
            ok: true,
            idempotent: true,
            paymentStatus: "PAID",
            orderId: latestTx.data.orderId,
            transactionId: latestTx.data.transactionId,
          }, 200);
        }
      }
      throw err;
    }
  }

  async function handleStatus(request, env) {
    const authUser = await requireAuth(request, env);
    const url = new URL(request.url);
    const transactionId = sanitizeText(url.searchParams.get("transactionId") || "", 128);
    const orderId = sanitizeText(url.searchParams.get("orderId") || "", 128);

    const store = getStore(env);
    let txDoc = null;
    if (isValidId(transactionId)) {
      txDoc = await store.getDoc("payment_transactions", transactionId);
    } else if (isValidId(orderId)) {
      const orderDoc = await store.getDoc("orders", orderId);
      if (!orderDoc) {
        return jsonResponse({ ok: false, error: "ORDER_NOT_FOUND" }, 404);
      }
      if (orderDoc.data.userId !== authUser.uid) {
        return jsonResponse({ ok: false, error: "FORBIDDEN" }, 403);
      }
      if (orderDoc.data.paymentTransactionId) {
        txDoc = await store.getDoc("payment_transactions", orderDoc.data.paymentTransactionId);
      } else {
        return jsonResponse({
          ok: true,
          orderId: orderDoc.id,
          orderNumber: orderDoc.data.orderNumber,
          paymentStatus: orderDoc.data.paymentStatus,
          orderStatus: orderDoc.data.status,
          amountTzs: orderDoc.data.totalSpent,
        }, 200);
      }
    } else {
      throw new ValidationError("Provide transactionId or orderId query parameter.");
    }

    if (!txDoc) {
      return jsonResponse({ ok: false, error: "TRANSACTION_NOT_FOUND" }, 404);
    }
    if (txDoc.data.userId !== authUser.uid) {
      return jsonResponse({ ok: false, error: "FORBIDDEN" }, 403);
    }

    const nowMs = nowMillis();
    const gateway = getGateway(env);

    // If still PROCESSING, optionally verify via AzamPay requery if configured, or expire on timeout
    if (txDoc.data.status === "PROCESSING") {
      if (gateway.isConfigured()) {
        const verified = await gateway.requeryTransaction({
          externalId: txDoc.data.transactionId,
          gatewayReference: txDoc.data.gatewayReference,
        });
        if (verified && ["PAID", "FAILED", "EXPIRED"].includes(verified.status)) {
          const outcome = await finalizeVerifiedPayment(store, {
            transactionDoc: txDoc,
            verifiedStatus: verified.status,
            verifiedAmountTzs: verified.amountTzs,
            verifiedCurrency: verified.currency,
            gatewayReference: verified.gatewayReference,
            failureReason: verified.reason,
            nowMs,
          });
          return jsonResponse({
            ok: true,
            orderId: txDoc.data.orderId,
            orderNumber: txDoc.data.orderNumber,
            transactionId: txDoc.data.transactionId,
            paymentStatus: outcome.paymentStatus,
            amountTzs: txDoc.data.amountTzs,
            expiresAtMillis: txDoc.data.expiresAtMillis,
          }, 200);
        }
      }

      if (txDoc.data.expiresAtMillis && nowMs > Number(txDoc.data.expiresAtMillis)) {
        const outcome = await finalizeVerifiedPayment(store, {
          transactionDoc: txDoc,
          verifiedStatus: "EXPIRED",
          verifiedAmountTzs: 0,
          verifiedCurrency: "TZS",
          failureReason: "Payment confirmation timed out.",
          nowMs,
        });
        return jsonResponse({
          ok: true,
          orderId: txDoc.data.orderId,
          orderNumber: txDoc.data.orderNumber,
          transactionId: txDoc.data.transactionId,
          paymentStatus: outcome.paymentStatus,
          amountTzs: txDoc.data.amountTzs,
          expiresAtMillis: txDoc.data.expiresAtMillis,
        }, 200);
      }
    }

    return jsonResponse({
      ok: true,
      orderId: txDoc.data.orderId,
      orderNumber: txDoc.data.orderNumber,
      transactionId: txDoc.data.transactionId,
      paymentStatus: txDoc.data.status,
      amountTzs: txDoc.data.amountTzs,
      expiresAtMillis: txDoc.data.expiresAtMillis || 0,
      failureReason: txDoc.data.failureReason || null,
    }, 200);
  }

  return {
    async fetch(request, env) {
      const url = new URL(request.url);
      try {
        if (request.method === "GET" && url.pathname === "/health") {
          return jsonResponse({
            ok: true,
            service: "peter-chapati-payments",
            azampayConfigured: getGateway(env).isConfigured(),
            supportedProviders: ["MIXX_BY_YAS", "MPESA"],
          }, 200);
        }
        if (request.method === "POST" && url.pathname === "/payments/azampay/initiate") {
          return await handleInitiate(request, env);
        }
        if (request.method === "POST" && url.pathname === "/payments/azampay/callback") {
          return await handleCallback(request, env);
        }
        if (request.method === "GET" && url.pathname === "/payments/azampay/status") {
          return await handleStatus(request, env);
        }
        return jsonResponse({ ok: false, error: "NOT_FOUND" }, 404);
      } catch (err) {
        if (
          err instanceof AuthVerificationError ||
          err instanceof ValidationError ||
          err instanceof AzamPayNotConfiguredError ||
          err?.status === 401 ||
          err?.status === 403
        ) {
          return jsonResponse(
            {
              ok: false,
              error: err.code || (err.status === 401 ? "UNAUTHORIZED" : "ERROR"),
              message: err.message,
            },
            err.status || 400
          );
        }
        if (err instanceof FirestoreConflictError) {
          return jsonResponse(
            { ok: false, error: "CONFLICT", message: "Concurrent state update; please retry." },
            409
          );
        }
        return jsonResponse(
          { ok: false, error: "INTERNAL_ERROR", message: "Payment service error." },
          500
        );
      }
    },
  };
}

export default createPaymentApp();
