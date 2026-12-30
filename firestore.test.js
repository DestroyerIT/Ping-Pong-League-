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
const CHARLIE_UID = "charlie_789";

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

test("Unauthenticated users cannot read or write shared collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("players").where("visibility", "==", "SHARED").get());
  await assertFails(unauthDb.collection("leagues").where("visibility", "==", "SHARED").get());
  await assertFails(unauthDb.collection("matches").where("visibility", "==", "SHARED").get());
  await assertFails(
    unauthDb.collection("players").doc(ALICE_UID).set({
      ownerUid: ALICE_UID,
      profileType: "SELF",
      visibility: "SHARED",
      name: "Alice",
      nickname: "",
      playStyle: "Ofensivo",
      colorIndex: 0,
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Users create their own SELF profile, share reads across users, and cannot hijack others' profiles", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Alice creates her own SELF profile at players/{ALICE_UID}
  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).set({
      ownerUid: ALICE_UID,
      profileType: "SELF",
      visibility: "SHARED",
      name: "Alice",
      nickname: "TopSpin",
      playStyle: "Diestra • Ofensiva",
      colorIndex: 0,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot create SELF profile under another doc ID
  await assertFails(
    bobDb.collection("players").doc("fake_self_id").set({
      ownerUid: BOB_UID,
      profileType: "SELF",
      visibility: "SHARED",
      name: "Bob",
      nickname: "",
      playStyle: "",
      colorIndex: 1,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob creates his own SELF profile
  await assertSucceeds(
    bobDb.collection("players").doc(BOB_UID).set({
      ownerUid: BOB_UID,
      profileType: "SELF",
      visibility: "SHARED",
      name: "Bob",
      nickname: "Ace",
      playStyle: "Zurdo • Control",
      colorIndex: 1,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query succeeds for both Alice and Bob; unfiltered query fails
  await assertSucceeds(bobDb.collection("players").where("visibility", "==", "SHARED").get());
  await assertFails(bobDb.collection("players").get());

  // Alice can update her own profile, Bob cannot edit or delete Alice's profile
  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).update({
      name: "Alice Pro",
      nickname: "Spin",
      playStyle: "Diestra • Loop",
      colorIndex: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("players").doc(ALICE_UID).update({
      name: "Hijacked",
      nickname: "",
      playStyle: "",
      colorIndex: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("players").doc(ALICE_UID).delete());
});

test("Leagues are shared, allow self-join by other users, and lock when COMPLETED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("leagues").doc("liga_1").set({
      ownerUid: ALICE_UID,
      visibility: "SHARED",
      name: "Liga Oficina",
      format: "SINGLE_ROUND_ROBIN",
      bestOfSets: 3,
      pointsPerSet: 11,
      status: "ACTIVE",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Charlie reads shared leagues
  await assertSucceeds(charlieDb.collection("leagues").where("visibility", "==", "SHARED").get());

  // Charlie self-joins by adding his own UID
  await assertSucceeds(
    charlieDb.collection("leagues").doc("liga_1").update({
      participantIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Charlie cannot hijack league name or remove existing participants
  await assertFails(
    charlieDb.collection("leagues").doc("liga_1").update({
      name: "Liga Secuestrada",
      participantIds: [CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Organizer completes league
  await assertSucceeds(
    aliceDb.collection("leagues").doc("liga_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal lock prevents edits after COMPLETED
  await assertFails(
    aliceDb.collection("leagues").doc("liga_1").update({
      name: "Reabierta",
      participantIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Shared matches can be read by all users and only deleted by their creator", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("matches").doc("m_shared_1").set({
      createdByUid: ALICE_UID,
      visibility: "SHARED",
      player1Id: ALICE_UID,
      player2Id: BOB_UID,
      player1Name: "Alice",
      player2Name: "Bob",
      winnerId: ALICE_UID,
      player1Sets: 2,
      player2Sets: 1,
      setScores: ["11-8", "9-11", "11-6"],
      player1TotalPoints: 31,
      player2TotalPoints: 25,
      matchType: "INDIVIDUAL",
      leagueId: "",
      leagueName: "",
      bestOfSets: 3,
      pointsPerSet: 11,
      playedAtEpochMs: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can read shared matches via filtered query
  await assertSucceeds(bobDb.collection("matches").where("visibility", "==", "SHARED").get());
  await assertFails(bobDb.collection("matches").get());

  // Bob cannot delete Alice's match record, Alice can
  await assertFails(bobDb.collection("matches").doc("m_shared_1").delete());
  await assertSucceeds(aliceDb.collection("matches").doc("m_shared_1").delete());
});
