/**
 * প্রথমবার ওপেন করলে নমুনা বাংলাদেশি ডাটা তৈরি করে দেয় (দোকানের হিসাব সহজে বোঝার জন্য)
 */
export function createInitialSeedData() {
  const now = Date.now();
  const day = 24 * 60 * 60 * 1000;

  return {
    schemaVersion: 4,
    shopProfile: {
      shopName: 'স্বপ্ন কম্পিউটার এন্ড ফটোকপি',
      ownerName: 'মোঃ আব্দুর রহিম',
      phone: '01711-000000',
      address: 'স্টেশন রোড, সদর বাজার',
      printMode: 'a4'
    },
    customers: [
      { id: 1, name: 'মোঃ কামাল হোসেন', phone: '01712345678', address: 'বাজার পাড়া', createdAt: now - 10 * day },
      { id: 2, name: 'হাজী আব্দুল করিম', phone: '01819223344', address: 'কলেজ রোড', createdAt: now - 9 * day },
      { id: 3, name: 'মোঃ সাইফুল ইসলাম', phone: '01911556677', address: 'উত্তরপাড়া', createdAt: now - 7 * day },
      { id: 4, name: 'রফিকুল ইসলাম', phone: '01678901234', address: 'চৌরাস্তা মোড়', createdAt: now - 5 * day },
      { id: 5, name: 'সেলিনা বেগম', phone: '01755443322', address: 'স্কুল রোড', createdAt: now - 3 * day }
    ],
    products: [
      { id: 1, name: 'A4 কাগজ (রিম)', purchasePrice: 460, sellingPrice: 520, stockQuantity: 24, unit: 'রিম', lowStockThreshold: 5, createdAt: now - 12 * day },
      { id: 2, name: 'ফটোকপি (A4 পাতা)', purchasePrice: 1.2, sellingPrice: 3, stockQuantity: 850, unit: 'পিস', lowStockThreshold: 100, createdAt: now - 12 * day },
      { id: 3, name: 'রঙিন প্রিন্ট (পাতা)', purchasePrice: 5, sellingPrice: 10, stockQuantity: 320, unit: 'পিস', lowStockThreshold: 50, createdAt: now - 10 * day },
      { id: 4, name: 'পাসপোর্ট ছবি (৪ কপি)', purchasePrice: 20, sellingPrice: 50, stockQuantity: 60, unit: 'সেট', lowStockThreshold: 10, createdAt: now - 8 * day },
      { id: 5, name: 'স্পাইরাল বাইন্ডিং কভার', purchasePrice: 18, sellingPrice: 35, stockQuantity: 4, unit: 'পিস', lowStockThreshold: 10, createdAt: now - 6 * day }
    ],
    transactions: [
      { id: 1, customerId: 1, type: 'CREDIT', amount: 2600, dateMillis: now - 4 * day, note: '৫ রিম A4 কাগজ', productId: 1, productName: 'A4 কাগজ (রিম)', quantity: 5, unit: 'রিম', profit: 300, createdAt: now - 4 * day },
      { id: 2, customerId: 1, type: 'PAYMENT', amount: 1000, dateMillis: now - 1 * day, note: 'নগদ জমা', profit: 0, createdAt: now - 1 * day },
      { id: 3, customerId: 2, type: 'CREDIT', amount: 3500, dateMillis: now - 3 * day, note: 'স্কুল প্রশ্নপত্র ফটোকপি', profit: 1200, createdAt: now - 3 * day },
      { id: 4, customerId: 3, type: 'CREDIT', amount: 950, dateMillis: now, note: 'রঙিন প্রিন্ট ও বাইন্ডিং', profit: 420, createdAt: now },
      { id: 5, customerId: 4, type: 'CREDIT', amount: 1200, dateMillis: now - 2 * day, note: 'কম্পোজ ও প্রিন্ট', profit: 500, createdAt: now - 2 * day },
      { id: 6, customerId: 4, type: 'PAYMENT', amount: 500, dateMillis: now, note: 'বিকাশে জমা', profit: 0, createdAt: now },
      { id: 7, customerId: 5, type: 'CREDIT', amount: 450, dateMillis: now - 1 * day, note: 'ছবি ও লেমিনেটিং', profit: 210, createdAt: now - 1 * day }
    ],
    cashSales: [
      { id: 1, productId: 4, productName: 'পাসপোর্ট ছবি (৪ কপি)', quantity: 3, unit: 'সেট', unitPurchasePrice: 20, unitSellingPrice: 50, totalAmount: 150, profit: 90, customerName: 'নগদ ক্রেতা', customerPhone: '', dateMillis: now, note: 'জরুরি ছবি', createdAt: now },
      { id: 2, productId: 1, productName: 'A4 কাগজ (রিম)', quantity: 2, unit: 'রিম', unitPurchasePrice: 460, unitSellingPrice: 520, totalAmount: 1040, profit: 120, customerName: 'আলিফ স্টেশনারি', customerPhone: '01722001122', dateMillis: now, note: 'ক্যাশ মেমো', createdAt: now }
    ]
  };
}
