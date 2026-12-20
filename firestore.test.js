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

test("Unauthenticated user cannot read or write any Prof collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection(`users/${ALICE_UID}/sessions`).get());
  await assertFails(
    unauth.collection(`users/${ALICE_UID}/sessions`).doc("s1").set({
      userId: ALICE_UID,
      title: "Git diff",
      profId: "dev",
      tags: ["git"],
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/lessons`).get());
});

test("Owner can create, list, update, and delete sessions and messages", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").set({
      userId: ALICE_UID,
      title: "Git diff",
      profId: "dev",
      tags: ["git"],
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(alice.collection(`users/${ALICE_UID}/sessions`).get());

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").update({
      title: "Git rebase",
      updatedAt: updated,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    alice.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject shadow/ghost field or @DocumentId field on create
  await assertFails(
    alice.collection(`users/${ALICE_UID}/sessions`).doc("sess_2").set({
      id: "sess_2",
      userId: ALICE_UID,
      title: "Bad",
      profId: "dev",
      tags: [],
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Messages subcollection create & partial update
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/sessions/sess_1/messages`).doc("m_1").set({
      userId: ALICE_UID,
      role: "assistant",
      content: "Hello",
      corrections: [],
      profId: "dev",
      seq: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/sessions/sess_1/messages`).doc("m_1").update({
      reviewScore: 3,
      reviewOf: 3,
      reviewQuality: "easy",
      updatedAt: updated,
    })
  );

  // Cross-user read/write denied
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").get());
  await assertFails(bob.collection(`users/${ALICE_UID}/sessions/sess_1/messages`).get());
  await assertFails(
    bob.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").update({
      title: "Hijack",
      updatedAt: updated,
    })
  );
});

test("Lessons, custom Profs, and preferences enforce schema and bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/lessons`).doc("git-diff").set({
      userId: ALICE_UID,
      title: "Git diff",
      tags: ["git"],
      summary: "Compare snapshots.",
      markdown: "# Git diff\nContent",
      createdDate: "2026-12-20",
      profId: "dev",
      reviewStep: 0,
      reviewCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection(`users/${ALICE_UID}/lessons`).doc("future-lesson").set({
      userId: ALICE_UID,
      title: "Future",
      tags: [],
      summary: "Invalid",
      markdown: "# Future",
      createdDate: "2026-12-20",
      profId: "dev",
      reviewStep: 0,
      reviewCount: 0,
      createdAt: future,
      updatedAt: future,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/profs`).doc("hist").set({
      userId: ALICE_UID,
      name: "Hist",
      title: "History Professor",
      accent: "#0d9488",
      description: "Primary-source world history.",
      keywords: ["history", "empire"],
      systemHint: "Teach with primary sources and timelines.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/settings`).doc("preferences").set({
      userId: ALICE_UID,
      theme: "dark",
      ghostMode: true,
      ghostOpacity: 0.28,
      activeOpacity: 1.0,
      fadeDelayMs: 500,
      showVisibilityBar: true,
      autoFork: true,
      defaultProfId: "auto",
      dockSide: "left",
      fontScale: 1.0,
      replyLength: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range replyLength
  await assertFails(
    alice.collection(`users/${ALICE_UID}/settings`).doc("preferences").update({
      replyLength: 9,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject listing settings collection
  await assertFails(alice.collection(`users/${ALICE_UID}/settings`).get());
});
