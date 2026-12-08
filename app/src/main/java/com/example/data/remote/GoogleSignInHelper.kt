package com.example.data.remote

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException

/** Google hisobi bilan kirish: yangi markaz ro'yxatdan o'tishi uchun ID token olinadi. */
object GoogleSignInHelper {
    /** Firebase google-services.json dagi web client (client_type 3). Server shu ID bilan tekshiradi. */
    const val WEB_CLIENT_ID = "644223052784-vpvttau359hisesmkunos545jqlk2dil.apps.googleusercontent.com"

    suspend fun fetchIdToken(activity: Activity): Result<String> = try {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(WEB_CLIENT_ID)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val response = CredentialManager.create(activity).getCredential(activity, request)
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } else {
            Result.failure(IllegalStateException("Google hisobi tanlanmadi."))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Result.failure(IllegalStateException("Google bilan kirish bekor qilindi."))
    } catch (e: Exception) {
        Result.failure(IllegalStateException("Google bilan kirishda xato: ${e.localizedMessage ?: "noma'lum"}"))
    }
}
