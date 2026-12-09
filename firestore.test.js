const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_director_1";
const BOB_UID = "bob_editor_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validBlanks() {
  return {
    catalyst: "a rogue ultrasonic ping-pong ricochet",
    camera: "whip-pan 2.5D isometric zoom",
    prop: "heated acorn catapults",
    twist: "gravity inverts across the tether",
  };
}

function validStoryboard(uid, ts) {
  return {
    userId: uid,
    title: "Testudo Ascent Cut",
    logline: "Hedgehog phalanx rides the Aeronautuck elevator into the Ragnarok clash.",
    q1ShotId: "s1",
    q2ShotId: "s6",
    q3ShotId: "s20",
    q4ShotId: "s7",
    q1Take: 1,
    q2Take: 2,
    q3Take: 1,
    q4Take: 1,
    q1Pinned: true,
    q2Pinned: false,
    q3Pinned: false,
    q4Pinned: true,
    b1Branch: "A",
    b2Branch: "B",
    b3Branch: "C",
    b1StageTitle: "Tether Breach",
    b2StageTitle: "Popcorn Turbulence",
    b3StageTitle: "Star-Road Dissolve",
    b1Script: "COMMANDER: Hold formation!",
    b2Script: "SCOUT: Brace for ricochet!",
    b3Script: "NARRATOR: The horizon splits open.",
    b1FlowPrompt: "Wide tracking shot connecting Testudo to Aeronautuck Elevator.",
    b2FlowPrompt: "Dutch tilt linking Elevator to Whisk Nimbus Oasis.",
    b3FlowPrompt: "Orbital crane shot into Ragnarok platform.",
    b1Blanks: validBlanks(),
    b2Blanks: validBlanks(),
    b3Blanks: validBlanks(),
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCustomShot(uid, ts) {
  return {
    userId: uid,
    stem: "Ticonderoga Phalanx Charge",
    category: "Tactical Militia",
    origin: "FLOW_IMAGE",
    role: "PRIMARY_KEYFRAME_ANCHOR",
    visual: "Interlocking #2 pencil spears advancing across neon frost.",
    driveId: "1abcXYZ123456",
    takesCount: 4,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write storyboards or customShots", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("storyboards").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("storyboards").doc("sb_1").set(validStoryboard(ALICE_UID, now))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("customShots").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("customShots").doc("cs_1").set(validCustomShot(ALICE_UID, now))
  );
});

test("Owner can create, list, partial update, and delete storyboards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("storyboards").doc("sb_1");

  await assertSucceeds(ref.set(validStoryboard(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("storyboards").orderBy("updatedAt", "desc").get()
  );

  // Partial update with asymmetric 2+3 row layout succeeds
  await assertSucceeds(
    ref.update({
      title: "Testudo Ascent Cut v2 (2+3)",
      b1Branch: "C",
      layoutRows: [2, 3],
      frames: [
        { slot: "F1", label: "Opening Anchor", shotId: "s1", take: 1, pinned: true },
        { slot: "F2", label: "Catalyst", shotId: "s6", take: 2, pinned: false },
        { slot: "F3", label: "Rising Beat", shotId: "s20", take: 1, pinned: false },
        { slot: "F4", label: "Escalation", shotId: "s12", take: 1, pinned: false },
        { slot: "F5", label: "Resolution", shotId: "s7", take: 1, pinned: true },
      ],
      bridges: [
        { id: "B1", branch: "C", stageTitle: "Bridge 1", script: "Line 1", flowPrompt: "Prompt 1", blanks: validBlanks() },
        { id: "B2", branch: "B", stageTitle: "Bridge 2", script: "Line 2", flowPrompt: "Prompt 2", blanks: validBlanks() },
        { id: "B3", branch: "A", stageTitle: "Bridge 3", script: "Line 3", flowPrompt: "Prompt 3", blanks: validBlanks() },
        { id: "B4", branch: "C", stageTitle: "Bridge 4", script: "Line 4", flowPrompt: "Prompt 4", blanks: validBlanks() },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject oversized layoutRows (> 4 rows)
  await assertFails(
    ref.update({
      layoutRows: [2, 2, 2, 2, 2],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    ref.update({
      title: "Ghost Field Test",
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    ref.update({
      title: "Future TS",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("storyboards").doc("sb_2").set({
      ...validStoryboard(ALICE_UID, created),
      id: "sb_2",
    })
  );

  await assertSucceeds(ref.delete());
});

test("Owner can create, list, update, and delete customShots", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("customShots").doc("shot_1");

  await assertSucceeds(ref.set(validCustomShot(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customShots").orderBy("createdAt", "desc").get()
  );

  await assertSucceeds(
    ref.update({
      takesCount: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid origin enum
  await assertFails(
    ref.update({
      origin: "INVALID_ORIGIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user isolation blocks Bob from reading or writing Alice's data", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("storyboards").doc("sb_alice").set(validStoryboard(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("customShots").doc("cs_alice").set(validCustomShot(ALICE_UID, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("storyboards").doc("sb_alice").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("storyboards").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("storyboards").doc("sb_alice").update({ title: "Hijacked" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("storyboards").doc("sb_alice").delete());

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customShots").doc("cs_alice").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customShots").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customShots").doc("cs_spoof").set(validCustomShot(BOB_UID, created))
  );
});
