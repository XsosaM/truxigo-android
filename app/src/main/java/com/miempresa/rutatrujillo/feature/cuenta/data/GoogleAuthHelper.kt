package com.miempresa.rutatrujillo.feature.cuenta.data

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.miempresa.rutatrujillo.BuildConfig
import com.miempresa.rutatrujillo.data.repository.AuthRepository
import kotlinx.coroutines.tasks.await

data class GoogleSignInResult(
    val success: Boolean,
    val displayName: String? = null,
    val email: String? = null,
    val errorMessage: String? = null
)

object GoogleAuthHelper {

    suspend fun signInWithGoogle(context: Context): GoogleSignInResult {
        return try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = context
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken
                val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).await()
                val user = authResult.user

                val fullName = user?.displayName ?: googleIdTokenCredential.displayName ?: "Usuario"
                val parts = fullName.trim().split(" ", limit = 2)
                val firstName = parts.getOrNull(0)?.ifBlank { "Usuario" } ?: "Usuario"
                val lastName = parts.getOrNull(1) ?: "TruxiGo"
                val email = user?.email ?: googleIdTokenCredential.id

                // Guardar sesión local y perfil en AuthRepository
                AuthRepository.registerUser(
                    context = context,
                    contact = email,
                    pass = "google_oauth_firebase",
                    name = firstName,
                    lastName = lastName,
                    city = "Trujillo"
                )

                GoogleSignInResult(
                    success = true,
                    displayName = fullName,
                    email = email
                )
            } else {
                GoogleSignInResult(
                    success = false,
                    errorMessage = "Tipo de credencial no compatible con Google Sign-In."
                )
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult(
                success = false,
                errorMessage = "Inicio de sesión con Google cancelado."
            )
        } catch (e: Exception) {
            Log.e("GoogleAuthHelper", "Error en Google Sign-In", e)
            GoogleSignInResult(
                success = false,
                errorMessage = e.localizedMessage ?: "No se pudo iniciar sesión con Google."
            )
        }
    }
}
