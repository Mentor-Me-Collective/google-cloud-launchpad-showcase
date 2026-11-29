const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = "demo-no-project";
let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085
    }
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

test("unauthenticated users cannot read symptoms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users/user_123/symptoms").get());
});

test("authenticated owner can write and read their symptoms", async () => {
  const authDb = testEnv.authenticatedContext("user_123").firestore();
  const docRef = authDb.doc("users/user_123/symptoms/LOG_001");
  await assertSucceeds(docRef.set({
    userId: "user_123",
    timestamp: Date.now(),
    formattedDate: "Nov 6, 2026 • 3:00 PM",
    category: "Pain",
    tags: ["Joint Stiffness"],
    severity: 5,
    transcript: "Test symptom note",
    clinicalSummary: "Test clinical summary",
    medicationTaken: "Ibuprofen"
  }));
  await assertSucceeds(docRef.get());
});

test("authenticated user cannot read another user's symptoms", async () => {
  const user1Db = testEnv.authenticatedContext("user_123").firestore();
  await user1Db.doc("users/user_123/symptoms/LOG_001").set({
    userId: "user_123",
    timestamp: Date.now(),
    formattedDate: "Nov 6, 2026 • 3:00 PM",
    category: "Pain",
    tags: ["Joint Stiffness"],
    severity: 5,
    transcript: "Test symptom note",
    clinicalSummary: "Test clinical summary"
  });

  const attackerDb = testEnv.authenticatedContext("attacker_456").firestore();
  await assertFails(attackerDb.doc("users/user_123/symptoms/LOG_001").get());
});
