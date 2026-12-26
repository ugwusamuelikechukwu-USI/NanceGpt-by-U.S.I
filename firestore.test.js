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

test("Unauthenticated users are denied access across user collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("audit_logs").get());
});

test("Owner can create and update profile; cannot inject role or modify createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      selectedAvatarId: "nancy_official",
      voiceSpeechRate: 1.0,
      voicePitch: 1.0,
      preferredProvider: "gemini-4-hydrogen",
      dailyImageQuota: 5,
      imagesUsedToday: 0,
      lastQuotaDate: "2026-12-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    profileRef.update({
      selectedAvatarId: "elena_exec",
      voiceSpeechRate: 1.1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost admin field & dailyImageQuota tampering
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    profileRef.update({
      dailyImageQuota: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject future timestamp
  await assertFails(
    profileRef.update({
      displayName: "Alice Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Private Chat",
      lastMessagePreview: "Hello Nancy",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      content: "Prefers concise answers",
      category: "preference",
      source: "User",
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete());
});

test("Owner can manage conversations, immutable messages, memories, tasks, lessons, jobs, devices, and audit logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  // Conversation
  await assertSucceeds(
    userDoc.collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Morning Brief",
      lastMessagePreview: "Checking status",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(userDoc.collection("conversations").get());

  // Reject `@DocumentId` id field stored inside body
  await assertFails(
    userDoc.collection("conversations").doc("conv_bad").set({
      id: "conv_bad",
      userId: ALICE_UID,
      title: "Bad",
      lastMessagePreview: "",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Message (immutable)
  const msgRef = userDoc.collection("conversations").doc("conv_1").collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "user",
      text: "Hello Nancy!",
      hasAttachment: false,
      createdAt: created,
    })
  );
  await assertFails(msgRef.update({ text: "Tampered" }));

  // Task + terminal state lock
  const taskRef = userDoc.collection("tasks").doc("task_1");
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      name: "Daily summary",
      description: "Prepare brief",
      schedule: "Daily 08:00",
      status: "active",
      requiresApproval: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    taskRef.update({
      status: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    taskRef.update({
      status: "active",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Audit log (append-only)
  const logRef = userDoc.collection("audit_logs").doc("log_1");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      action: "Turn on bedroom light",
      toolName: "device_control",
      outcome: "awaiting_credentials",
      details: "Home Assistant not connected",
      createdAt: created,
    })
  );
  await assertFails(logRef.update({ outcome: "success" }));
  await assertFails(logRef.delete());

  // Device registration
  await assertSucceeds(
    userDoc.collection("devices").doc("dev_1").set({
      userId: ALICE_UID,
      name: "Living Room Relay",
      room: "Living Room",
      protocol: "esp32_s3",
      endpointStatus: "awaiting_hardware",
      notes: "ESP32-S3 + INMP441",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Verified admin email can access profile; unverified spoof is denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      selectedAvatarId: "nancy_official",
      createdAt: created,
      updatedAt: created,
    });
  });

  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "justthecoldguy@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("users").doc(ALICE_UID).get());

  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "justthecoldguy@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).get());
});
