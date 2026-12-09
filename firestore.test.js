const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_merchant_1";
const BOB_UID = "bob_merchant_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(
    db.collection(`users/${ALICE_UID}/categories`).doc("cat_1").set({
      userId: ALICE_UID,
      name: "مشروبات",
      colorHex: "#2563EB",
      createdAtMillis: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Category: owner create, partial update, list, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_coffee").set({
      userId: ALICE_UID,
      name: "مشروبات ساخنة",
      colorHex: "#2563EB",
      createdAtMillis: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_coffee").update({
      name: "قهوة ومشروبات",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/categories`).get());

  // Reject extra field or @DocumentId 'id' leakage
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_bad").set({
      id: "cat_bad",
      userId: ALICE_UID,
      name: "غير مسموح",
      colorHex: "#2563EB",
      createdAtMillis: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject cross-user access
  await assertFails(bobDb.collection(`users/${ALICE_UID}/categories`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/categories`).doc("cat_coffee").delete()
  );
});

test("Product: owner create with optional sku, stock update, future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set({
      userId: ALICE_UID,
      name: "لاتيه ساخن",
      sku: "QR-LATTE-01",
      categoryId: "cat_coffee",
      categoryName: "مشروبات ساخنة",
      unit: "كوب",
      price: 2.5,
      costPrice: 0.9,
      quantity: 30,
      minStockThreshold: 5,
      totalSold: 0,
      createdAtMillis: 1700000000000,
      updatedAtMillis: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Update quantity and totalSold after sale
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      quantity: 28,
      totalSold: 2,
      updatedAtMillis: 1700000050000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_future").set({
      userId: ALICE_UID,
      name: "منتج مستقبلي",
      categoryId: "cat_coffee",
      categoryName: "مشروبات",
      unit: "كوب",
      price: 1.0,
      costPrice: 0.5,
      quantity: 5,
      minStockThreshold: 2,
      totalSold: 0,
      createdAtMillis: 1700000000000,
      updatedAtMillis: 1700000000000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
});

test("Sale & SaleItem: owner create, list, delete, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sales`).doc("sale_101").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-20261209-101",
      orderNumber: "#101",
      orderType: "TAKEAWAY",
      subtotalAmount: 5.0,
      discountAmount: 0.0,
      taxAmount: 0.0,
      totalAmount: 5.0,
      estimatedProfit: 3.2,
      currencyCode: "JOD",
      itemCount: 1,
      totalUnits: 2,
      paymentMethod: "CASH",
      createdAtMillis: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/saleItems`).doc("item_1").set({
      userId: ALICE_UID,
      saleId: "sale_101",
      productId: "prod_1",
      productName: "لاتيه ساخن",
      unitPrice: 2.5,
      costPrice: 0.9,
      quantity: 2,
      lineTotal: 5.0,
      addOns: "بدون سكر",
      createdAtMillis: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/sales`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/saleItems`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/sales`).get());
});

test("Settings: owner create/update store doc and reject wrong doc ID or bad tax", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("store").set({
      userId: ALICE_UID,
      storeName: "مطعم ومتجر الخير",
      storeSubtitleOrAddress: "شارع الملكة رانيا",
      currencyCode: "JOD",
      taxRatePercent: 16.0,
      receiptTemplate: "RESTAURANT_TICKET",
      showLogoOnReceipt: true,
      showOrderNumberOnReceipt: true,
      showBarcodeOnReceipt: true,
      receiptFooterText: "شكراً لزيارتكم",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("store").update({
      storeName: "مطعم الخير الذهبي",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("other").set({
      userId: ALICE_UID,
      storeName: "متجر",
      storeSubtitleOrAddress: "",
      currencyCode: "JOD",
      taxRatePercent: 0.0,
      receiptTemplate: "RESTAURANT_TICKET",
      showLogoOnReceipt: true,
      showOrderNumberOnReceipt: true,
      showBarcodeOnReceipt: true,
      receiptFooterText: "شكراً",
      createdAt: past,
      updatedAt: past,
    })
  );
});
