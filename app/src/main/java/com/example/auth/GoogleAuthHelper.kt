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
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"

    private fun webClientId(context: Context): String {
        return runCatching {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resId != 0) context.getString(resId) else ""
        }.getOrDefault("")
    }

    suspend fun attemptAutoSignIn(context: Context): Result<FirebaseUser?> {
        val existing = FirebaseAuth.getInstance().currentUser
        if (existing != null) return Result.success(existing)

        val activity = context.findActivity() ?: return Result.success(null)
        val serverClientId = webClientId(context)
        if (serverClientId.isBlank()) return Result.success(null)

        return try {
            val cm = CredentialManager.create(activity)
            val option = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = cm.getCredential(activity, request)
            val user = exchangeCredential(result.credential)
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            Result.success(null)
        } catch (_: GetCredentialCancellationException) {
            Result.success(null)
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Auto sign-in skipped: ${e.message}")
            Result.success(null)
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in error: ${e.message}")
            Result.success(null)
        }
    }

    suspend fun onGoogleSignInClicked(context: Context): Result<FirebaseUser> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Activity સંદર્ભ મળ્યો નથી."))
        val serverClientId = webClientId(context)
        if (serverClientId.isBlank()) {
            return Result.failure(IllegalStateException("Firebase OAuth Web Client ID મળી નથી."))
        }

        return try {
            val cm = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = cm.getCredential(activity, request)
            val user = exchangeCredential(result.credential)
                ?: return Result.failure(IllegalStateException("Google સાઇન-ઇન પૂર્ણ થઈ શક્યું નથી."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("સાઇન-ઇન રદ કરવામાં આવ્યું."))
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    private suspend fun exchangeCredential(credential: androidx.credentials.Credential): FirebaseUser? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val tokenCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(tokenCred.idToken, null)
            return FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await().user
        }
        return null
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "clearCredentialState error: ${e.message}")
            }
            FirebaseAuth.getInstance().signOut()
        }
    }
}
