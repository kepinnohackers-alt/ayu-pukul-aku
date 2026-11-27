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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPresetPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Hasselblad Natural 50mm",
    colorScience: "HASSELBLAD",
    exposureBias: 0.2,
    contrast: 1.12,
    saturation: 1.05,
    warmth: 0.08,
    sharpness: 1.2,
    vignette: 0.15,
    preferredZoom: 2.0,
    notes: "Crisp daylight portrait setup",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write presets", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("presets").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("presets").doc("p1").set(validPresetPayload(ALICE_UID))
  );
});

test("Owner can create, list, partial update, and delete valid Kotlin-mirrored presets", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("presets").doc("preset_1");

  await assertSucceeds(ref.set(validPresetPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("presets").get());

  // Optional notes omitted (mirrors .filterValues { it != null })
  const noNotesPayload = validPresetPayload(ALICE_UID);
  delete noNotesPayload.notes;
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("presets").doc("preset_2").set(noNotesPayload)
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    ref.update({
      name: "Leica Street 35mm",
      colorScience: "LEICA",
      preferredZoom: 1.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("presets").doc("bob_1").set(
      validPresetPayload(BOB_UID)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("presets").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("presets").doc("bob_1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("presets").doc("bob_1").update({ name: "Hijacked" })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("presets").doc("bob_1").delete());
});

test("Rejects invalid fields, shadow keys, immutable edits, and out-of-range values", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const presets = aliceDb.collection("users").doc(ALICE_UID).collection("presets");

  // Extra @DocumentId id field must fail
  await assertFails(presets.doc("bad_id_field").set(validPresetPayload(ALICE_UID, { id: "bad_id_field" })));

  // Spoofed userId must fail
  await assertFails(presets.doc("bad_uid").set(validPresetPayload(BOB_UID)));

  // Invalid colorScience enum must fail
  await assertFails(presets.doc("bad_enum").set(validPresetPayload(ALICE_UID, { colorScience: "CANON" })));

  // Out-of-range zoom > 500 must fail
  await assertFails(presets.doc("bad_zoom").set(validPresetPayload(ALICE_UID, { preferredZoom: 999.0 })));

  // Future timestamp must fail
  await assertFails(
    presets.doc("future_ts").set(validPresetPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Immutable createdAt change on update must fail
  await assertSucceeds(presets.doc("p_ok").set(validPresetPayload(ALICE_UID)));
  await assertFails(
    presets.doc("p_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 50),
    })
  );
});
