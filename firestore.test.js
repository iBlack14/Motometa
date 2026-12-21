const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("motorcycles").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("deposits").get()
  );
});

test("Owner can create and update UserProfile; rejects invalid currency, ghost fields, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 10000);
  const now = new Date(Date.now() - 1000);
  const future = new Date(Date.now() + 60000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      monthlyTarget: 500,
      currencyCode: "USD",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      monthlyTarget: 750.5,
      currencyCode: "MXN",
      updatedAt: now,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      monthlyTarget: 800,
      isAdmin: true,
      updatedAt: now,
    })
  );

  // Reject invalid currency
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencyCode: "XYZ",
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      monthlyTarget: 600,
      updatedAt: future,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, update, and list Motorcycle; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("motorcycles")
      .doc("primary")
      .set({
        userId: ALICE_UID,
        name: "Yamaha MT-07",
        brand: "Yamaha",
        model: "MT-07",
        year: 2025,
        engineCc: 689,
        targetPrice: 8200,
        color: "Negro Mate",
        notes: "Mi próxima moto",
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("motorcycles")
      .get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("motorcycles")
      .doc("primary")
      .update({
        targetPrice: 8500,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject redundant id key (@DocumentId guard)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("motorcycles")
      .doc("second")
      .set({
        id: "second",
        userId: ALICE_UID,
        name: "Test",
        brand: "Honda",
        model: "CB500F",
        year: 2024,
        engineCc: 471,
        targetPrice: 6500,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Cross-user read/write denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("motorcycles")
      .doc("primary")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("motorcycles")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("motorcycles")
      .doc("primary")
      .update({ name: "Robada", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("SavingsGoal and SavingsDeposit enforce action branches and parent existence", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 8000);
  const now = new Date(Date.now() - 1000);

  // Create orphaned deposit fails (goal does not exist)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("deposits")
      .doc("dep_orphan")
      .set({
        userId: ALICE_UID,
        goalId: "missing_goal",
        goalTitle: "Fantasma",
        category: "MOTO",
        amount: 200,
        year: 2026,
        month: 12,
        day: 19,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Create valid goal
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_moto")
      .set({
        userId: ALICE_UID,
        title: "Moto Principal",
        category: "MOTO",
        targetAmount: 8200,
        savedAmount: 0,
        targetDate: "2027-06-30",
        notes: "Ahorro inicial",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Update metadata branch
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_moto")
      .update({
        title: "Yamaha MT-07",
        targetAmount: 8400,
        updatedAt: now,
      })
  );

  // Update savedAmount branch
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_moto")
      .update({
        savedAmount: 500,
        updatedAt: now,
      })
  );

  // Reject mixed metadata + savedAmount update (not in single action branch)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_moto")
      .update({
        title: "Hack",
        savedAmount: 9999,
        updatedAt: now,
      })
  );

  // Create valid deposit referencing existing goal
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("deposits")
      .doc("dep_1")
      .set({
        userId: ALICE_UID,
        goalId: "goal_moto",
        goalTitle: "Yamaha MT-07",
        category: "MOTO",
        amount: 500,
        year: 2026,
        month: 12,
        day: 19,
        note: "Aporte diciembre",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Reject deposit with zero/negative amount or invalid month
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("deposits")
      .doc("dep_bad")
      .set({
        userId: ALICE_UID,
        goalId: "goal_moto",
        goalTitle: "Yamaha MT-07",
        category: "MOTO",
        amount: 0,
        year: 2026,
        month: 13,
        day: 19,
        createdAt: past,
        updatedAt: past,
      })
  );

  // List queries match Kotlin repository queries
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deposits").get()
  );
});
