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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRoomPayload(hostUid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    roomCode: "DOFUS1",
    hostUid,
    hostName: "Alice",
    status: "waiting",
    visibility: "public",
    maxPlayers: 4,
    startingPioux: 1000000,
    fillWithBots: true,
    memberUids: [hostUid],
    players: [
      {
        id: 0,
        uid: hostUid,
        name: "Alice",
        token: "IOP",
        isBot: false,
        pioux: 1000000,
        position: 0,
        inPrison: false,
        prisonTurns: 0,
        prisonKeys: 0,
        trapStock: 2,
        shieldTurns: 0,
        isBankrupt: false,
      },
    ],
    tileStates: {},
    traps: [],
    alliances: [],
    bankPioux: 99000000,
    currentPlayerIndex: 0,
    activeTurnUid: hostUid,
    turnPhase: "WAITING_TO_ROLL",
    dice1: 1,
    dice2: 1,
    consecutiveDoubles: 0,
    rolledDoublesThisTurn: false,
    activeCardId: 0,
    pendingPurchaseTileId: -1,
    cardDeckOrder: [],
    deckCursor: 0,
    logs: ["Salon créé par Alice"],
    bannerMessage: "En attente des joueurs...",
    winnerId: -1,
    stateVersion: 0,
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated users cannot read or write users or rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").doc("DOFUS1").get());
  await assertFails(
    unauthDb
      .collection("rooms")
      .where("status", "==", "waiting")
      .where("visibility", "==", "public")
      .get()
  );
  await assertFails(
    unauthDb.collection("rooms").doc("DOFUS1").set(validRoomPayload(ALICE_UID))
  );
});

test("UserProfile: owner create/update succeeds; cross-user & ghost field fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredToken: "IOP",
      gamesPlayed: 0,
      gamesWon: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update works
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredToken: "CRA",
      gamesPlayed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "FutureAlice",
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Rooms: create, join, start, synchronized turn, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const initialRoom = validRoomPayload(ALICE_UID);
  await assertSucceeds(
    aliceDb.collection("rooms").doc("DOFUS1").set(initialRoom)
  );

  // Unfiltered list query MUST fail
  await assertFails(bobDb.collection("rooms").get());

  // Filtered public waiting query succeeds
  await assertSucceeds(
    bobDb
      .collection("rooms")
      .where("status", "==", "waiting")
      .where("visibility", "==", "public")
      .get()
  );

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("rooms").doc("DOFUS1").update({
      memberUids: [ALICE_UID, BOB_UID],
      players: [
        ...initialRoom.players,
        {
          id: 1,
          uid: BOB_UID,
          name: "Bob",
          token: "CRA",
          isBot: false,
          pioux: 1000000,
          position: 0,
          inPrison: false,
          prisonTurns: 0,
          prisonKeys: 0,
          trapStock: 2,
          shieldTurns: 0,
          isBankrupt: false,
        },
      ],
      bannerMessage: "Bob a rejoint le salon !",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-host Bob cannot start the game
  await assertFails(
    bobDb.collection("rooms").doc("DOFUS1").update({
      status: "playing",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Host Alice starts the game
  await assertSucceeds(
    aliceDb.collection("rooms").doc("DOFUS1").update({
      status: "playing",
      stateVersion: 1,
      cardDeckOrder: [1, 2, 3],
      bannerMessage: "Partie lancée !",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-member Charlie cannot join or read active private/playing room
  await assertFails(charlieDb.collection("rooms").doc("DOFUS1").get());
  await assertFails(
    charlieDb.collection("rooms").doc("DOFUS1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      stateVersion: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Member query succeeds for Bob
  await assertSucceeds(
    bobDb
      .collection("rooms")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Stale stateVersion write fails; valid stateVersion + 1 succeeds
  await assertFails(
    aliceDb.collection("rooms").doc("DOFUS1").update({
      dice1: 4,
      dice2: 5,
      stateVersion: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc("DOFUS1").update({
      dice1: 4,
      dice2: 5,
      turnPhase: "POST_ROLL",
      stateVersion: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Finish game (terminal lock)
  await assertSucceeds(
    bobDb.collection("rooms").doc("DOFUS1").update({
      status: "finished",
      turnPhase: "GAME_OVER",
      winnerId: 0,
      winnerName: "Alice",
      stateVersion: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // No further updates allowed once finished
  await assertFails(
    aliceDb.collection("rooms").doc("DOFUS1").update({
      bannerMessage: "Reopen",
      stateVersion: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
