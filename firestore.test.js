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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validUserProfile(uid, ts = pastDate()) {
  return {
    userId: uid,
    managerName: "Alex Mercer",
    clubName: "Teesside XI",
    coins: 2500,
    wins: 0,
    draws: 0,
    losses: 0,
    goalsFor: 0,
    goalsAgainst: 0,
    packsOpened: 0,
    rating: 1000,
    formation: "4-3-3",
    deckCardIds: ["card_1", "card_2"],
    startingXiIds: ["card_1"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCard(playerId = "will_lankshear", ts = pastDate()) {
  return {
    playerId,
    rarity: "ICON_HOLO",
    overall: 92,
    listed: false,
    acquiredFrom: "PACK",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validListing(sellerId, ts = pastDate()) {
  return {
    sellerId,
    sellerName: "Teesside XI",
    cardId: "card_1",
    playerId: "will_lankshear",
    rarity: "ICON_HOLO",
    overall: 92,
    price: 4500,
    status: "ACTIVE",
    claimed: false,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("cards").get());
  await assertFails(db.collection("market_listings").where("status", "==", "ACTIVE").get());
});

test("User profile: owner create, partial update, immutable guards, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 3100,
      wins: 1,
      goalsFor: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt edit & ghost field & cross-user read
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 5000,
      updatedAt: new Date(Date.now() + 60000), // future timestamp denied
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 99999 }));
});

test("Owned cards: owner CRUD, list wildcard isolation, reject @DocumentId field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cards").doc("card_1").set(validCard())
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cards").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cards").doc("card_1").update({
      listed: true,
      updatedAt: pastDate(1000),
    })
  );

  // Reject extra `id` field and rating tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cards").doc("card_2").set({
      ...validCard(),
      id: "card_2",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cards").doc("card_1").update({
      overall: 99,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cards").get()
  );
});

test("Match records: owner create & list allowed, updates denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1");

  await assertSucceeds(
    ref.set({
      opponentName: "Rob Edwards XI",
      opponentClub: "Middlesbrough",
      opponentRating: 82,
      homeScore: 2,
      awayScore: 1,
      outcome: "WIN",
      coinsEarned: 450,
      ratingDelta: 24,
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );
  await assertFails(ref.update({ homeScore: 5 }));
});

test("Market listings: create, active list query, buy, seller claim, terminal lock, self-buy denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("market_listings").doc("listing_1").set(validListing(ALICE_UID))
  );

  // Aligned queries succeed; unfiltered fails because of CANCELLED/unscoped potential
  await assertSucceeds(
    bobDb.collection("market_listings").where("status", "==", "ACTIVE").get()
  );
  await assertSucceeds(
    aliceDb.collection("market_listings").where("sellerId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("market_listings").get());

  // Self-buy denied
  await assertFails(
    aliceDb.collection("market_listings").doc("listing_1").update({
      status: "SOLD",
      buyerId: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Price hijack denied
  await assertFails(
    bobDb.collection("market_listings").doc("listing_1").update({
      status: "SOLD",
      buyerId: BOB_UID,
      price: 100,
      updatedAt: pastDate(500),
    })
  );

  // Bob buys legitimately
  await assertSucceeds(
    bobDb.collection("market_listings").doc("listing_1").update({
      status: "SOLD",
      buyerId: BOB_UID,
      updatedAt: pastDate(400),
    })
  );

  // Sold listing cannot be deleted or re-bought
  await assertFails(aliceDb.collection("market_listings").doc("listing_1").delete());
  await assertFails(
    bobDb.collection("market_listings").doc("listing_1").update({
      status: "ACTIVE",
      updatedAt: pastDate(300),
    })
  );

  // Seller claims proceeds once
  await assertSucceeds(
    aliceDb.collection("market_listings").doc("listing_1").update({
      claimed: true,
      updatedAt: pastDate(200),
    })
  );

  // Terminal lock after claimed == true
  await assertFails(
    aliceDb.collection("market_listings").doc("listing_1").update({
      claimed: false,
      updatedAt: pastDate(100),
    })
  );
});
