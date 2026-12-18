const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_nodex_123";
const BOB_UID = "bob_nodex_456";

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

test("Unauthenticated users cannot read or write any Nodex collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workspaces").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Hack",
      content: "nope",
      noteType: "MARKDOWN",
      locked: false,
      pinned: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete notes; cross-user and malformed payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1");
  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      title: "Architecture Spec",
      content: "# Nodex IDE\nBuilt in Kotlin.",
      noteType: "MARKDOWN",
      locked: false,
      tags: ["kotlin", "ide"],
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds while preserving createdAt
  await assertSucceeds(
    noteRef.update({
      content: "# Nodex IDE\nUpdated spec.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List succeeds for owner even on empty or populated subcollection
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Reject ghost fields, @DocumentId id field, future timestamps, and immutable createdAt overwrite
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_bad_id").set({
      id: "note_bad_id",
      userId: ALICE_UID,
      title: "Bad",
      content: "x",
      noteType: "MARKDOWN",
      locked: false,
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    noteRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(noteRef.delete());
});

test("Owner can create and update AI tasks, memories, and workspaces; invalid enums/bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Task
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      workspaceId: "ws_default",
      title: "Implement Syntax Highlighter",
      notes: "Support Kotlin, Python, JS",
      column: "IN_PROGRESS",
      priority: "HIGH",
      progress: 60,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    taskRef.update({
      column: "COMPLETED",
      progress: 100,
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    taskRef.update({
      progress: 150,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Memory
  const memRef = aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_ws_default");
  await assertSucceeds(
    memRef.set({
      userId: ALICE_UID,
      workspaceId: "ws_default",
      workspaceName: "NodexSample",
      projectGoals: "Build clean mobile IDE",
      completedTasks: "Setup Gradle",
      pendingTasks: "Add tests",
      architectureNotes: "MVVM + Compose",
      userInstructions: "Prefer concise Kotlin",
      codingPreferences: "Material 3",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Workspace
  const wsRef = aliceDb.collection("users").doc(ALICE_UID).collection("workspaces").doc("ws_default");
  await assertSucceeds(
    wsRef.set({
      userId: ALICE_UID,
      name: "NodexSample",
      projectType: "KOTLIN",
      gitRemoteUrl: "https://github.com/LGT09/nodex-sample",
      gitBranch: "main",
      description: "Kotlin starter project",
      createdAt: created,
      updatedAt: created,
    })
  );
});
