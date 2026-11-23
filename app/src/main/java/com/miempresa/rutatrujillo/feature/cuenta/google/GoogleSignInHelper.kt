package com.miempresa.rutatrujillo.feature.cuenta.google

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.miempresa.rutatrujillo.BuildConfig
import java.util.UUID

class GoogleSignInHelper(context: Context) {

    private val credentialManager = CredentialManager.create(context)

    suspend fun obtenerIdToken(activity: Activity): Result<String> = runCatching {
        val opcion = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setNonce(UUID.randomUUID().toString())
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(opcion)
            .build()
        val respuesta = credentialManager.getCredential(activity, request)
        val credencial = respuesta.credential
        if (credencial is CustomCredential &&
            credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            GoogleIdTokenCredential.createFrom(credencial.data).idToken
        } else {
            error("Credencial no reconocida")
        }
    }

    suspend fun cerrarSesionGoogle() {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
    }
}
