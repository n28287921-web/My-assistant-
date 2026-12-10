const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jarvis_uid";
const BOB_UID = "bob_jarvis_uid";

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

test("Unauthenticated user cannot read or write any JARVIS subcollection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "PREFERENCE",
      content: "Speak Hindi",
      language: "HI",
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated owner can create, update, list, and delete AiMemory; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const memRef = aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1");
  await assertSucceeds(
    memRef.set({
      userId: ALICE_UID,
      category: "PREFERENCE",
      content: "Respond in Hinglish with warm tone",
      language: "BILINGUAL",
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertSucceeds(
    memRef.update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field and createdAt tampering
  await assertFails(
    memRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_2").set({
      id: "mem_2",
      userId: ALICE_UID,
      category: "FACT",
      content: "Invalid id field",
      language: "EN",
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());
});

test("Tool Manager and Workflow rules enforce schema and immutable builtIn flag", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const toolRef = aliceDb.collection("users").doc(ALICE_UID).collection("tools").doc("tool_whatsapp");
  await assertSucceeds(
    toolRef.set({
      userId: ALICE_UID,
      name: "WhatsApp Drafter",
      description: "Draft WhatsApp message with confirmation",
      category: "WHATSAPP",
      actionPayload: "com.whatsapp",
      requiresConfirmation: true,
      enabled: true,
      builtIn: true,
      usageCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    toolRef.update({
      enabled: false,
      usageCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating builtIn flag
  await assertFails(
    toolRef.update({
      builtIn: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const wfRef = aliceDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_morning");
  await assertSucceeds(
    wfRef.set({
      userId: ALICE_UID,
      title: "Morning Briefing",
      triggerPhrase: "Good morning Jarvis",
      steps: ["Read schedule", "Open YouTube news"],
      enabled: true,
      requiresConfirmation: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Task history terminal state lock and Chat optional actionTool parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("task_history").doc("task_1");
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      toolName: "Phone Call",
      commandText: "Call Mom",
      status: "PENDING_CONFIRMATION",
      resultSummary: "Waiting for user confirmation",
      language: "EN",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Transition from PENDING_CONFIRMATION to CONFIRMED succeeds
  await assertSucceeds(
    taskRef.update({
      status: "CONFIRMED",
      resultSummary: "Dialer opened",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: subsequent update fails
  await assertFails(
    taskRef.update({
      status: "CANCELLED",
      resultSummary: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Chat message without optional actionTool
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chat_messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "USER",
      text: "Namaste Jarvis, open YouTube",
      language: "BILINGUAL",
      createdAt: past,
      updatedAt: past,
    })
  );
});
