package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/*
 * ======================================================================================
 * Firebase এবং Google Cloud Console থেকে Client ID / API Key সেটআপ করার সহজ বাংলা নির্দেশনা:
 * ======================================================================================
 *
 * ১. Firebase Console (https://console.firebase.google.com) ওপেন করে আপনার প্রজেক্ট তৈরি বা সিলেক্ট করুন।
 * ২. "Authentication" -> "Sign-in method" -> "Google" অপশনটি Enable (চালু) করুন।
 * ৩. "Project Settings" -> "Your apps" -> Android অ্যাপে আপনার Package Name এবং
 *    SHA-1 ও SHA-256 Certificate Fingerprint যুক্ত করুন (Debug ও Release উভয়ের জন্য)।
 * ৪. নতুন `google-services.json` ফাইলটি ডাউনলোড করে এই প্রজেক্টের `app/google-services.json`
 *    ফোল্ডারে রাখুন।
 *    - এই ফাইলটি রাখলেই Gradle-এর Google Services Plugin স্বয়ংক্রিয়ভাবে আপনার
 *      Web Client ID (`R.string.default_web_client_id`) এবং Firebase API Key তৈরি করে নেয়।
 *    - তাই আলাদা করে কোডের ভেতর কোনো API Key বা Client ID হার্ডকোড করতে হয় না (এটি নিরাপদ)।
 * ৫. Google Cloud Console (https://console.cloud.google.com) -> "APIs & Services" -> "Credentials"
 *    থেকে আপনি আপনার "Web client (auto created by Google Service)"-এর Client ID যাচাই করতে পারেন।
 *    এটি `app/google-services.json`-এর `oauth_client` (client_type: 3)-এ স্বয়ংক্রিয়ভাবে থাকে।
 * ৬. Firestore Database তৈরি করে `app/src/main/res/values/firebase_applet_config.xml` ফাইলের
 *    `firestore_database_id` স্ট্রিং-এ আপনার ডাটাবেস আইডি বসানো আছে এবং `firestore.rules`
 *    দিয়ে প্রতিটি ইউজারের ডাটা তার নিজের UID (`/users/{userId}/...`)-এ সুরক্ষিত রাখা হয়েছে।
 * ======================================================================================
 */

sealed interface GoogleSignInResult {
    data class Success(val user: FirebaseUser) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Error(val message: String) : GoogleSignInResult
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"

    /**
     * ইন্টারেক্টিভ Google / Gmail সাইন-আপ ও লগইন (Jetpack Credential Manager ব্যবহার করে)।
     * Web Client ID সরাসরি `google-services.json` থেকে জেনারেট হওয়া
     * `R.string.default_web_client_id` থেকে নেওয়া হয়।
     */
    suspend fun signInInteractive(
        context: Context,
        auth: FirebaseAuth = Firebase.auth
    ): GoogleSignInResult {
        val activity = context.findActivity()
            ?: return GoogleSignInResult.Error("অ্যাক্টিভিটি পাওয়া যায়নি। আবার চেষ্টা করুন।")

        val serverClientId = runCatching {
            context.getString(R.string.default_web_client_id)
        }.getOrDefault("")
        if (serverClientId.isBlank()) {
            return GoogleSignInResult.Error("গুগল লগইন কনফিগারেশন পাওয়া যায়নি।")
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val response = credentialManager.getCredential(
                request = request,
                context = activity
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                    ?: return GoogleSignInResult.Error("জিমেইল লগইন সম্পন্ন হয়নি। আবার চেষ্টা করুন।")
                GoogleSignInResult.Success(user)
            } else {
                GoogleSignInResult.Error("সঠিক গুগল অ্যাকাউন্ট পাওয়া যায়নি।")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.i(TAG, "User cancelled Google Sign-In", e)
            GoogleSignInResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device", e)
            GoogleSignInResult.Error("ফোনে কোনো জিমেইল অ্যাকাউন্ট লগইন করা নেই। আগে ফোনে একটি Google অ্যাকাউন্ট যোগ করুন।")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "CredentialManager error during Google Sign-In", e)
            GoogleSignInResult.Error("জিমেইল লগইন ব্যর্থ হয়েছে: ${e.errorMessage ?: "ইন্টারনেট সংযোগ পরীক্ষা করুন।"}")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Google Sign-In", e)
            GoogleSignInResult.Error("জিমেইল লগইন করা যায়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।")
        }
    }

    /**
     * অ্যাকাউন্ট পরিবর্তন (Switch Account):
     * আগে বর্তমান সেশন ও ক্রেডেনশিয়াল স্টেট ক্লিয়ার করে, তারপর নতুন করে Google অ্যাকাউন্ট বেছে নেওয়ার পপআপ দেখায়।
     */
    suspend fun switchGoogleAccount(
        context: Context,
        auth: FirebaseAuth = Firebase.auth
    ): GoogleSignInResult {
        signOut(context, auth)
        return signInInteractive(context, auth)
    }

    /**
     * সাইলেন্ট অটো-লগইন: আগে অনুমোদিত জিমেইল অ্যাকাউন্ট থাকলে ব্যাকগ্রাউন্ডে সেশন চালু রাখে।
     */
    suspend fun trySilentSignIn(
        context: Context,
        auth: FirebaseAuth = Firebase.auth
    ): FirebaseUser? {
        if (auth.currentUser != null) return auth.currentUser
        val activity = context.findActivity() ?: return null
        val serverClientId = runCatching {
            context.getString(R.string.default_web_client_id)
        }.getOrDefault("")
        if (serverClientId.isBlank()) return null

        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .setServerClientId(serverClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = credentialManager.getCredential(request = request, context = activity)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                auth.signInWithCredential(firebaseCredential).await().user
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * লগ-আউট (Sign Out): CredentialManager স্টেট এবং Firebase সেশন উভয়ই নিরাপদে ক্লিয়ার করে।
     */
    suspend fun signOut(
        context: Context,
        auth: FirebaseAuth = Firebase.auth
    ) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state on sign-out", e)
            }
            auth.signOut()
        }
    }
}
