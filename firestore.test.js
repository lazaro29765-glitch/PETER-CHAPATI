const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validOrderData(userId, orderNumber = "ORD-PC-1001") {
  const now = new Date(Date.now() - 2000);
  return {
    orderId: orderNumber,
    orderNumber,
    refNumber: orderNumber,
    orderedTime: "10:30 AM",
    status: "PAYMENT_SUBMITTED",
    userId,
    items: [
      {
        id: "chapati",
        menuItemCode: "chapati",
        name: "Chapati",
        description: "Fresh handmade flaky chapati",
        unitPrice: 600,
        quantity: 2,
      },
    ],
    itemsSubtotal: 1200,
    deliveryFee: 0,
    serviceFee: 0,
    totalSpent: 1200,
    fulfillmentType: "DELIVERY",
    deliveryAddress: "Masaki, Dar es Salaam",
    paymentProvider: "Lipa Namba Mixx by Yas",
    senderName: "Alice Mushi",
    senderPhone: "0712345678",
    paymentStatus: "PENDING_VERIFICATION",
    estimatedPrepMinutes: 20,
    createdAt: now,
    updatedAt: now,
  };
}

function validUserProfileData(uid, role = "CUSTOMER") {
  const now = new Date(Date.now() - 2000);
  return {
    uid,
    email: `${uid}@example.com`,
    fullName: "Alice Mushi",
    phone: "0712345678",
    role,
    createdAt: now,
    updatedAt: now,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write orders or users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("orders").get());
  await assertFails(
    unauthDb.collection("orders").doc("ORD-PC-1001").set(validOrderData(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserProfileData(ALICE_UID))
  );
});

test("Authenticated user can create, read, submit payment, cancel, or auto-complete own valid order", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "peterchapati.dev@gmail.com",
    email_verified: true,
  }).firestore();
  const orderRef = aliceDb.collection("orders").doc("ORD-PC-1001");

  const pendingOrder = {
    ...validOrderData(ALICE_UID, "ORD-PC-1001"),
    status: "PENDING_PAYMENT",
    paymentStatus: "PENDING",
  };
  await assertSucceeds(orderRef.set(pendingOrder));
  await assertSucceeds(orderRef.get());
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );

  // Customer submits mobile money payment proof
  await assertSucceeds(
    orderRef.update({
      paymentProvider: "M-Pesa",
      senderName: "Alice Mushi",
      senderPhone: "0712345678",
      status: "PAYMENT_SUBMITTED",
      paymentStatus: "PENDING_VERIFICATION",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified Admin advances order to READY
  await assertSucceeds(
    adminDb.collection("orders").doc("ORD-PC-1001").update({
      status: "READY",
      paymentStatus: "VERIFIED",
      readyTimestamp: 1730000000000,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Customer can auto-complete an order once READY
  await assertSucceeds(
    orderRef.update({
      status: "COMPLETED",
      dateCompletedMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Customer privilege-escalation and payment/total/deletion tampering on orders is blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "peterchapati.dev@gmail.com",
    email_verified: true,
  }).firestore();

  // Customer cannot create an order already marked VERIFIED or PREPARING
  await assertFails(
    aliceDb.collection("orders").doc("ORD-FORGE-1").set({
      ...validOrderData(ALICE_UID, "ORD-FORGE-1"),
      status: "PREPARING",
      paymentStatus: "VERIFIED",
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ORD-FORGE-2").set({
      ...validOrderData(ALICE_UID, "ORD-FORGE-2"),
      status: "PAYMENT_SUBMITTED",
      paymentStatus: "VERIFIED",
    })
  );

  // Customer cannot create mismatched totalSpent != itemsSubtotal + deliveryFee + serviceFee
  await assertFails(
    aliceDb.collection("orders").doc("ORD-FORGE-TOTAL").set({
      ...validOrderData(ALICE_UID, "ORD-FORGE-TOTAL"),
      itemsSubtotal: 1200,
      deliveryFee: 1000,
      totalSpent: 100,
    })
  );

  // Valid customer order created in PAYMENT_SUBMITTED
  const orderRef = aliceDb.collection("orders").doc("ORD-TAMPER-1");
  await assertSucceeds(orderRef.set(validOrderData(ALICE_UID, "ORD-TAMPER-1")));

  // Customer cannot self-verify payment, change totalSpent, or jump to PREPARING/READY/COMPLETED
  await assertFails(
    orderRef.update({
      paymentStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    orderRef.update({
      status: "PREPARING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    orderRef.update({
      totalSpent: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Once Admin accepts & verifies order, customer CANNOT delete it
  await assertSucceeds(
    adminDb.collection("orders").doc("ORD-TAMPER-1").update({
      status: "PREPARING",
      paymentStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(orderRef.delete());

  // Customer CAN delete a separate order while still in PAYMENT_SUBMITTED
  const deletableRef = aliceDb.collection("orders").doc("ORD-DEL-PRE");
  await assertSucceeds(deletableRef.set(validOrderData(ALICE_UID, "ORD-DEL-PRE")));
  await assertSucceeds(deletableRef.delete());
});

test("Authenticated user cannot query orders without userId owner filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("orders").get());
});

test("Cross-user isolation: Alice cannot read, update, or delete Bob's order", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("orders")
      .doc("ORD-PC-BOB1")
      .set(validOrderData(BOB_UID, "ORD-PC-BOB1"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRef = aliceDb.collection("orders").doc("ORD-PC-BOB1");

  await assertFails(bobRef.get());
  await assertFails(
    bobRef.update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobRef.delete());
});

test("Invalid order payloads are rejected (spoofed userId, negative total, invalid status, future createdAt)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(
    aliceDb.collection("orders").doc("ORD-SPOOF").set(validOrderData(BOB_UID, "ORD-SPOOF"))
  );

  const negativeOrder = validOrderData(ALICE_UID, "ORD-NEG");
  negativeOrder.totalSpent = -100;
  await assertFails(aliceDb.collection("orders").doc("ORD-NEG").set(negativeOrder));

  const badStatusOrder = validOrderData(ALICE_UID, "ORD-STAT");
  badStatusOrder.status = "HACKED_STATUS";
  await assertFails(aliceDb.collection("orders").doc("ORD-STAT").set(badStatusOrder));

  const futureOrder = validOrderData(ALICE_UID, "ORD-FUT");
  futureOrder.createdAt = new Date(Date.now() + 3600 * 1000);
  await assertFails(aliceDb.collection("orders").doc("ORD-FUT").set(futureOrder));
});

test("User profile security: owner can create CUSTOMER profile, cannot self-assign ADMIN, cannot read other user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserProfileData(ALICE_UID, "CUSTOMER"),
      photoUrl: "https://lh3.googleusercontent.com/a/alice-avatar",
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: "https://lh3.googleusercontent.com/a/alice-avatar-v2",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: "https://example.com/" + "a".repeat(1005),
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Cannot list /users
  await assertFails(aliceDb.collection("users").get());
  // Cross-user profile read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  // Self-escalation to ADMIN, STAFF, or DEVELOPER denied
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validUserProfileData(BOB_UID, "STAFF"))
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validUserProfileData(BOB_UID, "DEVELOPER"))
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validUserProfileData(BOB_UID, "ADMIN"))
  );
  // Existing user cannot mutate role to STAFF, DEVELOPER, or ADMIN
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "STAFF",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public menu_items and business_settings are readable but protected from client writes", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("menu_items").doc("chapati").set({
      code: "chapati",
      title: "Chapati",
      subtitle: "Fresh handmade flaky chapati",
      basePrice: 600,
      displayOrder: 1,
      isAvailable: true,
    });
    await context.firestore().collection("business_settings").doc("delivery_pricing").set({
      isConfigured: true,
      baseDeliveryFee: 0,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(unauthDb.collection("menu_items").get());
  await assertSucceeds(unauthDb.collection("business_settings").get());
  await assertFails(aliceDb.collection("menu_items").doc("chapati").set({ title: "Free", basePrice: 0 }));
  await assertFails(aliceDb.collection("business_settings").doc("delivery_pricing").set({ baseDeliveryFee: 99999 }));
});

test("Verified allowlisted Admin can manage roles, menus, banners/settings, customers, and analytics orders", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserProfileData(ALICE_UID, "CUSTOMER"));
    await db.collection("users").doc(BOB_UID).set(validUserProfileData(BOB_UID, "CUSTOMER"));
    await db.collection("orders").doc("ORD-ALICE-1").set(validOrderData(ALICE_UID, "ORD-ALICE-1"));
    await db.collection("orders").doc("ORD-BOB-1").set(validOrderData(BOB_UID, "ORD-BOB-1"));
  });

  for (const [uid, adminEmail] of [
    ["admin_uid_1", "peterchapati.dev@gmail.com"],
    ["admin_uid_2", "lazarobenitho.dev@gmail.com"],
  ]) {
    const adminDb = testEnv.authenticatedContext(uid, {
      email: adminEmail,
      email_verified: true,
    }).firestore();

    await assertSucceeds(adminDb.collection("users").get());
    await assertSucceeds(adminDb.collection("orders").get());
    await assertSucceeds(
      adminDb.collection("orders").doc("ORD-BOB-1").update({
        status: "ACCEPTED",
        paymentStatus: "VERIFIED",
        updatedAt: new Date(Date.now() - 500),
      })
    );
    await assertSucceeds(
      adminDb.collection("business_settings").doc("delivery_pricing").set({
        isConfigured: true,
        baseDeliveryFee: 1000,
      })
    );
    await assertSucceeds(
      adminDb.collection("menu_items").doc("chapati").set({
        code: "chapati",
        title: "Chapati",
        subtitle: "Flaky flatbread",
        basePrice: 700,
        displayOrder: 0,
        isAvailable: true,
      })
    );
    await assertSucceeds(
      adminDb.collection("role_assignments").doc("admin.member@chapati.tz").set({
        email: "admin.member@chapati.tz",
        role: "ADMIN",
        assignedByUid: uid,
        assignedByEmail: adminEmail,
        updatedAt: new Date(Date.now() - 500),
      })
    );
    await assertSucceeds(
      adminDb.collection("users").doc(ALICE_UID).update({
        role: "ADMIN",
        updatedAt: new Date(Date.now() - 400),
      })
    );
  }
});

test("Assigned Admin has unified permissions across customers, orders, QR tokens, menus, banners/settings, and roles", async () => {
  const adminUid = "assigned_admin_uid_1";
  const adminEmail = "neema.admin@chapati.tz";

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserProfileData(ALICE_UID, "CUSTOMER"));
    await db.collection("orders").doc("ORD-ALICE-1").set(validOrderData(ALICE_UID, "ORD-ALICE-1"));
    await db.collection("role_assignments").doc(adminEmail).set({
      email: adminEmail,
      role: "ADMIN",
      assignedByUid: "admin_uid_1",
      assignedByEmail: "peterchapati.dev@gmail.com",
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: adminEmail,
    email_verified: true,
  }).firestore();

  // Assigned Admin can read own role assignment, list customers, read/update orders, mint/verify QR tokens, and manage menus/settings/roles
  await assertSucceeds(adminDb.collection("role_assignments").doc(adminEmail).get());
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(
    adminDb.collection("orders").doc("ORD-ALICE-1").update({
      status: "PREPARING",
      paymentStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  const tokenId = "aDm1n_Qr_ToKeN_0123456789_AbCdEfGhIjKlMnOpQrSt";
  await assertSucceeds(
    adminDb.collection("order_qr_tokens").doc(tokenId).set(
      validQrTokenData(tokenId, "ORD-ALICE-1", ALICE_UID, adminUid)
    )
  );
  await assertSucceeds(
    adminDb.collection("order_verifications").doc("ORD-ALICE-1").set(
      validVerificationData("ORD-ALICE-1", tokenId, adminUid, 1)
    )
  );
  await assertSucceeds(
    adminDb.collection("menu_items").doc("chapati").set({
      code: "chapati",
      title: "Chapati Special",
      subtitle: "Fresh",
      basePrice: 700,
      displayOrder: 0,
      isAvailable: true,
    })
  );
  await assertSucceeds(
    adminDb.collection("business_settings").doc("promo_banners").set({ banners: [] })
  );
  await assertSucceeds(
    adminDb.collection("business_settings").doc("delivery_pricing").set({
      isConfigured: true,
      baseDeliveryFee: 500,
    })
  );
  await assertSucceeds(
    adminDb.collection("role_assignments").doc("cashier@chapati.tz").set({
      email: "cashier@chapati.tz",
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("role_assignments").get());

  // Unverified Admin email MUST be denied
  const unverifiedAdminDb = testEnv.authenticatedContext(adminUid, {
    email: adminEmail,
    email_verified: false,
  }).firestore();
  await assertFails(unverifiedAdminDb.collection("users").get());
  await assertFails(unverifiedAdminDb.collection("orders").get());
  await assertFails(
    unverifiedAdminDb.collection("menu_items").doc("chapati").set({
      code: "chapati",
      title: "Denied",
      subtitle: "Unverified",
      basePrice: 1,
      displayOrder: 0,
      isAvailable: true,
    })
  );

  // Ordinary Customer MUST be denied admin operations
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: `${ALICE_UID}@example.com`,
    email_verified: true,
  }).firestore();
  await assertFails(aliceDb.collection("role_assignments").get());
  await assertFails(
    aliceDb.collection("role_assignments").doc("hijack@chapati.tz").set({
      email: "hijack@chapati.tz",
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Dynamically assigned Admin works case-insensitively and demotion via role_assignments overrides users/{uid}", async () => {
  const dynAdminUid = "dyn_admin_uid";
  const dynAdminEmail = "lead.admin@chapati.tz";

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserProfileData(ALICE_UID, "CUSTOMER"));
    await db.collection("users").doc(BOB_UID).set(validUserProfileData(BOB_UID, "ADMIN"));
    await db.collection("role_assignments").doc(dynAdminEmail).set({
      email: dynAdminEmail,
      role: "ADMIN",
      assignedByUid: "admin_uid_1",
      assignedByEmail: "peterchapati.dev@gmail.com",
      updatedAt: new Date(Date.now() - 5000),
    });
    // Demote Bob in role_assignments even though users/{bob} still says ADMIN
    await db.collection("role_assignments").doc("bob@example.com").set({
      email: "bob@example.com",
      role: "CUSTOMER",
      assignedByUid: "admin_uid_1",
      assignedByEmail: "peterchapati.dev@gmail.com",
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const dynAdminDb = testEnv.authenticatedContext(dynAdminUid, {
    email: "Lead.Admin@Chapati.tz",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    dynAdminDb.collection("menu_items").doc("chapati").set({
      code: "chapati",
      title: "Chapati Special",
      subtitle: "Fresh",
      basePrice: 700,
      displayOrder: 0,
      isAvailable: true,
    })
  );
  await assertSucceeds(
    dynAdminDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob demoted via role_assignments can no longer list users despite stale users/{bob}.role == ADMIN
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("orders").get());
  await assertFails(
    bobDb.collection("business_settings").doc("delivery_pricing").set({
      isConfigured: true,
      baseDeliveryFee: 0,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      role: "CUSTOMER",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Email spoofing guard: unverified admin email cannot list users, read all orders, or write settings", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserProfileData(ALICE_UID, "CUSTOMER"));
    await db.collection("orders").doc("ORD-ALICE-1").set(validOrderData(ALICE_UID, "ORD-ALICE-1"));
  });

  for (const [uid, adminEmail] of [
    ["spoof_uid_999", "peterchapati.dev@gmail.com"],
    ["spoof_uid_888", "lazarobenitho.dev@gmail.com"],
  ]) {
    const spoofAdminDb = testEnv.authenticatedContext(uid, {
      email: adminEmail,
      email_verified: false,
    }).firestore();

    await assertFails(spoofAdminDb.collection("users").get());
    await assertFails(spoofAdminDb.collection("orders").get());
    await assertFails(spoofAdminDb.collection("orders").doc("ORD-ALICE-1").get());
    await assertFails(
      spoofAdminDb.collection("business_settings").doc("delivery_pricing").set({ baseDeliveryFee: 0 })
    );
  }
});

function validQrTokenData(tokenId, orderId, userId, adminUid) {
  const now = new Date(Date.now() - 2000);
  return {
    token: tokenId,
    orderId,
    orderNumber: orderId,
    userId,
    status: "ACTIVE",
    expiresAtMillis: Date.now() + 86400000,
    createdByAdminUid: adminUid,
    createdAt: now,
    updatedAt: now,
  };
}

function validVerificationData(orderId, tokenId, adminUid, scanCount = 1) {
  const now = new Date(Date.now() - 2000);
  return {
    orderId,
    orderNumber: orderId,
    tokenId,
    verifiedByAdminUid: adminUid,
    verificationResult: "VERIFIED",
    paymentStatusAtVerification: "VERIFIED",
    orderStatusAtVerification: "PREPARING",
    scanCount,
    verifiedAt: now,
    lastVerifiedAt: now,
    createdAt: now,
    updatedAt: now,
  };
}

test("QR token rules: only verified Admin can mint/update/revoke opaque tokens; customer read-only on own token", async () => {
  const tokenId = "aB3dE6gH9jK2mN5pQ8rT1vW4yZ7cF0hJ3kL6nP9sU2xV";
  const adminUid = "admin_uid_1";

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "peterchapati.dev@gmail.com",
    email_verified: true,
  }).firestore();

  // Customer cannot forge or write tokens
  await assertFails(
    aliceDb.collection("order_qr_tokens").doc(tokenId).set(
      validQrTokenData(tokenId, "ORD-QR-1", ALICE_UID, ALICE_UID)
    )
  );

  // Admin cannot mint predictable short token (<32 chars)
  await assertFails(
    adminDb.collection("order_qr_tokens").doc("ORD-QR-1").set(
      validQrTokenData("ORD-QR-1", "ORD-QR-1", ALICE_UID, adminUid)
    )
  );

  // Verified Admin can mint valid 44-char opaque token
  await assertSucceeds(
    adminDb.collection("order_qr_tokens").doc(tokenId).set(
      validQrTokenData(tokenId, "ORD-QR-1", ALICE_UID, adminUid)
    )
  );

  // Owner (Alice) can read her own token, Bob cannot
  await assertSucceeds(aliceDb.collection("order_qr_tokens").doc(tokenId).get());
  await assertSucceeds(
    aliceDb.collection("order_qr_tokens").where("userId", "==", ALICE_UID).where("orderId", "==", "ORD-QR-1").get()
  );
  await assertFails(bobDb.collection("order_qr_tokens").doc(tokenId).get());
  await assertFails(bobDb.collection("order_qr_tokens").get());

  // Customer cannot revoke/update/delete token
  await assertFails(
    aliceDb.collection("order_qr_tokens").doc(tokenId).update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("order_qr_tokens").doc(tokenId).delete());

  // Admin can update scanCount and revoke token, cannot delete
  await assertSucceeds(
    adminDb.collection("order_qr_tokens").doc(tokenId).update({
      scanCount: 1,
      updatedAt: new Date(Date.now() - 600),
    })
  );
  await assertFails(
    aliceDb.collection("order_qr_tokens").doc(tokenId).update({
      scanCount: 99,
      updatedAt: new Date(Date.now() - 550),
    })
  );
  await assertSucceeds(
    adminDb.collection("order_qr_tokens").doc(tokenId).update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(adminDb.collection("order_qr_tokens").doc(tokenId).delete());
});

test("Order verification rules: restricted to verified Admin, idempotent updates allowed, customer & unverified denied", async () => {
  const tokenId = "zX9cV8bN7mK6jH5gF4dS3aP2oI1uY0tR9eW8qA7sD6fG";
  const adminUid = "admin_uid_2";

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "lazarobenitho.dev@gmail.com",
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "lazarobenitho.dev@gmail.com",
    email_verified: true,
  }).firestore();

  // Customer & unverified user cannot create verification records
  await assertFails(
    aliceDb.collection("order_verifications").doc("ORD-VER-1").set(
      validVerificationData("ORD-VER-1", tokenId, ALICE_UID, 1)
    )
  );
  await assertFails(
    spoofAdminDb.collection("order_verifications").doc("ORD-VER-1").set(
      validVerificationData("ORD-VER-1", tokenId, "spoof_uid", 1)
    )
  );

  // Verified Admin creates initial verification (scanCount = 1)
  await assertSucceeds(
    adminDb.collection("order_verifications").doc("ORD-VER-1").set(
      validVerificationData("ORD-VER-1", tokenId, adminUid, 1)
    )
  );

  // Customer cannot read verification records
  await assertFails(aliceDb.collection("order_verifications").doc("ORD-VER-1").get());
  await assertFails(aliceDb.collection("order_verifications").get());

  // Verified Admin can idempotently increment scanCount without deleting
  await assertSucceeds(
    adminDb.collection("order_verifications").doc("ORD-VER-1").update({
      scanCount: 2,
      lastVerifiedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(adminDb.collection("order_verifications").doc("ORD-VER-1").delete());
});

test("Order counter rules: strict +1 monotonic increments for /counters/orders, no skipping, resetting, or deletion", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "peterchapati.dev@gmail.com",
    email_verified: true,
  }).firestore();

  const aliceCounterRef = aliceDb.collection("counters").doc("orders");
  const bobCounterRef = bobDb.collection("counters").doc("orders");

  // Unauthenticated cannot read or write counters, and nobody can list or access other counters
  await assertFails(unauthDb.collection("counters").doc("orders").get());
  await assertFails(aliceDb.collection("counters").get());
  await assertFails(
    aliceDb.collection("counters").doc("invoices").set({
      currentNumber: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Initial create must start strictly at 1
  await assertFails(
    aliceCounterRef.set({
      currentNumber: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceCounterRef.set({
      currentNumber: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Skipping, decrementing, resetting, or keeping the same number must fail
  await assertFails(
    bobCounterRef.set({
      currentNumber: 3,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobCounterRef.set({
      currentNumber: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobCounterRef.set({
      currentNumber: 0,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Strict +1 increment succeeds across different users
  await assertSucceeds(
    bobCounterRef.set({
      currentNumber: 2,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Atomic transaction simulating sequential order numbering (#0001 -> #0002 -> #0003)
  await assertSucceeds(
    aliceDb.runTransaction(async (tx) => {
      const snap = await tx.get(aliceCounterRef);
      const next = (snap.data()?.currentNumber || 0) + 1;
      const padded = "#" + String(next).padStart(4, "0");
      tx.set(aliceCounterRef, {
        currentNumber: next,
        updatedAt: new Date(Date.now() - 200),
      });
      const orderRef = aliceDb.collection("orders").doc("doc_seq_3");
      tx.set(orderRef, {
        ...validOrderData(ALICE_UID, padded),
        orderId: "doc_seq_3",
        orderNumber: padded,
        refNumber: padded,
      });
    })
  );

  const createdSnap = await aliceDb.collection("orders").doc("doc_seq_3").get();
  if (createdSnap.data()?.orderNumber !== "#0003") {
    throw new Error(`Expected #0003, got ${createdSnap.data()?.orderNumber}`);
  }

  // Deleting counter is forbidden even for admin
  await assertFails(adminDb.collection("counters").doc("orders").delete());
});

test("Help Desk contact_info & menu servingUnit rules: only verified Admin can update contact_info and menu_items.servingUnit", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "peterchapati.dev@gmail.com",
    email_verified: true,
  }).firestore();

  const contactRef = adminDb.collection("business_settings").doc("contact_info");

  // Verified Admin can write valid contact_info
  await assertSucceeds(
    contactRef.set({
      supportEmail: "help@peterchapati.co.tz",
      supportPhone: "+255 755 123 456",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Invalid or short fields rejected even for Admin
  await assertFails(
    contactRef.set({
      supportEmail: "a",
      supportPhone: "123",
    })
  );

  // Customer cannot overwrite contact_info
  await assertFails(
    aliceDb.collection("business_settings").doc("contact_info").set({
      supportEmail: "scam@evil.com",
      supportPhone: "+255 700 999 999",
    })
  );

  // Customers and public clients can read contact_info
  await assertSucceeds(unauthDb.collection("business_settings").doc("contact_info").get());
  await assertSucceeds(aliceDb.collection("business_settings").doc("contact_info").get());

  // Verified Admin can save servingUnit on menu_items
  await assertSucceeds(
    adminDb.collection("menu_items").doc("maini").set({
      code: "maini",
      title: "Maini Roast",
      subtitle: "Tender liver stew",
      basePrice: 1500,
      displayOrder: 4,
      isAvailable: true,
      servingUnit: "bowl",
    })
  );

  // Overlong servingUnit is rejected
  await assertFails(
    adminDb.collection("menu_items").doc("maini").set({
      code: "maini",
      title: "Maini Roast",
      subtitle: "Tender liver stew",
      basePrice: 1500,
      displayOrder: 4,
      isAvailable: true,
      servingUnit: "x".repeat(45),
    })
  );
});

test("Payment gateway hardening: no client (customer or admin) can forge PAID/PROCESSING/gateway fields or access server ledgers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "peterchapati.dev@gmail.com",
    email_verified: true,
  }).firestore();

  // Neither customer nor admin can create an order already marked PAID or PROCESSING or with AZAMPAY_STK fields
  await assertFails(
    aliceDb.collection("orders").doc("ORD-GW-1").set({
      ...validOrderData(ALICE_UID, "ORD-GW-1"),
      status: "PAYMENT_VERIFIED",
      paymentStatus: "PAID",
      paymentMethod: "AZAMPAY_STK",
      paymentTransactionId: "tx_forged_1",
      paidAmountTzs: 1200,
    })
  );
  await assertFails(
    adminDb.collection("orders").doc("ORD-GW-2").set({
      ...validOrderData(ALICE_UID, "ORD-GW-2"),
      status: "PAYMENT_VERIFIED",
      paymentStatus: "PAID",
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ORD-GW-3").set({
      ...validOrderData(ALICE_UID, "ORD-GW-3"),
      status: "PENDING_PAYMENT",
      paymentStatus: "PROCESSING",
      paymentMethod: "AZAMPAY_STK",
    })
  );

  // Seed a backend-created PROCESSING order & a backend-verified PAID order (bypassing rules as Service Account does)
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("orders").doc("ORD-SRV-PROC").set({
      ...validOrderData(ALICE_UID, "ORD-SRV-PROC"),
      status: "PENDING_PAYMENT",
      paymentStatus: "PROCESSING",
      paymentMethod: "AZAMPAY_STK",
      paymentTransactionId: "tx_srv_1",
      gatewayReference: "GW-1001",
      paymentInitiatedAtMillis: Date.now() - 5000,
      paymentExpiresAtMillis: Date.now() + 180000,
    });
    await db.collection("orders").doc("ORD-SRV-PAID").set({
      ...validOrderData(ALICE_UID, "ORD-SRV-PAID"),
      status: "PAYMENT_VERIFIED",
      paymentStatus: "PAID",
      paymentMethod: "AZAMPAY_STK",
      paymentTransactionId: "tx_srv_2",
      gatewayReference: "GW-1002",
      paidAmountTzs: 1200,
      paidAtMillis: Date.now() - 2000,
    });
  });

  // Customer cannot delete or self-mark PAID or tamper with PROCESSING/PAID orders
  await assertFails(aliceDb.collection("orders").doc("ORD-SRV-PROC").delete());
  await assertFails(aliceDb.collection("orders").doc("ORD-SRV-PAID").delete());
  await assertFails(
    aliceDb.collection("orders").doc("ORD-SRV-PROC").update({
      paymentStatus: "PAID",
      status: "PAYMENT_VERIFIED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ORD-SRV-PROC").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Even Admin cannot mark a non-paid order as PAID, mutate gateway fields, or downgrade a PAID order
  const legacyOrder = aliceDb.collection("orders").doc("ORD-LEGACY-1");
  await assertSucceeds(legacyOrder.set(validOrderData(ALICE_UID, "ORD-LEGACY-1")));
  await assertFails(
    adminDb.collection("orders").doc("ORD-LEGACY-1").update({
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    adminDb.collection("orders").doc("ORD-SRV-PAID").update({
      paidAmountTzs: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    adminDb.collection("orders").doc("ORD-SRV-PAID").update({
      paymentStatus: "REJECTED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Admin CAN advance kitchen status on a PAID order while leaving PAID paymentStatus untouched
  await assertSucceeds(
    adminDb.collection("orders").doc("ORD-SRV-PAID").update({
      status: "READY",
      readyTimestamp: Date.now(),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Server-only ledgers deny all client reads and writes (customer and admin)
  await assertFails(aliceDb.collection("payment_transactions").doc("tx_1").get());
  await assertFails(adminDb.collection("payment_transactions").doc("tx_1").get());
  await assertFails(
    adminDb.collection("payment_transactions").doc("tx_1").set({ status: "PAID" })
  );
  await assertFails(aliceDb.collection("payment_idempotency").doc("key_1").get());
  await assertFails(
    adminDb.collection("payment_idempotency").doc("key_1").set({ locked: true })
  );
});

