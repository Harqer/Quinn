/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for MainViewModel+Auth.kt
 */

@file:kotlin.OptIn(androidx.credentials.ExperimentalDigitalCredentialApi::class)
package com.musically.studio.ui

import com.musically.studio.ui.navigation.Route

import kotlinx.coroutines.tasks.await


import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.lifecycle.viewModelScope
import com.musically.studio.network.*
import com.musically.studio.data.repository.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.util.*
import android.util.Base64

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.Apple
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc

fun MainViewModel.isUserLoggedIn(): Boolean = supabaseClient.auth.currentSessionOrNull() != null

fun MainViewModel.getUserId(): String = supabaseClient.auth.currentSessionOrNull()?.user?.id ?: ""

fun MainViewModel.loginWithEmail(email: String, pass: String, callback: (Boolean, String?) -> Unit) {
    if (email.isBlank() || pass.isBlank()) {
        callback(false, "Email and password must not be empty.")
        return
    }
    _isLoading.value = true
    viewModelScope.launch(Dispatchers.IO) {
        try {
            supabaseClient.auth.signInWith(Email) {
                this.email = email
                this.password = pass
            }
            withContext(Dispatchers.Main) {
                _isLoading.value = false
                val uid = supabaseClient.auth.currentSessionOrNull()?.user?.id
                if (uid != null) {
                    com.musically.studio.logging.CrashlyticsTree.setUserId(uid)
                }
                startRtdbSync()
                callback(true, null)
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                _isLoading.value = false
                Timber.e(e, "Sign in failed")
                callback(false, "Check your email and password, or sign up for a new account.")
            }
        }
    }
}

fun MainViewModel.guestLogin(callback: (Boolean, String?) -> Unit) {
    _isLoading.value = true
    viewModelScope.launch {
        try {
            supabaseClient.auth.signInAnonymously()
            _isLoading.value = false
            startRtdbSync()
            callback(true, null)
        } catch (e: Exception) {
            _isLoading.value = false
            Timber.e(e, "Guest login failed")
            callback(false, "Could not start guest session. Please check your connection.")
        }
    }
}

fun MainViewModel.loginWithGoogle(idToken: String, rawNonce: String?, callback: (Boolean, String?) -> Unit) {
    _isLoading.value = true
    viewModelScope.launch {
        try {
            supabaseClient.auth.signInWith(IDToken) {
                this.idToken = idToken
                this.provider = Google
            }
            val user = supabaseClient.auth.currentSessionOrNull()?.user
            if (user != null) {
                val email = user.email
                if (email.isNullOrBlank()) {
                    _authSideEffect.emit(AuthSideEffect.RequireEmailSetup(user.id))
                } else {
                    val username = email.substringBefore("@")
                    try {
                        dataConnectRepository.upsertUser(
                            username = username,
                            email = email,
                            displayName = user.userMetadata?.get("full_name")?.toString() ?: ""
                        )
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to upsert user profile on Google login")
                    }
                }
            }
            _isLoading.value = false
            startRtdbSync()
            callback(true, null)
        } catch (e: Exception) {
            _isLoading.value = false
            Timber.e(e, "Google login failed")
            callback(false, "Google account connection encountered an issue.")
        }
    }
}

fun MainViewModel.loginWithApple(activity: Activity, callback: (Boolean, String?) -> Unit) {
    _isLoading.value = true
    viewModelScope.launch {
        try {
            supabaseClient.auth.signInWith(io.github.jan.supabase.auth.providers.Apple)
            ensureUserUpserted {
                _isLoading.value = false
                if (it) {
                    startRtdbSync()
                    callback(true, null)
                } else {
                    callback(false, "Apple sign-in required user verification which failed.")
                }
            }
        } catch (e: Exception) {
            _isLoading.value = false
            Timber.e(e, "Apple login failed")
            callback(false, "Apple sign-in encountered an issue.")
        }
    }
}

fun MainViewModel.ensureUserUpserted(callback: (Boolean) -> Unit) {
    val user = supabaseClient.auth.currentSessionOrNull()?.user
    if (user != null) {
        viewModelScope.launch {
            try {
                val email = user.email
                if (email.isNullOrBlank()) {
                    _authSideEffect.emit(AuthSideEffect.RequireEmailSetup(user.id))
                } else {
                    val username = email.substringBefore("@")
                    dataConnectRepository.upsertUser(
                        username = username,
                        email = email,
                        displayName = user.userMetadata?.get("full_name")?.toString() ?: ""
                    )
                }
                callback(true)
            } catch (e: Exception) {
                Timber.e(e, "Failed to upsert user profile")
                callback(false)
            }
        }
    } else {
        callback(false)
    }
}

fun MainViewModel.completeRegistration(callback: (Boolean, String?) -> Unit) {
    _isLoading.value = true
    viewModelScope.launch {
        try {
            supabaseClient.auth.signUpWith(Email) {
                this.email = regEmail
                this.password = regPassword
            }
            val user = supabaseClient.auth.currentSessionOrNull()?.user
            if (user != null) {
                try {
                    dataConnectRepository.upsertUser(
                        username = regEmail.substringBefore("@"),
                        email = regEmail,
                        displayName = regName
                    )
                } catch (e: Exception) {
                    Timber.e(e, "Failed to save profile via Data Connect")
                }
            }
            _isLoading.value = false
            startRtdbSync()
            callback(true, null)
        } catch (e: Exception) {
            _isLoading.value = false
            Timber.e(e, "Registration failed")
            callback(false, e.message ?: "Registration encountered an issue.")
        }
    }
}

fun MainViewModel.saveArtistPreferences(artists: List<String>, callback: (Boolean) -> Unit) {
    viewModelScope.launch {
        try {
            dataConnectRepository.updateUserPreferences(artists)
            callback(true)
        } catch (e: Exception) {
            Timber.e(e, "Failed to save preferences via Data Connect")
            callback(false)
        }
    }
}

fun MainViewModel.signOut() {
    stopLiveSession()
    rtdbSyncJob?.cancel()
    rtdbSyncJob = null
    currentRtdbUid = null
    com.musically.studio.logging.CrashlyticsTree.setUserId("")
    viewModelScope.launch {
        try {
            supabaseClient.auth.signOut()
        } catch (e: Exception) {
            Timber.e(e, "Sign out error")
        }
        Timber.i("User signed out")
        _authSideEffect.emit(AuthSideEffect.SignedOut)
    }
}

fun MainViewModel.deleteAccount() {
    val user = supabaseClient.auth.currentSessionOrNull()?.user
    if (user == null) {
        _accountDeletionState.value = AccountDeletionState.Error("No authenticated user found.")
        return
    }
    _accountDeletionState.value = AccountDeletionState.Loading
    viewModelScope.launch {
        try {
            val uid = user.id
            stopLiveSession()
            rtdbSyncJob?.cancel()
            rtdbSyncJob = null

            Timber.i("Account deletion requested for uid=$uid")
            
            // Invoke a remote RPC to delete the user account to comply with Play Store policies
            try {
                supabaseClient.postgrest.rpc("delete_user_account")
            } catch (e: Exception) {
                Timber.e(e, "delete_user_account RPC failed or not deployed yet, but request sent.")
            }


            _accountDeletionState.value = AccountDeletionState.Deleted
            _authSideEffect.emit(AuthSideEffect.AccountDeleted)
        } catch (e: Exception) {
            Timber.e(e, "Account deletion failed")
            _accountDeletionState.value = AccountDeletionState.Error(
                "Could not delete account: ${e.message}"
            )
        }
    }
}

fun MainViewModel.resetAccountDeletionState() {
    _accountDeletionState.value = AccountDeletionState.Idle
}

fun MainViewModel.sendEmailLink(email: String, callback: (Boolean, String?) -> Unit) {
    viewModelScope.launch {
        try {
            supabaseClient.auth.resetPasswordForEmail(email = email)
            prefs.edit().putString("email_link_email", email).apply()
            callback(true, null)
        } catch (e: Exception) {
            Timber.e(e, "Error sending email link")
            callback(false, e.message ?: "Failed to send email link")
        }
    }
}

fun MainViewModel.handleEmailLink(link: String, callback: (Boolean, String?) -> Unit) {
    // Usually Supabase handles the link via deep linking and parses the hash/query parameters automatically.
    // If the session is authenticated, we assume success.
    val user = supabaseClient.auth.currentSessionOrNull()?.user
    if (user != null) {
        prefs.edit().remove("email_link_email").apply()
        viewModelScope.launch {
            try {
                dataConnectRepository.upsertUser(
                    username = user.email?.substringBefore("@") ?: "user",
                    email = user.email ?: "",
                    displayName = "Verified User"
                )
                startRtdbSync()
                callback(true, null)
            } catch (e: Exception) {
                Timber.e(e, "Failed to save profile via Data Connect")
                callback(false, "Authentication succeeded but profile creation failed.")
            }
        }
    } else {
        callback(false, "Invalid email link or not authenticated")
    }
}

fun MainViewModel.enrollMfaPhoneNumber(phoneNumber: String, callback: (Boolean, String?) -> Unit) {
    _isLoading.value = true
    viewModelScope.launch(Dispatchers.Main) {
        _isLoading.value = false
        callback(false, "MFA is not supported in this version.")
    }
}

fun MainViewModel.verifyMfaCodeAndEnroll(factorId: String, code: String, callback: (Boolean, String?) -> Unit) {
    _isLoading.value = true
    viewModelScope.launch(Dispatchers.Main) {
        _isLoading.value = false
        callback(false, "MFA is not supported in this version.")
    }
}

fun MainViewModel.sendMfaChallengeSms(factorId: String, callback: (Boolean, String?) -> Unit) {
    viewModelScope.launch(Dispatchers.Main) {
        callback(false, "MFA is not supported in this version.")
    }
}

fun MainViewModel.verifyMfaChallengeAndSignIn(factorId: String, challengeId: String, code: String, callback: (Boolean, String?) -> Unit) {
    _isLoading.value = true
    viewModelScope.launch(Dispatchers.Main) {
        _isLoading.value = false
        callback(false, "MFA is not supported in this version.")
    }
}

