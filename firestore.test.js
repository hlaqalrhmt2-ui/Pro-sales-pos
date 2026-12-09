const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_merchant_123";
const BOB_UID = "bob_merchant_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user: cannot read or write categories, products, or sales", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/categories`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/sales`).get());

  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/products/prod_1`).set({
      userId: ALICE_UID,
      name: "قهوة مختصة",
      categoryId: "cat_1",
      categoryName: "مشروبات",
      unit: "عبوة",
      price: 45.0,
      quantity: 20,
      minStockThreshold: 5,
      totalSold: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated owner: valid category, product create, edit, and atomic sale deduction succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create category
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/categories/cat_1`).set({
      userId: ALICE_UID,
      name: "مشروبات",
      colorHex: "#09503E",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create product (with optional sku, NO @DocumentId 'id')
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_1`).set({
      userId: ALICE_UID,
      name: "قهوة عربية مختصة",
      sku: "COF-101",
      categoryId: "cat_1",
      categoryName: "مشروبات",
      unit: "عبوة",
      price: 55.5,
      quantity: 12,
      minStockThreshold: 4,
      totalSold: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action 1: Update product details/restock (preserving createdAt and userId)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_1`).update({
      price: 60.0,
      quantity: 15,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Action 2: Atomic checkout batch (deduct stock + create sale + create sale item)
  const batch = aliceDb.batch();
  const saleTime = new Date(Date.now() - 1000);

  batch.update(aliceDb.doc(`users/${ALICE_UID}/products/prod_1`), {
    quantity: 13,
    totalSold: 2,
    updatedAt: saleTime,
  });

  batch.set(aliceDb.doc(`users/${ALICE_UID}/sales/sale_1`), {
    userId: ALICE_UID,
    invoiceNumber: "INV-1001",
    totalAmount: 120.0,
    itemCount: 1,
    totalUnits: 2,
    paymentMethod: "CASH",
    createdAt: saleTime,
    updatedAt: saleTime,
  });

  batch.set(aliceDb.doc(`users/${ALICE_UID}/sales/sale_1/items/item_1`), {
    userId: ALICE_UID,
    saleId: "sale_1",
    productId: "prod_1",
    productName: "قهوة عربية مختصة",
    unitPrice: 60.0,
    quantity: 2,
    lineTotal: 120.0,
    createdAt: saleTime,
  });

  await assertSucceeds(batch.commit());

  // Verify owner queries (list)
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/products`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/categories`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/sales`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/sales/sale_1/items`).get());
});

test("Security & validation bounds: reject ghost fields, @DocumentId id key, negative qty, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject ghost field on create
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/categories/cat_ghost`).set({
      userId: ALICE_UID,
      name: "مخبوزات",
      colorHex: "#D9822B",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId 'id' field in payload
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_id`).set({
      id: "prod_id",
      userId: ALICE_UID,
      name: "شاي أخضر",
      categoryId: "",
      categoryName: "عام",
      unit: "قطعة",
      price: 20.0,
      quantity: 5,
      minStockThreshold: 2,
      totalSold: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative quantity
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_neg`).set({
      userId: ALICE_UID,
      name: "منتج غير صالح",
      categoryId: "",
      categoryName: "عام",
      unit: "قطعة",
      price: 10.0,
      quantity: -1,
      minStockThreshold: 2,
      totalSold: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/categories/cat_future`).set({
      userId: ALICE_UID,
      name: "مستقبلي",
      colorHex: "#09503E",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Setup valid product & sale, then test update immutability
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_valid`).set({
      userId: ALICE_UID,
      name: "عسل سدر",
      categoryId: "",
      categoryName: "عام",
      unit: "عبوة",
      price: 150.0,
      quantity: 10,
      minStockThreshold: 3,
      totalSold: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject mutating createdAt
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_valid`).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject orphaned sale item without parent sale
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/sales/nonexistent_sale/items/item_orphan`).set({
      userId: ALICE_UID,
      saleId: "nonexistent_sale",
      productId: "prod_valid",
      productName: "عسل سدر",
      unitPrice: 150.0,
      quantity: 1,
      lineTotal: 150.0,
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's inventory or sales", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const now = new Date(Date.now() - 10000);
    await context.firestore().doc(`users/${ALICE_UID}/products/alice_prod`).set({
      userId: ALICE_UID,
      name: "منتج سري",
      categoryId: "",
      categoryName: "عام",
      unit: "قطعة",
      price: 99.0,
      quantity: 8,
      minStockThreshold: 2,
      totalSold: 1,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/products/alice_prod`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/products/alice_prod`).update({
      quantity: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/products/alice_prod`).delete());
});
