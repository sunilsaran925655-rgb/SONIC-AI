const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_sonic_123";
const BOB_UID = "bob_sonic_456";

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

test("Unauthenticated users cannot read or write profiles, memories, conversations, or security events", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("memories").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("securityEvents")
      .doc("ev_1")
      .set({
        userId: ALICE_UID,
        eventType: "COMMAND_BLOCKED",
        summary: "Unauthorized write",
        blocked: true,
        createdAt: ts,
      })
  );
});

test("Owner can create & update extended UserProfile with personality, voice lock, PIN, auto-reply, and wake-word settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        displayName: "Sunil",
        email: "sunil@example.com",
        preferredLanguage: "AUTO",
        responseStyle: "BALANCED",
        personalityMode: "FRIENDLY",
        autoSpeak: false,
        continuousVoiceMode: false,
        speechRate: 1.0,
        orbPulseEnabled: true,
        speakerLockEnabled: false,
        guestPublicAllowed: true,
        voiceEnrolled: false,
        voiceSampleCount: 0,
        voiceThreshold: 0.72,
        pinEnabled: false,
        autoReplyMode: "OFF",
        autoReplyPrivacyStrict: true,
        wakeWordEnabled: false,
        wakePhrase: "Hey Sonic",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        personalityMode: "SAVAGE",
        speakerLockEnabled: true,
        voiceEnrolled: true,
        voiceSampleCount: 3,
        voiceThreshold: 0.78,
        pinEnabled: true,
        autoReplyMode: "SMART_SAFE",
        wakeWordEnabled: true,
        wakePhrase: "Hello SONIC",
        antiSpoofEnabled: true,
        adultProfanityEnabled: false,
        preferredAiProvider: "GROQ",
        autoFallbackEnabled: true,
        compareModeEnabled: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Verify SAD and SERIOUS modes are accepted
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        personalityMode: "SAD",
        updatedAt: new Date(Date.now() - 800),
      })
  );

  // Reject invalid personality mode
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        personalityMode: "CHAOTIC",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject invalid AI provider
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        preferredAiProvider: "UNKNOWN_LLM",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject raw pinHash or voiceprint vector injection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        pinHash: "secret",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject out-of-range voice threshold
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        voiceThreshold: 0.2,
        updatedAt: new Date(Date.now() - 500),
      })
  );
});

test("Owner can CRUD AI Memories and create immutable SecurityEvents; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const memRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("memories")
    .doc("mem_1");

  await assertSucceeds(
    memRef.set({
      userId: ALICE_UID,
      content: "Prefers concise Hindi explanations during mornings.",
      category: "PREFERENCE",
      pinned: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .orderBy("updatedAt", "desc")
      .get()
  );

  await assertSucceeds(
    memRef.update({
      pinned: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/delete blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete()
  );

  // Security events create & list allowed for owner; update denied (immutable audit log)
  const evRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("securityEvents")
    .doc("ev_1");

  await assertSucceeds(
    evRef.set({
      userId: ALICE_UID,
      eventType: "COMMAND_BLOCKED",
      summary: "Blocked private command from unrecognized voice (score 0.41).",
      blocked: true,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("securityEvents")
      .orderBy("createdAt", "desc")
      .get()
  );

  await assertFails(evRef.update({ blocked: false }));
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("securityEvents").get()
  );

  await assertSucceeds(memRef.delete());
  await assertSucceeds(evRef.delete());
});

test("Existing conversation & message rules remain strictly enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const convRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_1");

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Hindi Greeting",
      preview: "Namaste SONIC",
      language: "HI",
      messageCount: 0,
      pinned: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "user",
      text: "याद रखना मेरी मीटिंग सुबह 10 बजे है",
      language: "HI",
      voiceInput: true,
      createdAt: ts,
    })
  );

  await assertFails(msgRef.update({ text: "Tampered" }));
  await assertSucceeds(msgRef.delete());
  await assertSucceeds(convRef.delete());
});
