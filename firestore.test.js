const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin_123";
const BOB_UID = "bob_other_456";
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any SGV Mandir collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("members").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("yajmans").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("attendance").get());
});

test("Owner can create, update, and list member overrides with valid Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const memberRef = aliceDb.collection("users").doc(ALICE_UID).collection("members").doc("RM-101");

  await assertSucceeds(
    memberRef.set({
      userId: ALICE_UID,
      rmId: "101",
      memberName: "પટેલ રમેશભાઇ",
      mobile: "9825498337",
      city: "સુરત",
      birthDate: "10/05/1985",
      gender: "પુરૂષ",
      addressLine: "વરાછા રોડ",
      village: "વરાછા",
      taluka: "સુરત શહેર",
      district: "સુરત",
      state: "ગુજરાત",
      country: "ભારત",
      area: "સુરત",
      pincode: "395006",
      education: "B.Tech",
      occupation: "બિઝનેસ",
      vanthaliAlumni: "હા",
      satsangi: "હા",
      photoPath: "",
      source: "APP",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    memberRef.update({
      addressLine: "કતારગામ, સુરત",
      gender: "સ્ત્રી",
      satsangi: "ના",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid gender enum on Member
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("members").doc("RM-104").set({
      userId: ALICE_UID,
      rmId: "104",
      memberName: "Bad Gender",
      mobile: "9876543210",
      city: "જુનાગઢ",
      gender: "UNKNOWN",
      source: "APP",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid satsangi enum on Member
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("members").doc("RM-105").set({
      userId: ALICE_UID,
      rmId: "105",
      memberName: "Bad Satsangi",
      mobile: "9876543210",
      city: "જુનાગઢ",
      satsangi: "MAYBE",
      source: "APP",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("members").get()
  );

  // Reject ghost field / @DocumentId 'id'
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("members").doc("RM-102").set({
      id: "RM-102",
      userId: ALICE_UID,
      rmId: "102",
      memberName: "Extra ID",
      mobile: "9876543210",
      city: "જુનાગઢ",
      source: "APP",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("members").doc("RM-103").set({
      userId: ALICE_UID,
      rmId: "103",
      memberName: "Future TS",
      mobile: "9876543210",
      city: "જુનાગઢ",
      source: "APP",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's Mandir records", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).collection("yajmans").doc("yj_1").set({
      userId: ALICE_UID,
      rmId: "2",
      memberName: "મારડીયા અતુલભાઇ",
      mobile: "8275251296",
      utsavName: "પ્રાણ પ્રતિષ્ઠા ઉત્સવ",
      sevaType: "મહાપ્રસાદ યજમાન",
      pledgedAmount: 11000,
      paidAmount: 5000,
      paymentStatus: "PARTIAL",
      paymentMode: "UPI",
      receiptNumber: "SGV-2026-001",
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("yajmans").doc("yj_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("yajmans").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("yajmans").doc("yj_1").update({ paidAmount: 0 })
  );
});

test("Owner can manage family, niymo consent, sevak, yajman, attendance, settings & editors", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Family member (all form fields including memberRmId & satsangi)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("familyMembers").doc("fam_1").set({
      userId: ALICE_UID,
      rmId: "2",
      memberRmId: "101",
      headMemberName: "મારડીયા અતુલભાઇ",
      name: "મારડીયા પ્રિયાબેન",
      photoPath: "content://media/picker/0/com.android.providers.media.photopicker/media/101",
      relation: "પત્ની",
      birthDate: "15/08/1991",
      mobile: "8275251296",
      age: 35,
      gender: "સ્ત્રી",
      education: "B.Com",
      occupation: "ગૃહિણી",
      educationOrWork: "B.Com / ગૃહિણી",
      city: "Nashik",
      vanthaliAlumni: "ના",
      satsangi: "હા",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("familyMembers").doc("fam_1").update({
      memberRmId: "101",
      education: "M.Com",
      occupation: "શિક્ષિકા",
      city: "જુનાગઢ",
      vanthaliAlumni: "હા",
      satsangi: "ના",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("familyMembers").doc("fam_bad").set({
      userId: ALICE_UID,
      rmId: "2",
      headMemberName: "મારડીયા અતુલભાઇ",
      name: "Bad Alumni",
      relation: "પુત્ર",
      mobile: "8275251296",
      age: 20,
      vanthaliAlumni: "MAYBE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Niymo consent: must have accepted == true
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("niymoConsents").doc("nc_2").set({
      userId: ALICE_UID,
      rmId: "2",
      memberName: "મારડીયા અતુલભાઇ",
      mobile: "8275251296",
      city: "Nashik",
      niymoVersion: "v1",
      accepted: true,
      confirmationCode: "NM-2026-0002",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("niymoConsents").doc("nc_bad").set({
      userId: ALICE_UID,
      rmId: "3",
      memberName: "જમરીયા રાજુભાઇ",
      mobile: "9324241648",
      niymoVersion: "v1",
      accepted: false,
      confirmationCode: "NM-2026-0003",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Sevak & Attendance
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sevaks").doc("sv_1").set({
      userId: ALICE_UID,
      rmId: "2",
      memberName: "મારડીયા અતુલભાઇ",
      mobile: "8275251296",
      city: "Nashik",
      utsavName: "વાર્ષિક ઉત્સવ 2026",
      department: "પ્રસાદ વિભાગ",
      shift: "સવાર (6:00 - 12:00)",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("at_1").set({
      userId: ALICE_UID,
      rmId: "2",
      memberName: "મારડીયા અતુલભાઇ",
      mobile: "8275251296",
      city: "Nashik",
      eventName: "રવિસભા",
      date: "2026-12-31",
      presentTime: "09:15 AM",
      dressCodeWorn: true,
      smsNotified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Settings
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("main").set({
      userId: ALICE_UID,
      mandirName: "SGV Mandir",
      activeUtsavName: "નૂતન મંદિર ઉત્સવ 2026",
      googleSheetUrl: "",
      googleSheetWebhookUrl: "https://script.google.com/macros/s/demo/exec",
      autoSheetSyncEnabled: true,
      lastSheetSyncAt: "",
      lastSheetSyncCount: 0,
      lastSheetPushAt: "2026-12-31 09:00",
      lastSheetPushStatus: "OK",
      upiId: "sgvmandir@upi",
      upiPayeeName: "SGV Mandir Trust",
      niymoRulesText: "મંદિરના નિયમો",
      niymoSmsTemplate: "જય શ્રી સ્વામિનારાયણ {name}, આપે લીધેલા નિયમો:\n{rules}",
      niymoReminderFrequency: "દર અઠવાડિયે",
      attendanceSmsTemplate: "જય શ્રી સ્વામિનારાયણ {name}, {event} માં હાજરી નોંધાઈ!",
      yajmanUtsavName: "પ્રાણ પ્રતિષ્ઠા મહોત્સવ 2026",
      yajmanAcceptSmsTemplate: "જય શ્રી સ્વામિનારાયણ {name}, આપે {seva} સ્વીકારી તે બદલ આભાર!",
      yajmanReminderSmsTemplate: "જય શ્રી સ્વામિનારાયણ {name}, {seva} માં ₹{balance} બાકી છે.",
      latestVersionCode: 2,
      latestVersionName: "1.1",
      updateApkUrl: "https://example.com/SGV_Mandir_v1.1.apk",
      updateNotes: "કેમેરા રોટેશન અને ફોટો કેપ્ચર સુધારા",
      forceUpdate: false,
      editorPin: "1234",
      editorModeActive: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("main").update({
      latestVersionCode: 3,
      latestVersionName: "1.2",
      forceUpdate: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("main").update({
      latestVersionCode: -5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Attendance Event catalog (Admin-managed Sabha/Utsav names)
  const evRef = aliceDb.collection("users").doc(ALICE_UID).collection("attendanceEvents").doc("ev_1");
  await assertSucceeds(
    evRef.set({
      userId: ALICE_UID,
      name: "રવિસભા",
      isDefault: true,
      active: true,
      notes: "દર રવિવારે સાંજે",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    evRef.update({
      name: "રવિસભા - નૂતન મંદિર",
      isDefault: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendanceEvents").doc("ev_bad").set({
      userId: ALICE_UID,
      name: "Bad",
      isDefault: "true",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Yajman Seva Types catalog (Admin-managed)
  const ysRef = aliceDb.collection("users").doc(ALICE_UID).collection("yajmanSevaTypes").doc("ys_1");
  await assertSucceeds(
    ysRef.set({
      userId: ALICE_UID,
      name: "મહાપ્રસાદ યજમાન",
      defaultAmount: 11000,
      active: true,
      notes: "સવારનો પ્રસાદ",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ysRef.update({
      defaultAmount: 15000,
      active: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("yajmanSevaTypes").doc("ys_bad").set({
      userId: ALICE_UID,
      name: "Bad Amount",
      defaultAmount: -500,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Yajman Utsav catalog (Admin-managed Utsav names with default flag)
  const yuRef = aliceDb.collection("users").doc(ALICE_UID).collection("yajmanUtsavs").doc("yu_1");
  await assertSucceeds(
    yuRef.set({
      userId: ALICE_UID,
      name: "પ્રાણ પ્રતિષ્ઠા મહોત્સવ 2026",
      isDefault: true,
      active: true,
      notes: "મુખ્ય ઉત્સવ",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    yuRef.update({
      isDefault: false,
      name: "વાર્ષિક પાટોત્સવ",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("yajmanUtsavs").doc("yu_bad").set({
      userId: ALICE_UID,
      name: "Bad Default",
      isDefault: "yes",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Niymo Catalog (Admin-managed Bhajan/Bhakti rules)
  const catRef = aliceDb.collection("users").doc(ALICE_UID).collection("niymoCatalog").doc("cat_1");
  await assertSucceeds(
    catRef.set({
      userId: ALICE_UID,
      title: "દૈનિક માળા જાપ",
      category: "ભજન",
      description: "સ્વામિનારાયણ મહામંત્રની માળા",
      defaultTarget: "દરરોજ ૫ માળા",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    catRef.update({
      defaultTarget: "દરરોજ ૧૧ માળા",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Member Niymo (Assigned rule + completion + reminder)
  const mnRef = aliceDb.collection("users").doc(ALICE_UID).collection("memberNiymos").doc("mn_1");
  await assertSucceeds(
    mnRef.set({
      userId: ALICE_UID,
      rmId: "2",
      memberName: "મારડીયા અતુલભાઇ",
      mobile: "8275251296",
      city: "Nashik",
      catalogId: "cat_1",
      ruleTitle: "દૈનિક માળા જાપ",
      category: "ભજન",
      targetNote: "દરરોજ ૫ માળા",
      startDate: "2026-12-31",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mnRef.update({
      completed: true,
      completedDate: "2027-01-15",
      lastReminderSentAt: "2027-01-07",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject invalid completed type
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memberNiymos").doc("mn_bad").set({
      userId: ALICE_UID,
      rmId: "2",
      memberName: "Test",
      mobile: "8275251296",
      ruleTitle: "Bad",
      category: "ભજન",
      startDate: "2026-12-31",
      completed: "yes",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Role escalation prevention: non-admin cannot self-assign ADMIN role", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 5000);

  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      role: "ADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      role: "EDITOR",
      createdAt: now,
      updatedAt: now,
    })
  );
});
