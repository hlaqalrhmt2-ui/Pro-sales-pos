package com.example.auth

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
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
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

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data class Cancelled(val reasonMessage: String? = null) : GoogleSignInOutcome
    data class Failure(val message: String) : GoogleSignInOutcome
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object GoogleAuthHelper {
    private const val TAG = "Auth"

    private fun readWebClientId(context: Context): String {
        return runCatching {
            context.getString(R.string.default_web_client_id).trim()
        }.getOrDefault("")
    }

    suspend fun attemptAutoSignIn(context: Context) {
        val auth = Firebase.auth
        if (auth.currentUser != null) return
        val activity = context.findActivity() ?: return

        try {
            val webClientId = readWebClientId(activity)
            if (webClientId.isBlank()) return

            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                auth.signInWithCredential(firebaseCred).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No pre-authorized Google credential available for auto sign-in", e)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auto sign-in cancelled or rejected by provider", e)
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in skipped: ${e.message}", e)
        }
    }

    suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
        val activity = context.findActivity()
        if (activity == null) {
            Log.e(TAG, "Unable to unwrap Activity from Context for Credential Manager")
            return GoogleSignInOutcome.Failure(
                "تعذر فتح نافذة حساب جوجل من هذه الشاشة. أعد فتح التطبيق أو استخدم التخطي."
            )
        }

        val webClientId = readWebClientId(activity)
        if (webClientId.isBlank()) {
            Log.e(TAG, "default_web_client_id string resource is missing or empty")
            return GoogleSignInOutcome.Failure(
                "ملف إعدادات جوجل غير مكتمل في هذه النسخة. يمكنك المتابعة بالوضع المحلي عبر زر التخطي."
            )
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                if (user != null) {
                    GoogleSignInOutcome.Success(user)
                } else {
                    GoogleSignInOutcome.Failure("تعذر التحقق من بيانات حساب جوجل.")
                }
            } else {
                GoogleSignInOutcome.Failure("نوع بيانات الاعتماد المستلمة غير مدعوم.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled or failed SHA-1 verification", e)
            GoogleSignInOutcome.Cancelled(
                "تم إلغاء نافذة جوجل أو رفض الشهادة (SHA-1). تأكد من اختيار الحساب أو استخدم زر التخطي للعمل أوفلاين."
            )
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google account available on device", e)
            GoogleSignInOutcome.Failure(
                "لا يوجد حساب جوجل متاح على الجهاز. أضف حساباً من إعدادات الهاتف أو استخدم زر التخطي للعمل محلياً."
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(TAG, "Credential provider not configured on device", e)
            GoogleSignInOutcome.Failure(
                "خدمات Google Play غير متوفرة أو غير محدثة على هذا الجهاز. يمكنك استخدام زر التخطي للعمل أوفلاين."
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error: ${e.type} - ${e.message}", e)
            GoogleSignInOutcome.Failure(
                "تعذر إتمام تسجيل الدخول بحساب جوجل (${e.type}). يمكنك إعادة المحاولة أو التخطي للعمل محلياً."
            )
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuth error: ${e.errorCode} - ${e.message}", e)
            GoogleSignInOutcome.Failure(
                "فشل ربط حساب جوجل مع السحابة (${e.errorCode}). تحقق من الإنترنت أو استخدم التخطي."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed unexpectedly", e)
            GoogleSignInOutcome.Failure(
                e.localizedMessage
                    ?: "تعذر تسجيل الدخول بحساب جوجل. تأكد من الاتصال بالإنترنت أو استخدم التخطي."
            )
        }
    }

    suspend fun signOutSafely(
        context: Context,
        onBeforeSignOut: suspend () -> Unit
    ) {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
            } catch (e: Exception) {
                Log.w(TAG, "Failed pre-sign-out cleanup", e)
            }
            try {
                val credentialManager = CredentialManager.create(context.applicationContext)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed clearing credential state", e)
            }
            Firebase.auth.signOut()
        }
    }
}
