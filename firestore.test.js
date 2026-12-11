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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write identities, memories, or skills", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").set({
      userId: ALICE_UID,
      title: "Coach",
      instruction: "Help me focus",
      category: "PRODUCTIVITY",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated owner can create, update, list, and delete identity, memories, and skills", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("identities").doc("active").set({
      userId: ALICE_UID,
      companionMode: "DIGITAL_TWIN",
      avatarName: "Aura",
      identityBio: "My adaptive digital twin",
      communicationStyle: "Warm & Direct",
      warmthLevel: 72,
      curiosityLevel: 68,
      directnessLevel: 65,
      humorLevel: 45,
      autoEvolveMemory: true,
      evolutionCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("identities").doc("active").update({
      warmthLevel: 80,
      evolutionCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      fact: "Prefers concise morning briefings.",
      category: "PREFERENCE",
      source: "TRAINED",
      confidence: 95,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").set({
      userId: ALICE_UID,
      title: "Architecture Reviewer",
      instruction: "Challenge assumptions and suggest clean modular boundaries.",
      category: "TECHNICAL",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("skills").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete());
});

test("Cross-user access, extra id field, and immutable createdAt mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").set({
      userId: ALICE_UID,
      title: "Coach",
      instruction: "Keep turns crisp",
      category: "PRODUCTIVITY",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("skills").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost id field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_bad").set({
      id: "mem_bad",
      userId: ALICE_UID,
      fact: "Invalid payload",
      category: "PREFERENCE",
      source: "TRAINED",
      confidence: 80,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("EvolutionCheckpoint: owner create/list/delete succeed, update & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("checkpoints").doc("cp_1").set({
      userId: ALICE_UID,
      label: "Milestone #3",
      stageTitle: "Stage II · Emerging Twin",
      evolutionCount: 3,
      memoryCount: 4,
      activeSkillCount: 2,
      companionMode: "DIGITAL_TWIN",
      avatarName: "Aura",
      communicationStyle: "Reflective Self-Mirror",
      warmthLevel: 74,
      curiosityLevel: 70,
      directnessLevel: 66,
      humorLevel: 48,
      summary: "Steady progression checkpoint",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("checkpoints").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("checkpoints").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("checkpoints").doc("cp_1").update({
      evolutionCount: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("checkpoints").doc("cp_1").delete());
});
