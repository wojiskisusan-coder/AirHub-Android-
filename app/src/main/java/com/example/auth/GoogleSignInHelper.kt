package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.PushTokenRepository
import com.example.data.UserPreferences
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object GoogleSignInHelper {
    private const val TAG = "Auth"

    fun resolveWebClientId(context: Context): String? {
        return try {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId != 0) {
                context.getString(resId).takeIf { it.isNotBlank() }
            } else {
                "1048680327685-airhub.apps.googleusercontent.com"
            }
        } catch (_: Exception) {
            "1048680327685-airhub.apps.googleusercontent.com"
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = resolveWebClientId(context)
        if (clientId == null) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val activity = context as? Activity ?: run {
                    onUnauthenticated()
                    return@launch
                }
                val result = credentialManager.getCredential(activity, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Startup auto sign-in skipped: ${e::class.java.simpleName}: ${e.message}")
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: (String) -> Unit,
        scope: CoroutineScope
    ) {
        val clientId = resolveWebClientId(context)
        if (clientId == null) {
            onAuthError("Configuration error: R.string.default_web_client_id is missing from google-services.json.")
            return
        }
        val activity = context as? Activity
        if (activity == null) {
            onAuthError("IllegalStateException: Sign-in requires an Activity context.")
            return
        }

        scope.launch {
            try {
                val cred = try {
                    // Primary interactive option: single-option request keeps API 36 bottom sheet responsive
                    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                    val primaryRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(signInOption)
                        .build()
                    credentialManager.getCredential(activity, primaryRequest).credential
                } catch (e: NoCredentialException) {
                    Log.w(TAG, "GetSignInWithGoogleOption returned NoCredentialException, trying GetGoogleIdOption(filterByAuthorizedAccounts=false)", e)
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest).credential
                } catch (e: GetCredentialUnsupportedException) {
                    Log.w(TAG, "GetSignInWithGoogleOption unsupported, trying GetGoogleIdOption(filterByAuthorizedAccounts=false)", e)
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest).credential
                }

                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(googleCred.idToken, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type: ${cred::class.java.simpleName} (${cred.type})")
                }
            } catch (e: GetCredentialCancellationException) {
                val detail = "${e::class.java.simpleName}: ${e.message ?: "Sign-in cancelled or dismissed"}"
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: $detail", e)
                onAuthCancelled(detail)
            } catch (e: GetCredentialException) {
                val detail = "${e::class.java.simpleName} (${e.type}): ${e.errorMessage ?: e.message ?: "Unknown credential error"}"
                Log.e(TAG, "Google Sign-In credential failure: $detail", e)
                onAuthError(detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val detail = "${e::class.java.simpleName}: ${e.localizedMessage ?: e.message ?: e.toString()}"
                Log.e(TAG, "Google Sign-In failed: $detail", e)
                onAuthError(detail)
            }
        }
    }

    fun signOut(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    val uid = Firebase.auth.currentUser?.uid
                    if (uid != null) {
                        val prefs = UserPreferences(context.applicationContext)
                        val token = prefs.getLastFcmToken()
                        if (token.isNotBlank()) {
                            PushTokenRepository(context.applicationContext).removePushToken(uid, token)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Non-fatal token cleanup error during sign-out: ${e.message}")
                }
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}
