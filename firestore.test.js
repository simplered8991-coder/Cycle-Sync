const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const WIFE_UID = "wife_uid_123";
const HUSBAND_UID = "husband_uid_456";
const STRANGER_UID = "stranger_uid_789";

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users cannot read or write any CycleSync collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(WIFE_UID).get());
  await assertFails(unauth.collection("cycles").doc(WIFE_UID).get());
  await assertFails(unauth.collection("invites").doc("ABCD1234").get());
  await assertFails(
    unauth.collection("cycles").doc(WIFE_UID).collection("logs").get()
  );
  await assertFails(
    unauth.collection("cycles").doc(WIFE_UID).collection("shared_logs").get()
  );
  await assertFails(
    unauth.collection("users").doc(WIFE_UID).set({
      userId: WIFE_UID,
      displayName: "Eve",
      role: "OWNER",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profiles are strictly owner-isolated (no cross-user PII reads)", async () => {
  const wifeDb = testEnv.authenticatedContext(WIFE_UID).firestore();
  const husbandDb = testEnv.authenticatedContext(HUSBAND_UID).firestore();

  await assertSucceeds(
    wifeDb.collection("users").doc(WIFE_UID).set({
      userId: WIFE_UID,
      displayName: "Elena",
      email: "elena@example.com",
      role: "OWNER",
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  // Owner can update displayName & role
  await assertSucceeds(
    wifeDb.collection("users").doc(WIFE_UID).update({
      displayName: "Elena M.",
      updatedAt: pastDate(1000),
    })
  );

  // Stranger / partner cannot read or list another user's private profile
  await assertFails(husbandDb.collection("users").doc(WIFE_UID).get());
  await assertFails(husbandDb.collection("users").get());
  await assertFails(
    husbandDb.collection("users").doc(WIFE_UID).update({ displayName: "Hacked" })
  );
});

test("Cycle profile creation, shadow-field rejection, and future timestamp rejection", async () => {
  const wifeDb = testEnv.authenticatedContext(WIFE_UID).firestore();
  const created = pastDate(10000);

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    wifeDb.collection("cycles").doc(WIFE_UID).set({
      ownerUid: WIFE_UID,
      ownerName: "Elena",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lastPeriodStart: "2026-11-28",
      sharePredictions: true,
      shareSymptoms: true,
      shareMoods: true,
      shareNotes: false,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    wifeDb.collection("cycles").doc(WIFE_UID).set({
      ownerUid: WIFE_UID,
      ownerName: "Elena",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lastPeriodStart: "2026-11-28",
      sharePredictions: true,
      shareSymptoms: true,
      shareMoods: true,
      shareNotes: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Valid creation succeeds
  await assertSucceeds(
    wifeDb.collection("cycles").doc(WIFE_UID).set({
      ownerUid: WIFE_UID,
      ownerName: "Elena",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lastPeriodStart: "2026-11-28",
      sharePredictions: true,
      shareSymptoms: true,
      shareMoods: true,
      shareNotes: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt cannot be overwritten
  await assertFails(
    wifeDb.collection("cycles").doc(WIFE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Atomic partner invite creation, claiming via WriteBatch, and unauthorized join denial", async () => {
  const wifeDb = testEnv.authenticatedContext(WIFE_UID).firestore();
  const husbandDb = testEnv.authenticatedContext(HUSBAND_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);
  const code = "ROSE7429";

  await assertSucceeds(
    wifeDb.collection("cycles").doc(WIFE_UID).set({
      ownerUid: WIFE_UID,
      ownerName: "Elena",
      averageCycleLength: 28,
      averagePeriodLength: 5,
      lastPeriodStart: "2026-11-28",
      activeInviteCode: code,
      sharePredictions: true,
      shareSymptoms: true,
      shareMoods: true,
      shareNotes: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    wifeDb.collection("invites").doc(code).set({
      ownerUid: WIFE_UID,
      ownerName: "Elena",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Stranger cannot list invites to scrape codes
  await assertFails(strangerDb.collection("invites").get());

  // Stranger cannot hijack cycles/{WIFE_UID} directly without claiming the invite atomically
  await assertFails(
    strangerDb.collection("cycles").doc(WIFE_UID).update({
      partnerUid: STRANGER_UID,
      partnerName: "Intruder",
      updatedAt: pastDate(2000),
    })
  );

  // Husband reads invite by exact code and claims via WriteBatch
  const inviteSnap = await assertSucceeds(
    husbandDb.collection("invites").doc(code).get()
  );
  const ownerUid = inviteSnap.data().ownerUid;

  const batch = husbandDb.batch();
  batch.update(husbandDb.collection("invites").doc(code), {
    active: false,
    claimedByUid: HUSBAND_UID,
    updatedAt: pastDate(1000),
  });
  batch.update(husbandDb.collection("cycles").doc(ownerUid), {
    partnerUid: HUSBAND_UID,
    partnerName: "Marcus",
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(batch.commit());

  // Husband can query linked cycle with .where("partnerUid", "==", HUSBAND_UID)
  await assertSucceeds(
    husbandDb.collection("cycles").where("partnerUid", "==", HUSBAND_UID).get()
  );

  // Unfiltered query on cycles is rejected
  await assertFails(husbandDb.collection("cycles").get());

  // Stranger still cannot read Wife's cycle
  await assertFails(strangerDb.collection("cycles").doc(WIFE_UID).get());
});

test("Private daily logs vs privacy-filtered shared logs & partner revocation", async () => {
  const wifeDb = testEnv.authenticatedContext(WIFE_UID).firestore();
  const husbandDb = testEnv.authenticatedContext(HUSBAND_UID).firestore();
  const created = pastDate(10000);
  const dateKey = "2026-12-03";

  // Owner writes private daily log
  await assertSucceeds(
    wifeDb
      .collection("cycles")
      .doc(WIFE_UID)
      .collection("logs")
      .doc(dateKey)
      .set({
        ownerUid: WIFE_UID,
        dateKey,
        periodFlow: "MEDIUM",
        symptoms: ["CRAMPS", "FATIGUE"],
        mood: "SENSITIVE",
        energyLevel: 2,
        painLevel: 3,
        privateNote: "Strictly private reflection",
        partnerNote: "Could use chamomile tea tonight",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Owner writes privacy-filtered shared log (NO privateNote!)
  await assertSucceeds(
    wifeDb
      .collection("cycles")
      .doc(WIFE_UID)
      .collection("shared_logs")
      .doc(dateKey)
      .set({
        ownerUid: WIFE_UID,
        dateKey,
        allowedUids: [WIFE_UID, HUSBAND_UID],
        periodFlow: "MEDIUM",
        symptoms: ["CRAMPS", "FATIGUE"],
        mood: "SENSITIVE",
        energyLevel: 2,
        painLevel: 3,
        partnerNote: "Could use chamomile tea tonight",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Husband CANNOT read private logs collection (even get or list)
  await assertFails(
    husbandDb
      .collection("cycles")
      .doc(WIFE_UID)
      .collection("logs")
      .doc(dateKey)
      .get()
  );
  await assertFails(
    husbandDb.collection("cycles").doc(WIFE_UID).collection("logs").get()
  );

  // Husband CAN query shared_logs with array-contains filter
  await assertSucceeds(
    husbandDb
      .collection("cycles")
      .doc(WIFE_UID)
      .collection("shared_logs")
      .where("allowedUids", "array-contains", HUSBAND_UID)
      .get()
  );

  // Husband CANNOT write or modify shared_logs
  await assertFails(
    husbandDb
      .collection("cycles")
      .doc(WIFE_UID)
      .collection("shared_logs")
      .doc(dateKey)
      .update({ mood: "HAPPY", updatedAt: pastDate(500) })
  );

  // Unfiltered shared_logs query by husband fails
  await assertFails(
    husbandDb.collection("cycles").doc(WIFE_UID).collection("shared_logs").get()
  );

  // Owner revokes partner from shared_log -> husband immediately loses access
  await assertSucceeds(
    wifeDb
      .collection("cycles")
      .doc(WIFE_UID)
      .collection("shared_logs")
      .doc(dateKey)
      .update({
        allowedUids: [WIFE_UID],
        updatedAt: pastDate(500),
      })
  );

  await assertFails(
    husbandDb
      .collection("cycles")
      .doc(WIFE_UID)
      .collection("shared_logs")
      .doc(dateKey)
      .get()
  );
});
