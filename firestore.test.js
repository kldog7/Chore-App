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
const ALICE_EMAIL = "alice@gmail.com";
const BOB_UID = "bob_456";
const BOB_EMAIL = "bob@gmail.com";
const CHARLIE_UID = "charlie_789";
const CHARLIE_EMAIL = "charlie@gmail.com";
const HOUSEHOLD_ID = "hh_shared_1";
const JOIN_CODE = "K7P3M9QX";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function authCtx(uid, email, emailVerified = true) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: emailVerified,
  });
}

function validUserProfile(uid, email, householdId, partnerSlot, ts) {
  return {
    userId: uid,
    email,
    householdId,
    partnerSlot,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validHousehold(ownerUid, ownerEmail, ts, overrides = {}) {
  return {
    ownerUid,
    memberUids: [ownerUid],
    memberEmails: [ownerEmail],
    invitedEmail: "",
    joinCode: JOIN_CODE,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validSettings(householdId, ts) {
  return {
    householdId,
    partnerAName: "Alex",
    partnerBName: "Sam",
    activePartnerId: "A",
    themeMode: "SYSTEM",
    resetDayOfWeek: 1,
    resetHour: 20,
    resetMinute: 0,
    weeklyReward: "Winner picks Friday takeaway",
    currentWeekStartMillis: Date.now() - 86400000,
    currentWeekNumber: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validChore(householdId, userId, ts, overrides = {}) {
  return {
    householdId,
    userId,
    weekId: "",
    partnerId: "A",
    title: "Deep clean bathroom",
    rawInput: "spent an hour cleaning the bathroom",
    category: "CLEANING",
    durationMinutes: 60,
    effortScore: 72,
    aiReasoning: "Scrubbing and disinfecting for an hour is high physical effort.",
    completedAtMillis: Date.now() - 60000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validWeekSummary(householdId, userId, ts, overrides = {}) {
  return {
    householdId,
    userId,
    weekNumber: 1,
    startMillis: Date.now() - 604800000,
    endMillis: Date.now() - 1000,
    partnerAName: "Alex",
    partnerBName: "Sam",
    partnerAScore: 120,
    partnerBScore: 95,
    winnerId: "A",
    rewardText: "Winner picks Friday takeaway",
    totalChores: 4,
    totalMinutes: 140,
    biggestChoreTitle: "Deep clean bathroom",
    biggestChoreScore: 72,
    biggestChorePartnerId: "A",
    biggestChoreCategory: "CLEANING",
    biggestChoreDuration: 60,
    biggestChoreReasoning: "High physical effort and unpleasantness.",
    categoryBreakdowns: [
      { category: "CLEANING", partnerAPoints: 72, partnerBPoints: 40 },
    ],
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users and collection enumeration are denied", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauth.collection("households").doc(HOUSEHOLD_ID).get());
  await assertFails(unauth.collection(`households/${HOUSEHOLD_ID}/chores`).get());
  await assertFails(unauth.collection("join_codes").doc(JOIN_CODE).get());
  await assertFails(unauth.collection("email_invites").doc(BOB_EMAIL).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ALICE_EMAIL, HOUSEHOLD_ID, "A", ts)));

  // Authenticated users still cannot list/enumerate households, users, join_codes, or email_invites
  await assertFails(alice.collection("households").get());
  await assertFails(alice.collection("users").get());
  await assertFails(alice.collection("join_codes").get());
  await assertFails(alice.collection("email_invites").get());
});

test("Owner creates household, profile, join code, settings, chore, and summary", async () => {
  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("households").doc(HOUSEHOLD_ID).set(validHousehold(ALICE_UID, ALICE_EMAIL, ts))
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ALICE_EMAIL, HOUSEHOLD_ID, "A", ts))
  );
  await assertSucceeds(
    alice.collection("join_codes").doc(JOIN_CODE).set({
      householdId: HOUSEHOLD_ID,
      ownerUid: ALICE_UID,
      partnerAName: "Alex",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/settings`).doc("preferences").set(validSettings(HOUSEHOLD_ID, ts))
  );
  // Empty list succeeds
  await assertSucceeds(alice.collection(`households/${HOUSEHOLD_ID}/chores`).get());
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c1").set(validChore(HOUSEHOLD_ID, ALICE_UID, ts))
  );
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/week_summaries`).doc("w1").set(validWeekSummary(HOUSEHOLD_ID, ALICE_UID, ts))
  );
  // Immutable archive update denied
  await assertFails(
    alice.collection(`households/${HOUSEHOLD_ID}/week_summaries`).doc("w1").update({
      partnerAScore: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Partner joins via verified Gmail invite and shares chores immediately", async () => {
  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const bobVerified = authCtx(BOB_UID, BOB_EMAIL, true).firestore();
  const bobUnverified = authCtx(BOB_UID, BOB_EMAIL, false).firestore();
  const charlie = authCtx(CHARLIE_UID, CHARLIE_EMAIL, true).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("households").doc(HOUSEHOLD_ID).set(
      validHousehold(ALICE_UID, ALICE_EMAIL, ts, { invitedEmail: BOB_EMAIL })
    )
  );
  await assertSucceeds(
    alice.collection("email_invites").doc(BOB_EMAIL).set({
      householdId: HOUSEHOLD_ID,
      ownerUid: ALICE_UID,
      invitedEmail: BOB_EMAIL,
      partnerAName: "Alex",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c_alice").set(validChore(HOUSEHOLD_ID, ALICE_UID, ts))
  );

  // Unverified Gmail claim cannot read invite or join
  await assertFails(bobUnverified.collection("email_invites").doc(BOB_EMAIL).get());
  await assertFails(
    bobUnverified.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberEmails: [ALICE_EMAIL, BOB_EMAIL],
      invitedEmail: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Charlie cannot read Bob's invite or Alice's chores
  await assertFails(charlie.collection("email_invites").doc(BOB_EMAIL).get());
  await assertFails(charlie.collection(`households/${HOUSEHOLD_ID}/chores`).get());

  // Non-existent invite check returns cleanly (no null resource error)
  await assertSucceeds(charlie.collection("email_invites").doc(CHARLIE_EMAIL).get());

  // Verified Bob reads his invite, joins household, and deletes invite
  await assertSucceeds(bobVerified.collection("email_invites").doc(BOB_EMAIL).get());
  await assertSucceeds(
    bobVerified.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberEmails: [ALICE_EMAIL, BOB_EMAIL],
      invitedEmail: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(bobVerified.collection("email_invites").doc(BOB_EMAIL).delete());
  await assertSucceeds(
    bobVerified.collection("users").doc(BOB_UID).set(validUserProfile(BOB_UID, BOB_EMAIL, HOUSEHOLD_ID, "B", ts))
  );

  // Bob instantly sees Alice's older chore, updates it, and logs his own chore
  await assertSucceeds(bobVerified.collection(`households/${HOUSEHOLD_ID}/chores`).get());
  await assertSucceeds(
    bobVerified.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c_alice").update({
      effortScore: 80,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobVerified.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c_bob").set(
      validChore(HOUSEHOLD_ID, BOB_UID, new Date(Date.now() - 500), { partnerId: "B", title: "Vacuum living room" })
    )
  );

  // Household is now full (max 2) — Charlie cannot join even knowing the join code
  await assertFails(
    charlie.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      lastJoinCode: JOIN_CODE,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Partner joins via 8-char join code; wrong code is rejected; removal revokes access", async () => {
  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const bob = authCtx(BOB_UID, BOB_EMAIL, true).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("households").doc(HOUSEHOLD_ID).set(validHousehold(ALICE_UID, ALICE_EMAIL, ts))
  );
  await assertSucceeds(
    alice.collection("join_codes").doc(JOIN_CODE).set({
      householdId: HOUSEHOLD_ID,
      ownerUid: ALICE_UID,
      partnerAName: "Alex",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c1").set(validChore(HOUSEHOLD_ID, ALICE_UID, ts))
  );

  // Wrong code rejected
  await assertFails(
    bob.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberEmails: [ALICE_EMAIL, BOB_EMAIL],
      lastJoinCode: "WRNG2345",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid lookup + matching join code succeeds
  await assertSucceeds(bob.collection("join_codes").doc(JOIN_CODE).get());
  await assertSucceeds(
    bob.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberEmails: [ALICE_EMAIL, BOB_EMAIL],
      lastJoinCode: JOIN_CODE,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(bob.collection(`households/${HOUSEHOLD_ID}/chores`).get());

  // Owner removes Bob -> Bob loses access immediately
  await assertSucceeds(
    alice.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID],
      memberEmails: [ALICE_EMAIL],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bob.collection(`households/${HOUSEHOLD_ID}/chores`).get());
});

test("Legacy solo user collections are read-only for owner migration", async () => {
  const ts = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${ALICE_UID}/chores`).doc("old_1").set({ title: "Old chore", createdAt: ts });
  });

  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const bob = authCtx(BOB_UID, BOB_EMAIL).firestore();

  await assertSucceeds(alice.collection(`users/${ALICE_UID}/chores`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/chores`).get());
  await assertFails(alice.collection(`users/${ALICE_UID}/chores`).doc("new_1").set({ title: "Nope" }));
});

test("Atomic createHousehold batch succeeds using existsAfter/getAfter", async () => {
  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const ts = new Date(Date.now() - 5000);

  const batch = alice.batch();
  batch.set(
    alice.collection("households").doc(HOUSEHOLD_ID),
    validHousehold(ALICE_UID, ALICE_EMAIL, ts)
  );
  batch.set(alice.collection("join_codes").doc(JOIN_CODE), {
    householdId: HOUSEHOLD_ID,
    ownerUid: ALICE_UID,
    partnerAName: "Alex",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(
    alice.collection(`households/${HOUSEHOLD_ID}/settings`).doc("preferences"),
    validSettings(HOUSEHOLD_ID, ts)
  );
  batch.set(
    alice.collection("users").doc(ALICE_UID),
    validUserProfile(ALICE_UID, ALICE_EMAIL, HOUSEHOLD_ID, "A", ts)
  );
  await assertSucceeds(batch.commit());

  // Subsequent chore write: "Take out the trash" for Partner A (8 pts)
  const trashChore = validChore(HOUSEHOLD_ID, ALICE_UID, new Date(Date.now() - 1000), {
    partnerId: "A",
    title: "Take out the trash",
    rawInput: "took out the trash",
    category: "YARD",
    durationMinutes: 5,
    effortScore: 8,
    aiReasoning: "Quick household errand with light physical effort.",
  });
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("trash_1").set(trashChore)
  );

  // Edit points (8 -> 15) and reassign partner (A -> B)
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("trash_1").update({
      partnerId: "B",
      title: "Take out the trash",
      category: "YARD",
      durationMinutes: 10,
      effortScore: 15,
      aiReasoning: "Heavy bags carried to the curb.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Archive week in a single batch (summary + mark chore archived + advance week settings)
  const archiveBatch = alice.batch();
  archiveBatch.set(
    alice.collection(`households/${HOUSEHOLD_ID}/week_summaries`).doc("week_1"),
    validWeekSummary(HOUSEHOLD_ID, ALICE_UID, new Date(Date.now() - 400), {
      partnerAScore: 0,
      partnerBScore: 15,
      winnerId: "B",
      totalChores: 1,
      totalMinutes: 10,
      biggestChoreTitle: "Take out the trash",
      biggestChoreScore: 15,
      biggestChorePartnerId: "B",
      biggestChoreCategory: "YARD",
      biggestChoreDuration: 10,
      biggestChoreReasoning: "Heavy bags carried to the curb.",
      categoryBreakdowns: [
        { category: "YARD", partnerAPoints: 0, partnerBPoints: 15 },
      ],
    })
  );
  archiveBatch.update(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("trash_1"),
    { weekId: "week_1", updatedAt: new Date(Date.now() - 400) }
  );
  archiveBatch.update(
    alice.collection(`households/${HOUSEHOLD_ID}/settings`).doc("preferences"),
    {
      currentWeekStartMillis: Date.now() - 400,
      currentWeekNumber: 2,
      updatedAt: new Date(Date.now() - 400),
    }
  );
  await assertSucceeds(archiveBatch.commit());
});

test("Atomic legacy migration batch migrates settings, chores, and summaries", async () => {
  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const charlie = authCtx(CHARLIE_UID, CHARLIE_EMAIL).firestore();
  const ts = new Date(Date.now() - 5000);

  // Unauthorized user cannot create settings inside Alice's household in the same batch
  const badBatch = charlie.batch();
  badBatch.set(
    charlie.collection("households").doc(HOUSEHOLD_ID),
    validHousehold(ALICE_UID, ALICE_EMAIL, ts)
  );
  badBatch.set(
    charlie.collection(`households/${HOUSEHOLD_ID}/settings`).doc("preferences"),
    validSettings(HOUSEHOLD_ID, ts)
  );
  await assertFails(badBatch.commit());

  // Legitimate owner atomic household setup + chunked chore & summary migration
  const setupBatch = alice.batch();
  setupBatch.set(
    alice.collection("households").doc(HOUSEHOLD_ID),
    validHousehold(ALICE_UID, ALICE_EMAIL, ts)
  );
  setupBatch.set(alice.collection("join_codes").doc(JOIN_CODE), {
    householdId: HOUSEHOLD_ID,
    ownerUid: ALICE_UID,
    partnerAName: "Alex",
    createdAt: ts,
    updatedAt: ts,
  });
  setupBatch.set(
    alice.collection(`households/${HOUSEHOLD_ID}/settings`).doc("preferences"),
    validSettings(HOUSEHOLD_ID, ts)
  );
  setupBatch.set(
    alice.collection("users").doc(ALICE_UID),
    validUserProfile(ALICE_UID, ALICE_EMAIL, HOUSEHOLD_ID, "A", ts)
  );
  await assertSucceeds(setupBatch.commit());

  const migrateBatch = alice.batch();
  migrateBatch.set(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("old_1"),
    validChore(HOUSEHOLD_ID, ALICE_UID, ts, { title: "Take out bins", effortScore: 8 })
  );
  migrateBatch.set(
    alice.collection(`households/${HOUSEHOLD_ID}/week_summaries`).doc("sum_1"),
    validWeekSummary(HOUSEHOLD_ID, ALICE_UID, ts)
  );
  await assertSucceeds(migrateBatch.commit());
});

test("Partner join via code updates household + profile atomically and can delete/undo chore", async () => {
  const alice = authCtx(ALICE_UID, ALICE_EMAIL).firestore();
  const bob = authCtx(BOB_UID, BOB_EMAIL, true).firestore();
  const ts = new Date(Date.now() - 8000);

  // Alice creates household atomically
  const setup = alice.batch();
  setup.set(alice.collection("households").doc(HOUSEHOLD_ID), validHousehold(ALICE_UID, ALICE_EMAIL, ts));
  setup.set(alice.collection("join_codes").doc(JOIN_CODE), {
    householdId: HOUSEHOLD_ID,
    ownerUid: ALICE_UID,
    partnerAName: "Alex",
    createdAt: ts,
    updatedAt: ts,
  });
  setup.set(alice.collection(`households/${HOUSEHOLD_ID}/settings`).doc("preferences"), validSettings(HOUSEHOLD_ID, ts));
  setup.set(alice.collection("users").doc(ALICE_UID), validUserProfile(ALICE_UID, ALICE_EMAIL, HOUSEHOLD_ID, "A", ts));
  await assertSucceeds(setup.commit());

  // Alice logs a trash chore
  await assertSucceeds(
    alice.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c_trash").set(
      validChore(HOUSEHOLD_ID, ALICE_UID, ts, { title: "Take out trash", effortScore: 8 })
    )
  );

  // Bob joins atomically with joinCode + profile write
  const join = bob.batch();
  join.update(bob.collection("households").doc(HOUSEHOLD_ID), {
    memberUids: [ALICE_UID, BOB_UID],
    memberEmails: [ALICE_EMAIL, BOB_EMAIL],
    lastJoinCode: JOIN_CODE,
    updatedAt: new Date(Date.now() - 2000),
  });
  join.set(
    bob.collection("users").doc(BOB_UID),
    validUserProfile(BOB_UID, BOB_EMAIL, HOUSEHOLD_ID, "B", new Date(Date.now() - 2000))
  );
  await assertSucceeds(join.commit());

  // Bob deletes Alice's chore and restores it (undo action recreates doc with Bob's uid)
  await assertSucceeds(
    bob.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c_trash").delete()
  );
  await assertSucceeds(
    bob.collection(`households/${HOUSEHOLD_ID}/chores`).doc("c_trash").set(
      validChore(HOUSEHOLD_ID, BOB_UID, new Date(Date.now() - 1000), { title: "Take out trash", effortScore: 8 })
    )
  );
});

