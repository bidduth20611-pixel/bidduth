/**
 * Firebase Google Auth + Firestore ক্লাউড সিঙ্ক মডিউল
 * অ্যান্ড্রয়েড "বাকীর খাতা" অ্যাপের একই Firestore স্কিমা (/users/{uid}/...) ব্যবহার করে,
 * যাতে একই Gmail আইডিতে মোবাইল ও Windows পিসির সব ডাটা সিঙ্ক থাকে।
 */

import { initializeApp, getApps, deleteApp } from '../node_modules/firebase/app/dist/index.esm.js';
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged
} from '../node_modules/firebase/auth/dist/index.esm.js';
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  writeBatch,
  serverTimestamp
} from '../node_modules/firebase/firestore/dist/index.esm.js';

let firebaseApp = null;
let auth = null;
let db = null;
let currentConfig = null;

export function isConfigReady(cfg) {
  return Boolean(
    cfg &&
      cfg.apiKey &&
      !String(cfg.apiKey).startsWith('YOUR_') &&
      cfg.projectId &&
      cfg.authDomain
  );
}

export async function initFirebaseCloud(cfg, onUserChanged) {
  currentConfig = cfg;
  if (!isConfigReady(cfg)) {
    return { ready: false };
  }

  for (const existing of getApps()) {
    await deleteApp(existing);
  }

  firebaseApp = initializeApp({
    apiKey: cfg.apiKey,
    authDomain: cfg.authDomain,
    projectId: cfg.projectId,
    storageBucket: cfg.storageBucket || `${cfg.projectId}.firebasestorage.app`,
    messagingSenderId: cfg.messagingSenderId || '',
    appId: cfg.appId || ''
  });

  auth = getAuth(firebaseApp);
  // অ্যান্ড্রয়েড অ্যাপের একই Named Firestore Database ব্যবহার করা হচ্ছে:
  db = cfg.firestoreDatabaseId
    ? getFirestore(firebaseApp, cfg.firestoreDatabaseId)
    : getFirestore(firebaseApp);

  if (typeof onUserChanged === 'function') {
    onAuthStateChanged(auth, (user) => {
      onUserChanged(
        user
          ? {
              uid: user.uid,
              displayName: user.displayName || '',
              email: user.email || '',
              photoURL: user.photoURL || ''
            }
          : null
      );
    });
  }

  return { ready: true };
}

export async function signInWithGoogleCloud() {
  if (!auth) {
    throw new Error('প্রথমে সেটিংস থেকে আপনার Firebase Web API Key কনফিগার করুন।');
  }
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: 'select_account' });
  const result = await signInWithPopup(auth, provider);
  const u = result.user;
  return {
    uid: u.uid,
    displayName: u.displayName || '',
    email: u.email || '',
    photoURL: u.photoURL || ''
  };
}

export async function signOutGoogleCloud() {
  if (auth) {
    await signOut(auth);
  }
}

export async function uploadAllToCloud(state) {
  if (!auth?.currentUser || !db) {
    throw new Error('ক্লাউড সিঙ্কের জন্য আগে Google / Gmail দিয়ে লগইন করুন।');
  }
  const uid = auth.currentUser.uid;
  const ops = [];

  // 1. Customers
  const custCol = collection(db, 'users', uid, 'customers');
  const existingCust = await getDocs(custCol);
  const targetCustIds = new Set(state.customers.map((c) => `c_${c.id}`));
  existingCust.forEach((d) => {
    if (!targetCustIds.has(d.id)) ops.push({ type: 'delete', ref: d.ref });
  });
  for (const c of state.customers) {
    ops.push({
      type: 'set',
      ref: doc(db, 'users', uid, 'customers', `c_${c.id}`),
      data: {
        localId: Number(c.id),
        name: String(c.name || 'কাস্টমার').slice(0, 120),
        phone: String(c.phone || '').slice(0, 40),
        createdAtMillis: Number(c.createdAt) || Date.now(),
        updatedAt: serverTimestamp()
      }
    });
  }

  // 2. Products
  const prodCol = collection(db, 'users', uid, 'products');
  const existingProd = await getDocs(prodCol);
  const targetProdIds = new Set(state.products.map((p) => `p_${p.id}`));
  existingProd.forEach((d) => {
    if (!targetProdIds.has(d.id)) ops.push({ type: 'delete', ref: d.ref });
  });
  for (const p of state.products) {
    ops.push({
      type: 'set',
      ref: doc(db, 'users', uid, 'products', `p_${p.id}`),
      data: {
        localId: Number(p.id),
        name: String(p.name || 'পণ্য').slice(0, 120),
        purchasePrice: Math.max(0, Number(p.purchasePrice) || 0),
        sellingPrice: Math.max(0, Number(p.sellingPrice) || 0),
        stockQuantity: Math.max(0, Number(p.stockQuantity) || 0),
        unit: String(p.unit || 'পিস').slice(0, 30),
        lowStockThreshold: Math.max(0, Number(p.lowStockThreshold) || 5),
        createdAtMillis: Number(p.createdAt) || Date.now(),
        updatedAt: serverTimestamp()
      }
    });
  }

  // 3. Transactions
  const txnCol = collection(db, 'users', uid, 'transactions');
  const existingTxn = await getDocs(txnCol);
  const targetTxnIds = new Set(state.transactions.map((t) => `t_${t.id}`));
  existingTxn.forEach((d) => {
    if (!targetTxnIds.has(d.id)) ops.push({ type: 'delete', ref: d.ref });
  });
  for (const t of state.transactions) {
    if (!(Number(t.amount) > 0) || !(Number(t.customerId) >= 1)) continue;
    const qty = Number(t.quantity) || 0;
    ops.push({
      type: 'set',
      ref: doc(db, 'users', uid, 'transactions', `t_${t.id}`),
      data: {
        localId: Number(t.id),
        customerLocalId: Number(t.customerId),
        type: t.type === 'PAYMENT' ? 'PAYMENT' : 'CREDIT',
        amount: Number(t.amount),
        dateMillis: Number(t.dateMillis) || Date.now(),
        note: String(t.note || '').slice(0, 300),
        productLocalId: Number(t.productId) || 0,
        productName: String(t.productName || '').slice(0, 120),
        quantity: qty,
        unitPrice: qty > 0 ? Number(t.amount) / qty : 0,
        profit: Number(t.profit) || 0,
        createdAtMillis: Number(t.createdAt) || Date.now(),
        updatedAt: serverTimestamp()
      }
    });
  }

  // 4. Cash Sales
  const cashCol = collection(db, 'users', uid, 'cash_sales');
  const existingCash = await getDocs(cashCol);
  const targetCashIds = new Set(state.cashSales.map((s) => `s_${s.id}`));
  existingCash.forEach((d) => {
    if (!targetCashIds.has(d.id)) ops.push({ type: 'delete', ref: d.ref });
  });
  for (const s of state.cashSales) {
    if (!(Number(s.totalAmount) > 0) || !(Number(s.quantity) > 0)) continue;
    ops.push({
      type: 'set',
      ref: doc(db, 'users', uid, 'cash_sales', `s_${s.id}`),
      data: {
        localId: Number(s.id),
        productLocalId: Number(s.productId) || 0,
        productName: String(s.productName || 'নগদ বিক্রি').slice(0, 120),
        quantity: Number(s.quantity),
        unit: String(s.unit || 'পিস').slice(0, 30),
        unitPurchasePrice: Math.max(0, Number(s.unitPurchasePrice) || 0),
        unitSellingPrice: Math.max(0, Number(s.unitSellingPrice) || 0),
        totalAmount: Number(s.totalAmount),
        profit: Number(s.profit) || 0,
        customerName: String(s.customerName || '').slice(0, 120),
        customerPhone: String(s.customerPhone || '').slice(0, 40),
        dateMillis: Number(s.dateMillis) || Date.now(),
        note: String(s.note || '').slice(0, 300),
        createdAtMillis: Number(s.createdAt) || Date.now(),
        updatedAt: serverTimestamp()
      }
    });
  }

  // 5. Shop Profile Metadata
  ops.push({
    type: 'set',
    ref: doc(db, 'users', uid, 'meta', 'shop_profile'),
    data: {
      shopName: String(state.shopProfile.shopName || 'বাকীর খাতা').slice(0, 120),
      ownerName: String(state.shopProfile.ownerName || '').slice(0, 120),
      phone: String(state.shopProfile.phone || '').slice(0, 40),
      address: String(state.shopProfile.address || '').slice(0, 250),
      autoBackupEnabled: true,
      customerCount: state.customers.length,
      transactionCount: state.transactions.length,
      productCount: state.products.length,
      cashSaleCount: state.cashSales.length,
      lastBackupAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    }
  });

  // Commit in safe batches of 400
  for (let i = 0; i < ops.length; i += 400) {
    const batch = writeBatch(db);
    for (const op of ops.slice(i, i + 400)) {
      if (op.type === 'set') batch.set(op.ref, op.data);
      else batch.delete(op.ref);
    }
    await batch.commit();
  }

  return { syncedAt: Date.now(), count: ops.length };
}

export async function downloadAllFromCloud() {
  if (!auth?.currentUser || !db) {
    throw new Error('আগে Google / Gmail দিয়ে লগইন করুন।');
  }
  const uid = auth.currentUser.uid;
  const [profileSnap, custSnaps, prodSnaps, txnSnaps, cashSnaps] = await Promise.all([
    getDoc(doc(db, 'users', uid, 'meta', 'shop_profile')),
    getDocs(collection(db, 'users', uid, 'customers')),
    getDocs(collection(db, 'users', uid, 'products')),
    getDocs(collection(db, 'users', uid, 'transactions')),
    getDocs(collection(db, 'users', uid, 'cash_sales'))
  ]);

  if (!profileSnap.exists() && custSnaps.empty && prodSnaps.empty && txnSnaps.empty && cashSnaps.empty) {
    return null;
  }

  const customers = [];
  custSnaps.forEach((d) => {
    const v = d.data();
    if (v.localId >= 1 && v.name) {
      customers.push({
        id: Number(v.localId),
        name: v.name,
        phone: v.phone || '',
        address: v.address || '',
        createdAt: Number(v.createdAtMillis) || Date.now()
      });
    }
  });

  const products = [];
  prodSnaps.forEach((d) => {
    const v = d.data();
    if (v.localId >= 1 && v.name) {
      products.push({
        id: Number(v.localId),
        name: v.name,
        purchasePrice: Number(v.purchasePrice) || 0,
        sellingPrice: Number(v.sellingPrice) || 0,
        stockQuantity: Number(v.stockQuantity) || 0,
        unit: v.unit || 'পিস',
        lowStockThreshold: Number(v.lowStockThreshold) || 5,
        createdAt: Number(v.createdAtMillis) || Date.now()
      });
    }
  });

  const unitMap = new Map(products.map((p) => [p.id, p.unit]));

  const transactions = [];
  txnSnaps.forEach((d) => {
    const v = d.data();
    if (v.localId >= 1 && v.customerLocalId >= 1 && v.amount > 0) {
      const pid = Number(v.productLocalId) || null;
      transactions.push({
        id: Number(v.localId),
        customerId: Number(v.customerLocalId),
        type: v.type === 'PAYMENT' ? 'PAYMENT' : 'CREDIT',
        amount: Number(v.amount),
        dateMillis: Number(v.dateMillis) || Date.now(),
        note: v.note || '',
        productId: pid,
        productName: v.productName || null,
        quantity: Number(v.quantity) > 0 ? Number(v.quantity) : null,
        unit: pid ? unitMap.get(pid) || null : null,
        profit: Number(v.profit) || 0,
        createdAt: Number(v.createdAtMillis) || Date.now()
      });
    }
  });

  const cashSales = [];
  cashSnaps.forEach((d) => {
    const v = d.data();
    if (v.localId >= 1 && v.totalAmount > 0 && v.quantity > 0) {
      cashSales.push({
        id: Number(v.localId),
        productId: Number(v.productLocalId) || null,
        productName: v.productName || 'নগদ বিক্রি',
        quantity: Number(v.quantity),
        unit: v.unit || 'পিস',
        unitPurchasePrice: Number(v.unitPurchasePrice) || 0,
        unitSellingPrice: Number(v.unitSellingPrice) || 0,
        totalAmount: Number(v.totalAmount),
        profit: Number(v.profit) || 0,
        customerName: v.customerName || '',
        customerPhone: v.customerPhone || '',
        dateMillis: Number(v.dateMillis) || Date.now(),
        note: v.note || '',
        createdAt: Number(v.createdAtMillis) || Date.now()
      });
    }
  });

  const pData = profileSnap.exists() ? profileSnap.data() : {};

  return {
    shopProfile: {
      shopName: pData.shopName || 'বাকীর খাতা',
      ownerName: pData.ownerName || '',
      phone: pData.phone || '',
      address: pData.address || ''
    },
    customers: customers.sort((a, b) => a.id - b.id),
    products: products.sort((a, b) => a.id - b.id),
    transactions: transactions.sort((a, b) => a.id - b.id),
    cashSales: cashSales.sort((a, b) => a.id - b.id)
  };
}
