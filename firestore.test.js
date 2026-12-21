const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alpha";
const GUEST_UID = "guest_bravo";
const P3_UID = "player_charlie";
const OUTSIDER_UID = "outsider_zulu";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeMatchCreate(nowDate, mode = "4V4", maxPlayers = 8) {
  return {
    hostUid: HOST_UID,
    guestUid: "",
    hostName: "Ghost",
    guestName: "",
    mode,
    maxPlayers,
    memberUids: [HOST_UID],
    alphaUids: [HOST_UID],
    bravoUids: [],
    playerNames: { [HOST_UID]: "Ghost" },
    playerHp: { [HOST_UID]: 100 },
    playerKills: { [HOST_UID]: 0 },
    status: "WAITING",
    syncStartMs: 0,
    winnerUid: "",
    winnerTeam: "",
    hostHp: 100,
    guestHp: 100,
    alphaScore: 0,
    bravoScore: 0,
    hostWeapon: "M4A1",
    guestWeapon: "M9",
    hostKills: 0,
    guestKills: 0,
    hostHits: 0,
    guestHits: 0,
    healPads: [],
    lastShotId: "",
    lastShotByUid: "",
    lastShotTargetUid: "",
    lastShotZone: "NONE",
    lastShotDamage: 0,
    lastShotWeapon: "NONE",
    lastPingMs: 0,
    createdAt: nowDate,
    updatedAt: nowDate,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users blocked on users, leaderboard, and matches", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("leaderboard").get());
  await assertFails(unauth.collection("matches").where("status", "==", "WAITING").get());
  await assertFails(unauth.collection("matches").doc("SQ4V4X").set(makeMatchCreate(past)));
});

test("Leaderboard public-to-signed-in, owner-write-only", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();
  const past = new Date(Date.now() - 1000);

  await assertSucceeds(
    hostDb.collection("leaderboard").doc(HOST_UID).set({
      userId: HOST_UID,
      callsign: "Ghost",
      rp: 1240,
      level: 5,
      wins: 6,
      matchesPlayed: 8,
      kills: 14,
      headshots: 5,
      winStreak: 2,
      updatedAt: past,
    })
  );

  await assertSucceeds(guestDb.collection("leaderboard").orderBy("rp", "desc").get());
  await assertFails(guestDb.collection("leaderboard").doc(HOST_UID).update({ rp: 9999, updatedAt: past }));
});

test("4v4 squad lifecycle: join, 10s sync check, active, zone shot, heal pad, Champions finish lock", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();
  const p3Db = testEnv.authenticatedContext(P3_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = new Date(Date.now() - 6000);

  await assertSucceeds(hostDb.collection("matches").doc("SQ4V4X").set(makeMatchCreate(created)));

  // Guest joins Team Bravo
  await assertSucceeds(
    guestDb.collection("matches").doc("SQ4V4X").update({
      guestUid: GUEST_UID,
      guestName: "Spectre",
      guestWeapon: "MP5K",
      memberUids: [HOST_UID, GUEST_UID],
      bravoUids: [GUEST_UID],
      playerNames: { [HOST_UID]: "Ghost", [GUEST_UID]: "Spectre" },
      playerHp: { [HOST_UID]: 100, [GUEST_UID]: 100 },
      playerKills: { [HOST_UID]: 0, [GUEST_UID]: 0 },
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Third real player joins Team Alpha
  await assertSucceeds(
    p3Db.collection("matches").doc("SQ4V4X").update({
      memberUids: [HOST_UID, GUEST_UID, P3_UID],
      alphaUids: [HOST_UID, P3_UID],
      playerNames: { [HOST_UID]: "Ghost", [GUEST_UID]: "Spectre", [P3_UID]: "Viper" },
      playerHp: { [HOST_UID]: 100, [GUEST_UID]: 100, [P3_UID]: 100 },
      playerKills: { [HOST_UID]: 0, [GUEST_UID]: 0, [P3_UID]: 0 },
      updatedAt: new Date(Date.now() - 4500),
    })
  );

  // Host starts 10s server sync check
  await assertSucceeds(
    hostDb.collection("matches").doc("SQ4V4X").update({
      status: "SYNC_CHECK",
      syncStartMs: Date.now() - 4000,
      healPads: [{ id: "h1", angleDeg: 45, elevationDeg: -6, distanceM: 3.2, healAmount: 35, active: true }],
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Outsider blocked from active/sync room
  await assertFails(outsiderDb.collection("matches").doc("SQ4V4X").get());

  // Advance to ACTIVE
  await assertSucceeds(
    hostDb.collection("matches").doc("SQ4V4X").update({
      status: "ACTIVE",
      lastPingMs: 38,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Host fires cheated damage -99 -> REJECTED
  await assertFails(
    hostDb.collection("matches").doc("SQ4V4X").update({
      lastShotId: "bad_01",
      lastShotByUid: HOST_UID,
      lastShotTargetUid: GUEST_UID,
      lastShotZone: "HEAD",
      lastShotDamage: 99,
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Host fires valid HEADSHOT -60
  await assertSucceeds(
    hostDb.collection("matches").doc("SQ4V4X").update({
      guestHp: 40,
      playerHp: { [HOST_UID]: 100, [GUEST_UID]: 40, [P3_UID]: 100 },
      hostHits: 1,
      lastShotId: "shot_101",
      lastShotByUid: HOST_UID,
      lastShotTargetUid: GUEST_UID,
      lastShotZone: "HEAD",
      lastShotDamage: 60,
      lastShotWeapon: "M4A1",
      lastPingMs: 34,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Guest uses AR healing pad (+35 HP -> 75 HP)
  await assertSucceeds(
    guestDb.collection("matches").doc("SQ4V4X").update({
      guestHp: 75,
      playerHp: { [HOST_UID]: 100, [GUEST_UID]: 75, [P3_UID]: 100 },
      healPads: [{ id: "h1", angleDeg: 45, elevationDeg: -6, distanceM: 3.2, healAmount: 35, active: false }],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Finish match with CHAMPIONS winnerTeam ALPHA
  await assertSucceeds(
    hostDb.collection("matches").doc("SQ4V4X").update({
      guestHp: 0,
      playerHp: { [HOST_UID]: 100, [GUEST_UID]: 0, [P3_UID]: 100 },
      playerKills: { [HOST_UID]: 1, [GUEST_UID]: 0, [P3_UID]: 0 },
      alphaScore: 1,
      hostKills: 1,
      hostHits: 2,
      status: "FINISHED",
      winnerUid: HOST_UID,
      winnerTeam: "ALPHA",
      lastShotId: "shot_102",
      lastShotByUid: HOST_UID,
      lastShotTargetUid: GUEST_UID,
      lastShotZone: "HEAD",
      lastShotDamage: 60,
      lastShotWeapon: "M4A1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock
  await assertFails(
    guestDb.collection("matches").doc("SQ4V4X").update({
      hostHp: 0,
      lastShotId: "shot_999",
      lastShotByUid: GUEST_UID,
      lastShotTargetUid: HOST_UID,
      lastShotZone: "HEAD",
      lastShotDamage: 60,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
