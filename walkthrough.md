# Security Summary

This audit and refactoring improved internal architecture, tenant data isolation, Firebase access controls, and lifecycle safety across the **Peter Chapati** Android application without altering any customer-facing UI, colors, layouts, animations, navigation flows, or features.

## 1. Customer Data & Tenant Isolation
- **UID-Bound Encrypted Payment Preferences (`UserSessionManager`, `SecurePrefsHelper`)**: Saved mobile payment phone numbers, account names, and providers are encrypted at rest with AndroidKeyStore AES-256-GCM (with an automated JVM fallback for headless tests) and bound to `payment_owner_uid`.
- **Automatic Account-Switch & Mismatch Purge**: Switching accounts or detecting a mismatched owner UID immediately purges cached payment methods, customer profile fields, dismissed announcement IDs, and view-mode overrides.
- **Backup & Transfer Exclusion (`backup_rules.xml`, `data_extraction_rules.xml`)**: `peter_chapati_session_prefs.xml` is explicitly excluded from Android Auto Backup and cloud device transfers so credentials and payment preferences never migrate across devices/backups.
- **Scoped Firestore Queries & In-Memory Isolation (`FirestoreOrderRepository`, `FirestoreUserRepository`, `AuthRepository`, `OrderRepository`)**:
  - Replaced full `/users` collection scanning during customer sign-in/lookup with scoped `emailLower` queries (`limit(1)`).
  - Enforced strict `.whereEqualTo("userId", uid)` scoping on customer order listeners and detached realtime listeners on `signOut`.
  - Fixed `OrderRepository.resolveCompletedOrderCustomerName` so completing another customer's order in cached admin mode (or when Auth state is unavailable in offline/test contexts) never leaks the signed-in admin/customer name onto that order record.

## 2. Firebase Firestore & Storage Security Rules
- **Firestore Security Rules (`/firestore.rules`, deployed)**:
  - **Order Creation**: Customers may only create orders for their own `uid`, with positive item lists (`items.size() > 0`), arithmetic total integrity (`totalSpent == itemsSubtotal + deliveryFee + serviceFee`), restricted initial statuses (`PENDING_PAYMENT` or `PAYMENT_SUBMITTED` with `paymentStatus` in `PENDING`/`PENDING_VERIFICATION`), and no privileged fields (`rejectionReason`, `readyTimestamp`, `dateCompletedMillis`) set by the customer.
  - **Order Updates**: Customer updates are locked down to three narrow transitions—submitting payment proof while keeping totals/items/ownership immutable, cancelling before kitchen acceptance, or marking a `READY`/`OUT_FOR_DELIVERY` order `COMPLETED` (while preserving `paymentStatus == "VERIFIED"`). Verified Admins retain full fulfillment and payment verification transitions.
  - **Order Deletions**: Customers can delete their own order only when `status` is `PENDING_PAYMENT`, `PAYMENT_SUBMITTED`, or `CANCELLED`; once an order reaches `ACCEPTED`, `PREPARING`, `READY`, or `COMPLETED`, deletion by the customer is rejected by Firestore Rules. Verified Admins can delete any order.
  - **Profiles, Roles, Catalog, Counters & QR Verification**: `/users/{userId}` enforces ownership and verified-email alignment while blocking client role escalation; `/role_assignments` is restricted to verified Admins; `/menu_items` and `/business_settings` validate fields on Admin writes; `/counters/orders` allows only strict `+1` monotonic increments; `/order_qr_tokens` and `/order_verifications` restrict minting/scanning/revocation to verified Admins with customer read-only access to their own QR token and `delete: false`.
- **Cloud Storage Rules (`/storage.rules`, registered in `firebase.json`)**:
  - Enforces default deny, public read with Admin-only `<= 5 MB` image uploads under `/menu-assets/{itemCode}/{fileName}`, and owner/Admin read with owner-only `<= 5 MB` image uploads under `/user-avatars/{userId}/{fileName}`.

## 3. Architecture, Performance & Lifecycle Cleanup
- **Domain & Validation Layer (`domain/`)**: Extracted pure validation (`InputValidator`), order cutoff/state rules (`OrderPolicy`), and order pricing math (`PricingCalculator`) out of UI composables and repositories.
- **ViewModel Extraction (`ui/viewmodel/`)**: Added `CartViewModel`, `OrdersViewModel`, `AccountViewModel`, `AdminDashboardViewModel`, and `AdminCustomersViewModel` so Compose screens observe state and delegate business/Firebase actions cleanly.
- **Shared Utilities (`util/`, `data/firebase/`)**: Centralized Firestore initialization (`FirebaseClient`), clipboard helpers (`ClipboardUtils`), `ThreadLocal` date/currency formatters (`FormatUtils`), and bounded single-thread audio feedback (`SoundFeedbackHelper`). Removed unused Compose runtime/view allocations and repeated formatting logic across UI components.

## 4. Infrastructure Requiring Server-Side Backend (Beyond Android / Security Rules)
Security Rules and client validation enforce structural integrity, role checks, and customer isolation, **but the following controls require trusted server-side Cloud Functions or payment provider (PSP) webhooks** before production launch at scale:
1. **Live Mobile Money Payment Verification**: M-Pesa, Mixx by Yas, Airtel Money, and Halopesa transactions cannot be cryptographically verified from an Android client. Today, customers submit payment proof (`senderName`, `senderPhone`) and a verified Admin confirms payment before kitchen preparation. Real automated confirmation requires a PSP webhook / Cloud Function verifying settled mobile money receipts and updating `paymentStatus = "VERIFIED"`.
2. **Authoritative Server-Side Catalog Pricing Lookup**: Firestore Rules enforce `totalSpent == itemsSubtotal + deliveryFee + serviceFee` and positive amounts, but Rules cannot dynamically loop through variable-length `items` arrays to cross-check every `unitPrice` against `/menu_items`. Full price tamper-proofing requires creating/validating orders via a Cloud Function that looks up authoritative menu prices and delivery fees server-side.
3. **Server-Enforced Time Windows & Scheduled Transitions**: Both the 5:00 PM EAT (1 hour prior to 6:00 PM cooking) deletion cutoff and the 5-minute `READY -> COMPLETED` auto-completion rely on device clock comparisons in client/domain logic because Firestore Rules evaluate `request.time` in UTC without local store schedule/holiday logic. Enforcing time cutoffs regardless of device clock manipulation requires a Cloud Function using server UTC+3 (`Africa/Dar_es_Salaam`) timestamps.

---

## PoC Verification

All compilation, Android unit/Robolectric UI suites, Android Firebase Emulator rule suites, and Firestore JS rule tests ran and passed after the final code and rule changes:

- **Android Build (`compile_applet`)**: Passed (`Build succeeded - the applet is compiled`).
- **Firestore Security Rules Deployment (`fax.DeployRules`)**: Succeeded (`{}`).
- **Firestore Security Rules JS Suite (`NODE_PATH=/usr/local/lib/node_modules firebase emulators:exec --only firestore "node --test firestore.test.js"`)**: **15/15 tests passed** (unauthenticated access denial, cross-customer profile/order isolation, customer privilege-escalation and total/payment/deletion tamper blocking, verified admin permissions, case-insensitive role & demotion checks, email spoofing guard, QR token & verification immutability, monotonic `/counters/orders`).
- **Android Emulator Security Rule Suites (`firebase emulators:exec --only auth,firestore`)**: **28/28 tests passed**:
  - `AuthFlowRuleTest`: 12/12 passed
  - `OrderRepositoryRuleTest`: 11/11 passed (cross-user read/update/delete denial, payment proof + admin verification flow, customer self-verification/delete-when-ready denial)
  - `QrVerificationRuleTest`: 5/5 passed (opaque token minting, customer write denial, idempotent verification)
- **Android Unit & Robolectric Regression Suites**: **120/120 tests passed**:
  - `SecurityIsolationAndAuditTest`: 7/7 passed (session switch purge, mismatched UID auto-purge, AES-GCM/fallback prefs encryption, cross-user order completion name isolation, pricing totals, 5 PM delete cutoff, input sanitization)
  - `ExampleUnitTest`: 1/1 passed
  - `ExampleRobolectricTest`: 15/15 passed
  - `AdminHomeRobolectricTest`: 16/16 passed
  - `AuthUiRobolectricTest`: 31/31 passed
  - `QrAndErrorUiRobolectricTest`: 33/33 passed
  - `CustomerFixesRobolectricTest`: 17/17 passed (verified under Auth + Firestore emulator so live listeners remain deterministic)
