const { readFileSync } = require("node:fs");
const { describe, it, before, after, beforeEach } = require("node:test");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const {
  doc,
  setDoc,
  getDoc,
  getDocs,
  deleteDoc,
  collection,
  serverTimestamp,
  Timestamp,
} = require("@firebase/firestore");

const PROJECT_ID = "bakir-khata-rules-test";
const DB_ID = "ai-studio-android-9b2c8268-602b-45d9-8de3-2b8ec96274af";

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules: readFileSync("firestore.rules", "utf8"),
    },
  });
});

after(async () => {
  await testEnv?.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

const getDb = (uid) => {
  const ctx = uid
    ? testEnv.authenticatedContext(uid)
    : testEnv.unauthenticatedContext();
  return ctx.firestore(DB_ID);
};

describe("Bakir Khata Firestore Security Rules", () => {
  it("denies all unauthenticated reads and writes", async () => {
    const db = getDb(null);
    await assertFails(getDoc(doc(db, "users/alice/meta/shop_profile")));
    await assertFails(getDocs(collection(db, "users/alice/customers")));
    await assertFails(
      setDoc(doc(db, "users/alice/customers/c_1"), {
        localId: 1,
        name: "করিম",
        phone: "01711000000",
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );
  });

  it("allows owner to read/write valid shop_profile and denies cross-user access", async () => {
    const aliceDb = getDb("alice");
    const bobDb = getDb("bob");
    const profileRefAlice = doc(aliceDb, "users/alice/meta/shop_profile");
    const profileRefBob = doc(bobDb, "users/alice/meta/shop_profile");

    const validProfile = {
      shopName: "স্বপ্ন কম্পিউটার এন্ড ফটোকপি",
      ownerName: "রহিম উদ্দিন",
      phone: "01711223344",
      address: "মিরপুর-১০, ঢাকা",
      autoBackupEnabled: true,
      customerCount: 5,
      transactionCount: 10,
      productCount: 6,
      cashSaleCount: 2,
      lastBackupAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };

    await assertSucceeds(setDoc(profileRefAlice, validProfile));
    await assertSucceeds(getDoc(profileRefAlice));
    await assertFails(getDoc(profileRefBob));
    await assertFails(setDoc(profileRefBob, validProfile));

    // Reject unknown extra field
    await assertFails(
      setDoc(profileRefAlice, { ...validProfile, hacked: true })
    );

    // Reject oversized shopName (> 120 chars)
    await assertFails(
      setDoc(profileRefAlice, { ...validProfile, shopName: "ক".repeat(121) })
    );

    // Reject future timestamp
    await assertFails(
      setDoc(profileRefAlice, {
        ...validProfile,
        updatedAt: Timestamp.fromMillis(Date.now() + 86400000),
      })
    );
  });

  it("validates customers, products, transactions, and cash_sales collections", async () => {
    const aliceDb = getDb("alice");
    const bobDb = getDb("bob");

    // Customer
    await assertSucceeds(
      setDoc(doc(aliceDb, "users/alice/customers/c_1"), {
        localId: 1,
        name: "মোঃ করিম",
        phone: "01711223344",
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(getDocs(collection(aliceDb, "users/alice/customers")));
    await assertFails(getDocs(collection(bobDb, "users/alice/customers")));
    await assertFails(
      setDoc(doc(aliceDb, "users/alice/customers/c_2"), {
        localId: 2,
        name: "",
        phone: "017",
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );

    // Product
    await assertSucceeds(
      setDoc(doc(aliceDb, "users/alice/products/p_1"), {
        localId: 1,
        name: "মিনিকেট চাল",
        purchasePrice: 68.0,
        sellingPrice: 75.0,
        stockQuantity: 45.0,
        unit: "কেজি",
        lowStockThreshold: 10.0,
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );
    await assertFails(
      setDoc(doc(aliceDb, "users/alice/products/p_2"), {
        localId: 2,
        name: "তেল",
        purchasePrice: -10,
        sellingPrice: 180,
        stockQuantity: 5,
        unit: "লিটার",
        lowStockThreshold: 2,
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );

    // Transaction
    await assertSucceeds(
      setDoc(doc(aliceDb, "users/alice/transactions/t_1"), {
        localId: 1,
        customerLocalId: 1,
        type: "CREDIT",
        amount: 375.0,
        dateMillis: 1700000000000,
        note: "৫ কেজি চাল",
        productLocalId: 1,
        productName: "মিনিকেট চাল",
        quantity: 5.0,
        unitPrice: 75.0,
        profit: 35.0,
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );
    await assertFails(
      setDoc(doc(aliceDb, "users/alice/transactions/t_2"), {
        localId: 2,
        customerLocalId: 1,
        type: "INVALID_TYPE",
        amount: 100.0,
        dateMillis: 1700000000000,
        note: "",
        productLocalId: 0,
        productName: "",
        quantity: 0.0,
        unitPrice: 0.0,
        profit: 0.0,
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );

    // Cash Sale
    await assertSucceeds(
      setDoc(doc(aliceDb, "users/alice/cash_sales/s_1"), {
        localId: 1,
        productLocalId: 1,
        productName: "মিনিকেট চাল",
        quantity: 2.0,
        unit: "কেজি",
        unitPurchasePrice: 68.0,
        unitSellingPrice: 75.0,
        totalAmount: 150.0,
        profit: 14.0,
        customerName: "নগদ ক্রেতা",
        customerPhone: "01811223344",
        dateMillis: 1700000000000,
        note: "নগদ বিক্রি",
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(getDocs(collection(aliceDb, "users/alice/cash_sales")));
    await assertFails(deleteDoc(doc(bobDb, "users/alice/cash_sales/s_1")));
    await assertSucceeds(deleteDoc(doc(aliceDb, "users/alice/cash_sales/s_1")));

    // Reject zero/negative quantity or totalAmount on CashSale
    await assertFails(
      setDoc(doc(aliceDb, "users/alice/cash_sales/s_2"), {
        localId: 2,
        productLocalId: 0,
        productName: "চিনি",
        quantity: 0.0,
        unit: "কেজি",
        unitPurchasePrice: 120.0,
        unitSellingPrice: 135.0,
        totalAmount: 135.0,
        profit: 15.0,
        customerName: "",
        customerPhone: "",
        dateMillis: 1700000000000,
        note: "",
        createdAtMillis: 1700000000000,
        updatedAt: serverTimestamp(),
      })
    );

    // Default deny unknown collection
    await assertFails(
      setDoc(doc(aliceDb, "users/alice/unknown/u_1"), { foo: "bar" })
    );
  });
});
