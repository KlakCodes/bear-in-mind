package com.example.bearinmind.ui

import android.app.Activity
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.bearinmind.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await

/**
 * Shows Android's "Sign in with Google" sheet, then signs into Firebase with that account.
 * Returns an error message for the user, or null on success or if they cancelled.
 */
suspend fun signInWithGoogle(activity: Activity): String? {
    // default_web_client_id is generated from google-services.json by the google-services plugin.
    val option = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    return try {
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            null
        } else {
            "Unexpected sign-in response."
        }
    } catch (e: GetCredentialCancellationException) {
        null
    } catch (e: NoCredentialException) {
        "No Google account found on this phone."
    } catch (e: GetCredentialException) {
        Log.w("SignIn", "credential error", e)
        "Sign-in failed: ${e.localizedMessage}"
    } catch (e: Exception) {
        Log.w("SignIn", "firebase sign-in error", e)
        "Sign-in failed: ${e.localizedMessage}"
    }
}

/** So the next sign-in lets you pick an account again. */
suspend fun clearGoogleCredential(activity: Activity) {
    runCatching { CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest()) }
}
