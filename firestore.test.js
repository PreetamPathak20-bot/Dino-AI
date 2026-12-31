const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_123";
const BOB = "bob_456";
const CHARLIE = "charlie_789";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles or rooms", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("studyRooms").get());
  await assertFails(db.collection("roomInvites").doc("DINO7X").get());
});

test("Owner can create and update private profile and notes; other user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      classLevel: "Class 10 CBSE",
      explanationMode: "STANDARD",
      subjects: ["Mathematics", "Science"],
      learningGoals: "Master physics",
      dailyGoalMinutes: 30,
      darkTheme: true,
      remindersEnabled: false,
      currentStreak: 0,
      longestStreak: 0,
      lastActiveDate: "",
      studyDates: [],
      totalSessions: 0,
      totalStudyMinutes: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read denied
  await assertFails(bobDb.collection("users").doc(ALICE).get());

  // Note CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("notes").doc("note_1").set({
      userId: ALICE,
      title: "Ohm's Law",
      subject: "Physics",
      chapter: "Electricity",
      content: "V = I * R at constant temperature.",
      summary: "Relates voltage, current, and resistance.",
      formulas: "V = IR",
      flashcardsJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("notes").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("notes").get()
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("notes").doc("note_2").set({
      userId: ALICE,
      title: "Bad ts",
      subject: "Physics",
      content: "Invalid future time",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Collaborative Study Rooms: create, invite lookup, peer join, share note, group quiz", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const past = new Date(Date.now() - 5000);

  // Alice creates room + invite code
  await assertSucceeds(
    aliceDb.collection("studyRooms").doc("room_1").set({
      ownerId: ALICE,
      ownerName: "Alice",
      name: "CBSE Physics Squad",
      subject: "Physics",
      classLevel: "Class 10 CBSE",
      inviteCode: "DINO7X",
      description: "Weekly electricity revision",
      memberUids: [ALICE],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("roomInvites").doc("DINO7X").set({
      roomId: "room_1",
      ownerId: ALICE,
      roomName: "CBSE Physics Squad",
      subject: "Physics",
      createdAt: past,
    })
  );

  // Cannot scrape roomInvites list
  await assertFails(bobDb.collection("roomInvites").get());
  // Bob can look up exact invite code
  await assertSucceeds(bobDb.collection("roomInvites").doc("DINO7X").get());

  // Unfiltered room list rejected; filtered list succeeds
  await assertFails(aliceDb.collection("studyRooms").get());
  await assertSucceeds(
    aliceDb.collection("studyRooms").where("memberUids", "array-contains", ALICE).get()
  );

  // Bob joins room by adding himself only
  await assertSucceeds(
    bobDb.collection("studyRooms").doc("room_1").update({
      memberUids: [ALICE, BOB],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Charlie (non-member) cannot read room
  await assertFails(charlieDb.collection("studyRooms").doc("room_1").get());

  // Alice shares a note in the room
  await assertSucceeds(
    aliceDb.collection("studyRooms").doc("room_1").collection("sharedItems").doc("item_1").set({
      roomId: "room_1",
      ownerId: ALICE,
      authorName: "Alice",
      memberUids: [ALICE, BOB],
      itemType: "NOTE",
      title: "Ohm's Law Notes",
      body: "V = I * R",
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("studyRooms").doc("room_1").collection("sharedItems")
      .where("memberUids", "array-contains", BOB).get()
  );
  await assertFails(
    charlieDb.collection("studyRooms").doc("room_1").collection("sharedItems")
      .where("memberUids", "array-contains", CHARLIE).get()
  );

  // Group quiz & submission
  await assertSucceeds(
    aliceDb.collection("studyRooms").doc("room_1").collection("groupQuizzes").doc("quiz_1").set({
      roomId: "room_1",
      ownerId: ALICE,
      authorName: "Alice",
      memberUids: [ALICE, BOB],
      title: "Electricity Test",
      subject: "Physics",
      questionsJson: "[]",
      questionCount: 5,
      status: "OPEN",
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("studyRooms").doc("room_1")
      .collection("groupQuizzes").doc("quiz_1")
      .collection("submissions").doc(BOB).set({
        userId: BOB,
        displayName: "Bob",
        memberUids: [ALICE, BOB],
        score: 4,
        totalQuestions: 5,
        createdAt: past,
      })
  );
});
