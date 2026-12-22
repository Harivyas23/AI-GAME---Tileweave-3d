const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_survivor";
const BOB_UID = "bob_survivor";
const SERVER_ID = "srv_cascade_01";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    callsign: "RangerAlpha",
    health: 100,
    hunger: 88,
    thirst: 82,
    stamina: 100,
    warmth: 75,
    xp: 120,
    level: 2,
    daysSurvived: 1,
    kills: 3,
    pvpKills: 0,
    wood: 24,
    stone: 14,
    fiber: 10,
    scrap: 6,
    meat: 4,
    waterFlasks: 2,
    berries: 5,
    medkits: 1,
    ammo: 18,
    fuel: 60,
    equippedWeapon: "AXE",
    ownedWeapons: ["KNIFE", "AXE", "BOW"],
    worldX: 1600.0,
    worldY: 1600.0,
    activeMissionId: "m_campfire",
    completedMissionIds: [],
    activeServerId: "",
    createdAt: now,
    updatedAt: now,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write survivor profiles or servers", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past)));
  await assertFails(unauthDb.collection("servers").where("visibility", "==", "PUBLIC").get());
});

test("Survivor profile enforces ownership, schema, and immutable createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ createdAt: new Date(Date.now() - 1000), updatedAt: new Date(Date.now() - 1000) }));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({ health: 80, wood: 30, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ health: 150, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set({ ...validProfile(ALICE_UID, past), id: ALICE_UID }));
});

test("Solo shelters are isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 4000);

  const shelterPayload = {
    ownerId: ALICE_UID,
    structureType: "CABIN",
    worldX: 1550.5,
    worldY: 1620.2,
    rotation: 0.0,
    hp: 400,
    maxHp: 400,
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("shelters").doc("sh_1").set(shelterPayload));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("shelters").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shelters").get());
});

test("Public servers allow aligned list query and reject unfiltered list query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("servers").doc(SERVER_ID).set({
      ownerId: ALICE_UID,
      name: "Cascade Ridge PvP",
      region: "NA-WEST",
      mode: "PVP",
      visibility: "PUBLIC",
      weatherPreset: "DYNAMIC",
      maxPlayers: 16,
      playerCount: 1,
      memberUids: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bobDb.collection("servers").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("servers").get());
  await assertSucceeds(
    bobDb.collection("servers").doc(SERVER_ID).update({
      playerCount: 2,
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Presence & events inside public server
  await assertSucceeds(
    bobDb.collection("servers").doc(SERVER_ID).collection("players").doc(BOB_UID).set({
      userId: BOB_UID,
      serverId: SERVER_ID,
      visibility: "PUBLIC",
      memberUids: [ALICE_UID, BOB_UID],
      callsign: "WolfScout",
      worldX: 1640.0,
      worldY: 1580.0,
      heading: 1.2,
      health: 100,
      mode: "PVP",
      weapon: "RIFLE",
      driving: false,
      alive: true,
      kills: 2,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("servers").doc(SERVER_ID).collection("players").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    aliceDb.collection("servers").doc(SERVER_ID).collection("players").doc(BOB_UID).update({ health: 10, updatedAt: new Date(Date.now() - 500) })
  );
});
