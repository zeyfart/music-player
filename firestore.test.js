const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_ritim_123";
const BOB_UID = "bob_ritim_456";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

// --- 1. UNAUTHENTICATED DENIAL ---

test("Unauthenticated user: denied all reads and writes across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("mediaItems").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("categories").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      themeId: "obsidian_copper",
      fontId: "plus_jakarta_sans",
      preferredCloudProvider: "GOOGLE_DRIVE",
      autoScanEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

// --- 2. USER PREFERENCES (THEME, FONT, CLOUD PROVIDER) ---

test("UserPreferences: valid Kotlin create & appearance/cloud updates succeed; shadow fields & invalid enums fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  // Mirror RitimFirestoreRepository.ensureUserProfile
  await assertSucceeds(
    userRef.set({
      userId: ALICE_UID,
      displayName: "Zeynep",
      themeId: "obsidian_copper",
      fontId: "plus_jakarta_sans",
      preferredCloudProvider: "GOOGLE_DRIVE",
      autoScanEnabled: true,
      lastSyncDevice: "Pixel 9",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mirror RitimFirestoreRepository.updateAppearance
  await assertSucceeds(
    userRef.update({
      themeId: "lavender_glass",
      fontId: "outfit",
      updatedAt: pastDate(1000),
    })
  );

  // Mirror RitimFirestoreRepository.updateCloudSettings
  await assertSucceeds(
    userRef.update({
      preferredCloudProvider: "DROPBOX",
      autoScanEnabled: false,
      lastSyncDevice: "Galaxy S25",
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid themeId enum
  await assertFails(
    userRef.update({
      themeId: "unknown_theme",
      updatedAt: pastDate(200),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    userRef.update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    userRef.update({
      isAdmin: true,
      updatedAt: pastDate(100),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    userRef.update({
      themeId: "daylight_minimal",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// --- 3. CUSTOM CATEGORIES & PLAYLISTS ---

test("Categories & Playlists: owner CRUD and empty subcollection listing succeed; cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  // Empty subcollection list queries (mirroring observeCategories & observePlaylists)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );

  // Mirror createCategory
  const catRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("categories")
    .doc("cat_night_drive");

  await assertSucceeds(
    catRef.set({
      userId: ALICE_UID,
      name: "Gece Sürüşü",
      iconKey: "headphones",
      colorHex: "#2ED3C6",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mirror createPlaylist & updatePlaylistTracks
  const plRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("playlists")
    .doc("pl_favorites_mix");

  await assertSucceeds(
    plRef.set({
      userId: ALICE_UID,
      name: "Yolculuk Listesi",
      description: "Uzun yol müzikleri",
      trackIds: ["media_abc123"],
      accentHex: "#F0A35E",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    plRef.update({
      trackIds: ["media_abc123", "media_def456"],
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid colorHex
  await assertFails(
    catRef.update({
      colorHex: "not-a-hex",
      updatedAt: pastDate(500),
    })
  );

  // Cross-user isolation: Bob cannot read, list, update, or delete Alice's data
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("categories").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_favorites_mix").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_favorites_mix").delete()
  );
});

// --- 4. SYNCED MEDIA ITEMS (AUDIO & VIDEO + CLOUD BACKUP) ---

test("SyncedMediaItems: create, categorize, favorite, cloud backup, playCount, and strict @DocumentId rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(12000);
  const itemRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("mediaItems")
    .doc("media_a1b2c3d4e5f6");

  // Empty subcollection list query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("mediaItems").get()
  );

  // Mirror upsertScannedMediaItems create payload (NO `id` key!)
  await assertSucceeds(
    itemRef.set({
      userId: ALICE_UID,
      title: "Anadolu Akustik",
      artist: "Studio Ensemble",
      album: "Gece Kayıtları",
      mediaType: "AUDIO",
      categoryId: "cat_acoustic",
      favorite: false,
      durationMs: 215000,
      fileSizeBytes: 5242880,
      mimeType: "audio/mpeg",
      folderName: "Music",
      localUri: "content://com.android.externalstorage.documents/document/primary%3AMusic%2Ftrack.mp3",
      cloudProvider: "NONE",
      backedUp: false,
      playCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mirror updateMediaCategory
  await assertSucceeds(
    itemRef.update({
      categoryId: "cat_lofi",
      updatedAt: pastDate(3000),
    })
  );

  // Mirror toggleFavorite
  await assertSucceeds(
    itemRef.update({
      favorite: true,
      updatedAt: pastDate(2000),
    })
  );

  // Mirror recordCloudBackup (Google Drive / Dropbox)
  await assertSucceeds(
    itemRef.update({
      cloudProvider: "GOOGLE_DRIVE",
      backedUp: true,
      cloudBackupPath: "content://com.google.android.apps.docs.storage/document/acc%3D1",
      updatedAt: pastDate(1000),
    })
  );

  // Mirror incrementPlayCount (post-transform integer value)
  await assertSucceeds(
    itemRef.update({
      playCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Reject `@DocumentId` `id` field inside document body on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("mediaItems")
      .doc("media_bad_id_key")
      .set({
        id: "media_bad_id_key",
        userId: ALICE_UID,
        title: "Invalid ID Field",
        artist: "Test",
        album: "Test",
        mediaType: "VIDEO",
        categoryId: "cat_video_clip",
        favorite: false,
        durationMs: 60000,
        fileSizeBytes: 1024000,
        mimeType: "video/mp4",
        folderName: "Movies",
        cloudProvider: "NONE",
        backedUp: false,
        playCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject spoofing another userId
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("mediaItems")
      .doc("media_spoof")
      .set({
        userId: BOB_UID,
        title: "Spoofed",
        artist: "",
        album: "",
        mediaType: "AUDIO",
        categoryId: "cat_general",
        favorite: false,
        durationMs: 10000,
        fileSizeBytes: 1024,
        mimeType: "audio/mpeg",
        folderName: "Music",
        cloudProvider: "NONE",
        backedUp: false,
        playCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user isolation on mediaItems
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("mediaItems")
      .doc("media_a1b2c3d4e5f6")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("mediaItems")
      .doc("media_a1b2c3d4e5f6")
      .update({ favorite: false, updatedAt: pastDate(200) })
  );

  // Owner delete succeeds
  await assertSucceeds(itemRef.delete());
});
