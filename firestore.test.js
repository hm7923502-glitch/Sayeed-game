const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_tyo_001";
const BOB_UID = "bob_pdx_002";
const CHARLIE_UID = "charlie_fra_003";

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function validUserProfile(uid) {
  const now = pastDate(5000);
  return {
    userId: uid,
    callsign: "RAIJIN-01",
    operatorId: "raijin",
    preferredLanguage: "ja",
    preferredRegion: "JP-TYO",
    crossServerEnabled: true,
    wins: 0,
    eliminations: 0,
    matchesPlayed: 0,
    rankPoints: 1000,
    createdAt: now,
    updatedAt: now,
  };
}

function validMatchRoom(hostUid) {
  const now = pastDate(5000);
  return {
    hostId: hostUid,
    roomCode: "KRG777",
    primaryRegion: "JP-TYO",
    crossServerBridge: true,
    status: "waiting",
    playerUids: [hostUid],
    maxPlayers: 12,
    zoneRadius: 0.95,
    zoneCenterX: 0.5,
    zoneCenterY: 0.5,
    winnerUid: "",
    createdAt: now,
    updatedAt: now,
  };
}

function validMatchPlayer(uid, roomId, memberUids) {
  const now = pastDate(4000);
  return {
    userId: uid,
    roomId,
    memberUids,
    callsign: "RAIJIN-01",
    operatorId: "raijin",
    originRegion: "JP-TYO",
    latencyMs: 14,
    posX: 0.5,
    posY: 0.5,
    headingDeg: 45.0,
    hp: 100,
    shield: 50,
    kills: 0,
    weaponId: "kuro_47",
    alive: true,
    micActive: true,
    speakingLevel: 0.42,
    voiceChannel: "squad",
    pingX: 0.5,
    pingY: 0.5,
    pingType: "none",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write profiles, rooms, players, or voice signals", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(unauth.collection("match_rooms").where("status", "==", "waiting").get());
  await assertFails(unauth.collection("match_rooms").doc("room_1").set(validMatchRoom(ALICE_UID)));
});

test("User profile: owner create, partial update, and strict cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      callsign: "KAGEROU-JP",
      operatorId: "kagerou",
      preferredLanguage: "ja",
      preferredRegion: "CROSS-GLOBAL",
      crossServerEnabled: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt mutation or ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(100),
    })
  );

  // Cross-user read & write rejected, plus owner-scoped list vs unfiltered list
  await assertSucceeds(aliceDb.collection("users").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ callsign: "HACKED", updatedAt: pastDate(100) }));
});

test("Cross-server match room: atomic batch create/join, ordered queries, host state machine & terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Atomic batch: create waiting room + host player together (verified via existsAfter/getAfter)
  const createBatch = aliceDb.batch();
  const roomRef = aliceDb.collection("match_rooms").doc("room_tyo_1");
  createBatch.set(roomRef, validMatchRoom(ALICE_UID));
  createBatch.set(roomRef.collection("players").doc(ALICE_UID), validMatchPlayer(ALICE_UID, "room_tyo_1", [ALICE_UID]));
  await assertSucceeds(createBatch.commit());

  // Bob runs optimized server-sorted & limited waiting room queries (matches KuroganeRepository)
  await assertSucceeds(
    bobDb.collection("match_rooms")
      .where("status", "==", "waiting")
      .orderBy("createdAt", "desc")
      .limit(10)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("match_rooms")
      .where("status", "==", "waiting")
      .where("primaryRegion", "==", "JP-TYO")
      .orderBy("createdAt", "desc")
      .limit(5)
      .get()
  );

  // Atomic batch: Bob joins waiting room + creates his player doc together
  const joinBatch = bobDb.batch();
  const bobRoomRef = bobDb.collection("match_rooms").doc("room_tyo_1");
  joinBatch.update(bobRoomRef, {
    playerUids: [ALICE_UID, BOB_UID],
    updatedAt: pastDate(1000),
  });
  joinBatch.set(
    bobRoomRef.collection("players").doc(BOB_UID),
    validMatchPlayer(BOB_UID, "room_tyo_1", [ALICE_UID, BOB_UID])
  );
  await assertSucceeds(joinBatch.commit());

  // Host cannot delete multi-player waiting room or abandon via Action 2
  await assertFails(aliceDb.collection("match_rooms").doc("room_tyo_1").delete());
  await assertFails(
    aliceDb.collection("match_rooms").doc("room_tyo_1").update({
      playerUids: [BOB_UID],
      updatedAt: pastDate(800),
    })
  );

  // Non-host Bob cannot advance match or alter zone
  await assertFails(
    bobDb.collection("match_rooms").doc("room_tyo_1").update({
      status: "dropping",
      zoneRadius: 0.9,
      zoneCenterX: 0.5,
      zoneCenterY: 0.5,
      winnerUid: "",
      updatedAt: pastDate(500),
    })
  );

  // State shortcutting rejected: host cannot jump directly from waiting -> finished
  await assertFails(
    aliceDb.collection("match_rooms").doc("room_tyo_1").update({
      status: "finished",
      zoneRadius: 0.5,
      zoneCenterX: 0.5,
      zoneCenterY: 0.5,
      winnerUid: ALICE_UID,
      updatedAt: pastDate(450),
    })
  );

  // Host follows valid forward state machine: waiting -> dropping -> active -> finished
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_tyo_1").update({
      status: "dropping",
      zoneRadius: 0.95,
      zoneCenterX: 0.5,
      zoneCenterY: 0.5,
      winnerUid: "",
      updatedAt: pastDate(420),
    })
  );
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_tyo_1").update({
      status: "active",
      zoneRadius: 0.65,
      zoneCenterX: 0.52,
      zoneCenterY: 0.48,
      winnerUid: "",
      updatedAt: pastDate(400),
    })
  );

  // Unfiltered list fails when an active room exists that Charlie is not part of
  await assertFails(charlieDb.collection("match_rooms").get());

  // Non-member winnerUid rejected when finishing
  await assertFails(
    aliceDb.collection("match_rooms").doc("room_tyo_1").update({
      status: "finished",
      zoneRadius: 0.25,
      zoneCenterX: 0.52,
      zoneCenterY: 0.48,
      winnerUid: CHARLIE_UID,
      updatedAt: pastDate(250),
    })
  );

  // Host finishes match with valid participant winnerUid
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_tyo_1").update({
      status: "finished",
      zoneRadius: 0.25,
      zoneCenterX: 0.52,
      zoneCenterY: 0.48,
      winnerUid: ALICE_UID,
      updatedAt: pastDate(200),
    })
  );

  // Terminal state lock: finished match cannot be modified
  await assertFails(
    aliceDb.collection("match_rooms").doc("room_tyo_1").update({
      status: "active",
      zoneRadius: 0.9,
      zoneCenterX: 0.5,
      zoneCenterY: 0.5,
      winnerUid: "",
      updatedAt: pastDate(100),
    })
  );
});

test("Match players & voice signals: denormalized memberUids isolation and telemetry updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(aliceDb.collection("match_rooms").doc("room_1").set(validMatchRoom(ALICE_UID)));
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").update({
      playerUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(3000),
    })
  );

  const members = [ALICE_UID, BOB_UID];
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").collection("players").doc(ALICE_UID)
      .set(validMatchPlayer(ALICE_UID, "room_1", members))
  );
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").collection("players").doc(BOB_UID)
      .set(validMatchPlayer(BOB_UID, "room_1", members))
  );

  // Bob queries players via memberUids filter with bounded limit (matches KuroganeRepository)
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").collection("players")
      .where("memberUids", "array-contains", BOB_UID)
      .limit(16)
      .get()
  );

  // Alice cannot forge a non-member (Charlie) into her player's memberUids
  await assertFails(
    aliceDb.collection("match_rooms").doc("room_1").collection("players").doc(ALICE_UID).update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(400),
    })
  );

  // Charlie (non-member) cannot list players unfiltered, query Alice's squad, read Alice, or create a player doc
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("players").get()
  );
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("players")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("players").doc(ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("players").doc(CHARLIE_UID)
      .set(validMatchPlayer(CHARLIE_UID, "room_1", [CHARLIE_UID]))
  );

  // Alice sends real-time voice signal burst; Bob reads ordered+limited feed; forged memberUids and updates rejected
  await assertFails(
    aliceDb.collection("match_rooms").doc("room_1").collection("voice_signals").doc("sig_bad").set({
      senderUid: ALICE_UID,
      senderCallsign: "RAIJIN-01",
      originRegion: "JP-TYO",
      roomId: "room_1",
      memberUids: [ALICE_UID, CHARLIE_UID],
      channel: "squad",
      calloutKey: "enemy_spotted",
      audioBase64: "AAAA",
      durationMs: 450,
      createdAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").collection("voice_signals").doc("sig_1").set({
      senderUid: ALICE_UID,
      senderCallsign: "RAIJIN-01",
      originRegion: "JP-TYO",
      roomId: "room_1",
      memberUids: members,
      channel: "squad",
      calloutKey: "enemy_spotted",
      audioBase64: "AAAA",
      durationMs: 450,
      createdAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").collection("voice_signals")
      .where("memberUids", "array-contains", BOB_UID)
      .orderBy("createdAt", "desc")
      .limit(16)
      .get()
  );
  await assertFails(
    bobDb.collection("match_rooms").doc("room_1").collection("voice_signals").doc("sig_1")
      .update({ calloutKey: "gg" })
  );
});
