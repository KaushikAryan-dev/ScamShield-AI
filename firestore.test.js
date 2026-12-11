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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("scan_history").get());
  await assertFails(
    unauthDb.collection("phone_reports").where("moderationStatus", "==", "APPROVED").get()
  );
  await assertFails(
    unauthDb.collection("phone_reports").doc("rep_1").set({
      authorId: ALICE_UID,
      authorAlias: "Guard Alice",
      normalizedNumber: "+919876543210",
      countryName: "India",
      category: "OTP_SCAM",
      scamReport: true,
      rating: 1,
      comment: "Asked for UPI PIN over phone call.",
      helpfulCount: 0,
      unhelpfulCount: 0,
      moderationStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile & scan_history: strict owner isolation, partial update, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Alice creates her profile (no @DocumentId id field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      saveHistoryConsent: true,
      totalScans: 0,
      reportsSubmitted: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or update Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice creates a scan_history entry (with optional phoneNumberNormalized omitted)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scan_history").doc("scan_1").set({
      userId: ALICE_UID,
      entryType: "MESSAGE_SCAN",
      queryText: "URGENT: Your bank KYC is suspended. Click bit.ly/fake-kyc",
      riskScore: 92,
      verdict: "HIGH_RISK",
      category: "KYC Phishing",
      summary: "Suspicious shortened link urging immediate KYC action.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice creates a phone_lookup entry (with optional phoneNumberNormalized present)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scan_history").doc("scan_2").set({
      userId: ALICE_UID,
      entryType: "PHONE_LOOKUP",
      queryText: "1930",
      riskScore: 5,
      verdict: "OFFICIALLY_VERIFIED",
      category: "Cybercrime Helpline",
      summary: "National Cybercrime Reporting Helpline (India).",
      phoneNumberNormalized: "1930",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot list or delete Alice's scan_history
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scan_history").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scan_history").doc("scan_1").delete()
  );

  // Alice can list and delete her own scan_history
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("scan_history").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scan_history").doc("scan_1").delete()
  );
});

test("CommunityPhoneReport: create, filtered list, atomic vote, duplicate vote rejection, and abuse flag", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject ghost field / @DocumentId id field / fake initial votes
  await assertFails(
    aliceDb.collection("phone_reports").doc("rep_bad").set({
      id: "rep_bad",
      authorId: ALICE_UID,
      authorAlias: "Alice",
      normalizedNumber: "+919876543210",
      countryName: "India",
      category: "OTP_SCAM",
      scamReport: true,
      rating: 1,
      comment: "Fake bank employee asking for OTP.",
      helpfulCount: 0,
      unhelpfulCount: 0,
      moderationStatus: "APPROVED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("phone_reports").doc("rep_bad2").set({
      authorId: ALICE_UID,
      authorAlias: "Alice",
      normalizedNumber: "+919876543210",
      countryName: "India",
      category: "OTP_SCAM",
      scamReport: true,
      rating: 1,
      comment: "Fake bank employee asking for OTP.",
      helpfulCount: 99,
      unhelpfulCount: 0,
      moderationStatus: "APPROVED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid create by Alice
  await assertSucceeds(
    aliceDb.collection("phone_reports").doc("rep_1").set({
      authorId: ALICE_UID,
      authorAlias: "Alice",
      normalizedNumber: "+919876543210",
      countryName: "India",
      category: "OTP_SCAM",
      scamReport: true,
      rating: 1,
      comment: "Caller claimed to be from a bank and asked for OTP.",
      helpfulCount: 0,
      unhelpfulCount: 0,
      moderationStatus: "APPROVED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query matching rule succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb
      .collection("phone_reports")
      .where("moderationStatus", "==", "APPROVED")
      .where("normalizedNumber", "==", "+919876543210")
      .get()
  );
  await assertFails(bobDb.collection("phone_reports").get());

  // Non-atomic vote increment without votes/{uid} doc fails
  await assertFails(
    bobDb.collection("phone_reports").doc("rep_1").update({
      helpfulCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Atomic batch vote by Bob succeeds
  const voteBatch = bobDb.batch();
  const voteTime = new Date(Date.now() - 1000);
  voteBatch.set(
    bobDb.collection("phone_reports").doc("rep_1").collection("votes").doc(BOB_UID),
    {
      voterId: BOB_UID,
      voteType: "HELPFUL",
      createdAt: voteTime,
    }
  );
  voteBatch.update(bobDb.collection("phone_reports").doc("rep_1"), {
    helpfulCount: 1,
    updatedAt: voteTime,
  });
  await assertSucceeds(voteBatch.commit());

  // Second vote by Bob fails (already voted)
  const dupBatch = bobDb.batch();
  const dupTime = new Date(Date.now() - 500);
  dupBatch.set(
    bobDb.collection("phone_reports").doc("rep_1").collection("votes").doc(BOB_UID),
    {
      voterId: BOB_UID,
      voteType: "HELPFUL",
      createdAt: dupTime,
    }
  );
  dupBatch.update(bobDb.collection("phone_reports").doc("rep_1"), {
    helpfulCount: 2,
    updatedAt: dupTime,
  });
  await assertFails(dupBatch.commit());

  // Bob cannot edit Alice's comment
  await assertFails(
    bobDb.collection("phone_reports").doc("rep_1").update({
      comment: "Tampered comment by another user!",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob can flag an approved report for moderation
  await assertSucceeds(
    bobDb.collection("phone_reports").doc("rep_1").update({
      moderationStatus: "FLAGGED",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});
