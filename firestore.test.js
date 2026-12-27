const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_bullion_1";
const BOB_UID = "bob_bullion_2";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function sampleSettings(ts) {
  return {
    goldLiveRatePer10g: 76500,
    silverLiveRatePer1kg: 92400,
    goldOpeningGrams: 120,
    goldOpeningAvgPer10g: 73000,
    silverOpeningGrams: 5000,
    silverOpeningAvgPer1kg: 88000,
    goldLowStockGrams: 50,
    silverLowStockGrams: 2000,
    goldUnit: "GRAMS",
    silverUnit: "KG",
    languageMode: "BILINGUAL",
    moneycontrolGoldUrl: "https://www.moneycontrol.com/commodity/gold-price.html",
    moneycontrolSilverUrl: "https://www.moneycontrol.com/commodity/silver-price.html",
    rateUpdatedAt: ts,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any BullionKhata collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/profile/settings`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/profile/settings`).set(sampleSettings(past)));
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/trades`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/adjustments`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/obligations`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/rate_history`).get());
});

test("Cross-user access is strictly denied across all subcollections", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/profile/settings`).set(sampleSettings(past));
    await db.doc(`users/${BOB_UID}/trades/t1`).set({
      metal: "GOLD",
      side: "BUY",
      quantityGrams: 50,
      ratePerUnit: 75000,
      totalAmountInr: 375000,
      partyName: "Shree Bullion",
      settlementStatus: "SETTLED",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/profile/settings`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/trades`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/trades/t1`).delete());
});

test("Owner can create and partially update VaultSettings; invalid/ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 500);
  const settingsRef = aliceDb.doc(`users/${ALICE_UID}/profile/settings`);

  await assertSucceeds(settingsRef.set(sampleSettings(past)));

  // Partial live rate update
  await assertSucceeds(
    settingsRef.update({
      goldLiveRatePer10g: 77100,
      silverLiveRatePer1kg: 93200,
      rateUpdatedAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    settingsRef.update({
      goldLiveRatePer10g: 77200,
      silverLiveRatePer1kg: 93300,
      rateUpdatedAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    settingsRef.update({
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field on update
  await assertFails(
    settingsRef.update({
      isAdmin: true,
      updatedAt: now,
    })
  );
});

test("Owner can create, list, update, and delete trades; rejects id field & bad values", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 500);

  // Empty list must succeed
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/trades`).get());

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/trades/trade_1`).set({
      metal: "SILVER",
      side: "BUY",
      quantityGrams: 30000,
      ratePerUnit: 91500,
      totalAmountInr: 2745000,
      partyName: "Mahavir Metals",
      settlementStatus: "PENDING",
      note: "1 MCX lot booking",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial settlement update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/trades/trade_1`).update({
      settlementStatus: "SETTLED",
      updatedAt: now,
    })
  );

  // Reject `@DocumentId` id field injection
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/trades/trade_2`).set({
      id: "trade_2",
      metal: "GOLD",
      side: "BUY",
      quantityGrams: 10,
      ratePerUnit: 76000,
      totalAmountInr: 76000,
      partyName: "Test Party",
      settlementStatus: "SETTLED",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject zero quantity
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/trades/trade_3`).set({
      metal: "GOLD",
      side: "BUY",
      quantityGrams: 0,
      ratePerUnit: 76000,
      totalAmountInr: 0,
      partyName: "Test Party",
      settlementStatus: "SETTLED",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/trades/trade_1`).delete());
});

test("Stock adjustments and rate history are append-only; obligations enforce OPEN->SETTLED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 500);

  // Adjustment create succeeds; update rejected
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/adjustments/adj_1`).set({
      metal: "GOLD",
      adjustmentType: "WASTAGE",
      deltaGrams: -1.5,
      reason: "Melting loss during hallmark check",
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/adjustments/adj_1`).update({ reason: "Tampered" })
  );

  // Rate history create succeeds; update rejected
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/rate_history/rh_1`).set({
      goldRatePer10g: 76500,
      silverRatePer1kg: 92400,
      note: "Opening session rate",
      createdAt: past,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rate_history/rh_1`).update({ goldRatePer10g: 77000 })
  );

  // Obligation lifecycle OPEN -> SETTLED -> locked
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/obligations/ob_1`).set({
      partyName: "Kalyan Sarafa",
      metal: "SILVER",
      direction: "RECEIVABLE",
      quantityGrams: 5000,
      ratePerUnit: 92000,
      status: "OPEN",
      note: "Delivery due Friday",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/obligations/ob_1`).update({
      status: "SETTLED",
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/obligations/ob_1`).update({
      status: "OPEN",
      updatedAt: now,
    })
  );
});
