/**
 * ============================================================================
 * Firebase ও Google / Gmail ক্লাউড সিঙ্ক সেটআপ (বাংলা নির্দেশনা)
 * ============================================================================
 * অ্যান্ড্রয়েড অ্যাপ এবং Windows ডেস্কটপ সফটওয়্যারে একই Gmail আইডি দিয়ে
 * ডাটা সিঙ্ক করার জন্য:
 *
 * ১. https://console.firebase.google.com এ গিয়ে আপনার প্রজেক্ট ওপেন করুন।
 * ২. Project Settings -> Your apps -> Add App -> Web (</>) সিলেক্ট করে
 *    একটি Web App তৈরি করুন।
 * ৩. সেখান থেকে পাওয়া apiKey, authDomain, appId নিচে বসান অথবা সফটওয়্যারের
 *    "সেটিংস -> ক্লাউড সিঙ্ক সেটআপ" থেকে সরাসরি সেভ করুন।
 * ৪. Authentication -> Sign-in method -> Google চালু করুন এবং
 *    Authorized domains-এ "localhost" যুক্ত আছে কিনা নিশ্চিত করুন।
 *
 * নোট: `firestoreDatabaseId` আপনার অ্যান্ড্রয়েড অ্যাপের সাথে হুবহু মিলিয়ে দেওয়া আছে,
 * যাতে মোবাইলের সব কাস্টমার, বাকি, নগদ বিক্রি ও স্টক স্বয়ংক্রিয়ভাবে কম্পিউটারে আসে!
 * ============================================================================
 */
module.exports = {
  apiKey: 'YOUR_FIREBASE_WEB_API_KEY',
  authDomain: 'gen-lang-client-0587729918.firebaseapp.com',
  projectId: 'gen-lang-client-0587729918',
  storageBucket: 'gen-lang-client-0587729918.firebasestorage.app',
  messagingSenderId: 'YOUR_MESSAGING_SENDER_ID',
  appId: 'YOUR_FIREBASE_WEB_APP_ID',
  // অ্যান্ড্রয়েড অ্যাপের একই Firestore Database ID:
  firestoreDatabaseId: 'ai-studio-android-9b2c8268-602b-45d9-8de3-2b8ec96274af'
};
