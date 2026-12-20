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
const ADMIN_UID = "admin_ayaz_001";
const ADMIN_EMAIL = "ayazbugti100@gmail.com";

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

test("Unauthenticated user cannot read or write users or feedback", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("feedback").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@gmail.com",
      imageLimit: 10,
      imageUsed: 0,
      chatLimit: 50,
      chatUsed: 0,
      voiceLimit: 10,
      voiceUsed: 0,
      status: "active",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated user can create own default profile and update usage counters only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@gmail.com",
      photoUrl: "https://lh3.googleusercontent.com/a/alice",
      imageLimit: 10,
      imageUsed: 0,
      chatLimit: 50,
      chatUsed: 0,
      voiceLimit: 10,
      voiceUsed: 0,
      status: "active",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: "https://lh3.googleusercontent.com/a/alice-v2",
      imageUsed: 1,
      chatUsed: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User cannot escalate their own imageLimit or status
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      imageLimit: 500,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User cannot create profile with higher limits or spoofed future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob",
      email: "bob@gmail.com",
      imageLimit: 500,
      imageUsed: 0,
      chatLimit: 50,
      chatUsed: 0,
      voiceLimit: 10,
      voiceUsed: 0,
      status: "active",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      chatUsed: 4,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Non-admin user cannot list all users or read all feedback", async () => {
  const otherDb = testEnv.authenticatedContext(BOB_UID, {
    email: "nawazbugtiofficial@gmail.com",
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@gmail.com",
      imageLimit: 10,
      imageUsed: 2,
      chatLimit: 50,
      chatUsed: 5,
      voiceLimit: 10,
      voiceUsed: 0,
      status: "active",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("feedback").doc("fb_1").set({
      userId: ALICE_UID,
      userEmail: "alice@gmail.com",
      userName: "Alice",
      feedbackType: "dislike",
      messageId: 12,
      userPrompt: "Hi",
      aiReply: "Hello",
      createdAt: past,
    });
  });

  await assertFails(otherDb.collection("users").doc(ALICE_UID).get());
  await assertFails(otherDb.collection("users").get());
  await assertFails(otherDb.collection("feedback").get());
});

test("Only ayazbugti100@gmail.com admin can list all users, sync limits, and read feedback feed", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@gmail.com",
      imageLimit: 10,
      imageUsed: 10,
      chatLimit: 50,
      chatUsed: 12,
      voiceLimit: 10,
      voiceUsed: 0,
      status: "active",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("feedback").doc("fb_like_1").set({
      userId: ALICE_UID,
      userEmail: "alice@gmail.com",
      userName: "Alice",
      feedbackType: "like",
      messageId: 99,
      userPrompt: "Explain Kotlin",
      aiReply: "Kotlin is concise.",
      createdAt: past,
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      imageLimit: 25,
      chatLimit: 100,
      voiceLimit: 20,
      status: "active",
      updatedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("feedback").orderBy("createdAt", "desc").get()
  );
});

test("Authenticated user can submit valid like/dislike feedback for themselves only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("feedback").doc("fb_alice_1").set({
      userId: ALICE_UID,
      userEmail: "alice@gmail.com",
      userName: "Alice",
      feedbackType: "dislike",
      messageId: 42,
      userPrompt: "Test question",
      aiReply: "Sample AI reply",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot spoof another user's UID on feedback
  await assertFails(
    aliceDb.collection("feedback").doc("fb_spoof_1").set({
      userId: BOB_UID,
      userEmail: "bob@gmail.com",
      userName: "Bob",
      feedbackType: "like",
      messageId: 43,
      userPrompt: "Test",
      aiReply: "Reply",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});
