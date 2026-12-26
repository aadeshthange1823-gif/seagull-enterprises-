const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner_uid";
const ADMIN_EMAIL = "aadeshthange1823@gmail.com";
const EMP_UID = "emp_1_uid";
const EMP_EMAIL = "emp1@seagull.test";
const OTHER_UID = "other_user_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const past = () => new Date(Date.now() - 2000);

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

async function seedAdminAndEmployee() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("company_config").doc("main").set({
      companyName: "SEAGULL ENTERPRISES PRIVATE FINANCE",
      publicName: "SANTOSH . S. HARCHANDE",
      contactPhone: "9867365562",
      ownerUid: ADMIN_UID,
      ownerEmail: ADMIN_EMAIL,
      setupCompleted: true,
      preferredLanguage: "BOTH",
      createdAt: past(),
      updatedAt: past(),
    });
    await db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      staffId: "admin_owner_1",
      email: ADMIN_EMAIL,
      displayName: "Santosh Harchande",
      adminSlot: "ADMIN_1",
      active: true,
      createdAt: past(),
      updatedAt: past(),
    });
    await db.collection("staff").doc("emp_1").set({
      username: "emp1",
      fullName: "Field Executive 1",
      role: "EMPLOYEE",
      googleEmail: EMP_EMAIL,
      authUid: EMP_UID,
      mobile: "9800000001",
      designation: "Field Marketing",
      fieldMarketing: true,
      active: true,
      canGenerateAgreement: false,
      canEditOwnVisit: false,
      canViewAllCustomers: false,
      passwordHash: "hash123",
      passwordSalt: "salt123",
      createdByUid: ADMIN_UID,
      createdAt: past(),
      updatedAt: past(),
    });
    await db.collection("active_staff").doc(EMP_UID).set({
      uid: EMP_UID,
      staffId: "emp_1",
      email: EMP_EMAIL,
      displayName: "Field Executive 1",
      active: true,
      fieldMarketing: true,
      canGenerateAgreement: false,
      canEditOwnVisit: false,
      canViewAllCustomers: false,
      createdAt: past(),
      updatedAt: past(),
    });
  });
}

test("Unauthenticated users cannot read or write company records", async () => {
  await seedAdminAndEmployee();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("customers").get());
  await assertFails(unauth.collection("marketing_visits").get());
  await assertFails(unauth.collection("payments").get());
  await assertFails(unauth.collection("audit_logs").get());
});

test("Admin can create customer, edit master agreement draft, and read audit logs", async () => {
  await seedAdminAndEmployee();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(adminDb.collection("customers").doc("cust_1").set({
    fullName: "Ramesh Patil",
    mobile: "9876543210",
    address: "Pune Main Road",
    vehicleNumber: "MH12AB1234",
    vehicleDetails: "Honda Activa",
    financeCategory: "VEHICLE_MORTGAGE",
    notes: "Initial record",
    createdByUid: ADMIN_UID,
    createdByName: "Santosh Harchande",
    createdAt: past(),
    updatedAt: past(),
  }));

  await assertSucceeds(adminDb.collection("agreement_drafts").doc("master").set({
    title: "Master Security Agreement Draft",
    bodyText: "Agreement for {CUSTOMER_NAME}, Mobile {MOBILE}, Date {AGREEMENT_DATE}, Vehicle {VEHICLE_NUMBER}.",
    updatedByUid: ADMIN_UID,
    updatedByName: "Santosh Harchande",
    createdAt: past(),
    updatedAt: past(),
  }));

  await assertSucceeds(adminDb.collection("audit_logs").get());
});

test("Employee can mark IN once, mark OUT once, and cannot read another user's records", async () => {
  await seedAdminAndEmployee();
  const empDb = testEnv.authenticatedContext(EMP_UID, { email: EMP_EMAIL, email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID, { email: "stranger@test.com", email_verified: true }).firestore();

  // Employee IN
  await assertSucceeds(empDb.collection("attendance").doc(`${EMP_UID}_2026-12-25`).set({
    employeeUid: EMP_UID,
    employeeStaffId: "emp_1",
    employeeName: "Field Executive 1",
    employeeRole: "EMPLOYEE",
    dateKey: "2026-12-25",
    inTimeMillis: 100000,
    outTimeMillis: 0,
    inTimeLabel: "09:30 AM",
    outTimeLabel: "",
    status: "IN",
    lateArrival: false,
    workingDurationMinutes: 0,
    createdAt: past(),
    updatedAt: past(),
  }));

  // Employee OUT (valid single transition)
  await assertSucceeds(empDb.collection("attendance").doc(`${EMP_UID}_2026-12-25`).update({
    outTimeMillis: 500000,
    outTimeLabel: "06:15 PM",
    status: "OUT",
    workingDurationMinutes: 525,
    updatedAt: past(),
  }));

  // Employee cannot overwrite OUT again
  await assertFails(empDb.collection("attendance").doc(`${EMP_UID}_2026-12-25`).update({
    outTimeMillis: 600000,
    outTimeLabel: "08:00 PM",
    status: "OUT",
    workingDurationMinutes: 600,
    updatedAt: past(),
  }));

  // Stranger denied everything
  await assertFails(otherDb.collection("attendance").where("employeeUid", "==", EMP_UID).get());
  await assertFails(otherDb.collection("agreement_drafts").doc("master").get());
});

test("Employee cannot edit master draft or verify payments or read unfiltered lists", async () => {
  await seedAdminAndEmployee();
  const empDb = testEnv.authenticatedContext(EMP_UID, { email: EMP_EMAIL, email_verified: true }).firestore();

  // Cannot edit master agreement draft
  await assertFails(empDb.collection("agreement_drafts").doc("master").set({
    title: "Tampered",
    bodyText: "Hacked",
    updatedByUid: EMP_UID,
    updatedByName: "Emp",
    createdAt: past(),
    updatedAt: past(),
  }));

  // Can submit PENDING payment, cannot submit VERIFIED payment directly
  await assertSucceeds(empDb.collection("payments").doc("pay_1").set({
    receiptNumber: "RCP-001",
    customerId: "cust_1",
    customerName: "Ramesh Patil",
    mobile: "9876543210",
    amountReceived: 5000,
    paymentDate: "2026-12-25",
    paymentMode: "UPI",
    referenceNumber: "UTR123",
    notes: "Direct payment",
    verificationStatus: "PENDING",
    verifiedByUid: "",
    verifiedByName: "",
    createdByUid: EMP_UID,
    createdByName: "Field Executive 1",
    createdAt: past(),
    updatedAt: past(),
  }));

  await assertFails(empDb.collection("payments").doc("pay_2").set({
    receiptNumber: "RCP-002",
    customerId: "cust_1",
    customerName: "Ramesh Patil",
    mobile: "9876543210",
    amountReceived: 5000,
    paymentDate: "2026-12-25",
    paymentMode: "CASH",
    referenceNumber: "",
    notes: "",
    verificationStatus: "VERIFIED",
    verifiedByUid: EMP_UID,
    verifiedByName: "Field Executive 1",
    createdByUid: EMP_UID,
    createdByName: "Field Executive 1",
    createdAt: past(),
    updatedAt: past(),
  }));

  // Filtered own query works; unfiltered fails
  await assertSucceeds(empDb.collection("payments").where("createdByUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("payments").get());

  // Audit logs unreadable & undeletable by employee
  await assertFails(empDb.collection("audit_logs").get());
});

test("Marketing visit creation works for field employee and rejects tampered future timestamps", async () => {
  await seedAdminAndEmployee();
  const empDb = testEnv.authenticatedContext(EMP_UID, { email: EMP_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(empDb.collection("marketing_visits").doc("visit_1").set({
    employeeUid: EMP_UID,
    employeeStaffId: "emp_1",
    employeeName: "Field Executive 1",
    shopName: "Shree Motors",
    ownerName: "Vikram",
    mobile: "9811111111",
    mobileConsent: true,
    area: "Kothrud",
    address: "Near Depot",
    visitDate: "2026-12-25",
    visitTimeLabel: "11:15 AM",
    purpose: "Introduction",
    discussionNotes: "Positive response",
    followUpRequired: true,
    followUpDate: "2026-12-30",
    hasPhoto: false,
    optionalLocationText: "",
    createdAt: past(),
    updatedAt: past(),
  }));

  // Reject future timestamp
  await assertFails(empDb.collection("marketing_visits").doc("visit_bad").set({
    employeeUid: EMP_UID,
    employeeStaffId: "emp_1",
    employeeName: "Field Executive 1",
    shopName: "Bad Shop",
    area: "Area",
    address: "Addr",
    visitDate: "2026-12-25",
    visitTimeLabel: "11:15 AM",
    purpose: "Test",
    discussionNotes: "",
    followUpRequired: false,
    hasPhoto: false,
    mobileConsent: false,
    createdAt: new Date(Date.now() + 60000),
    updatedAt: past(),
  }));
});
