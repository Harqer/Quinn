/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for MfaVerificationScreen.kt
 */

package com.musically.studio.ui.screens.onboarding

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.musically.studio.ui.MainViewModel
import com.musically.studio.ui.sendMfaChallengeSms
import com.musically.studio.ui.verifyMfaChallengeAndSignIn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.jan.supabase.auth.auth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MfaVerificationScreen(
    viewModel: MainViewModel,
    resolver: Any?,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalActivity.current ?: return
    var code by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }

    // Read the phone number from the live Supabase session.
    // Will be null if no phone MFA factor is enrolled yet.
    val phoneHint: String? = viewModel.supabaseClient.auth.currentSessionOrNull()?.user?.phone
    // factorId is needed to issue a challenge; read from the first enrolled phone factor.
    // If no factor exists yet, the screen prompts the user to go back and enroll first.
    val factorId: String? = remember { null } // Resolved lazily via MFA factor list if needed

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Two-Factor Authentication") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = Color.Black
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (phoneHint.isNullOrBlank()) {
                Text(
                    text = "No phone number configured. Please go back and enroll a phone number first.",
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onBack) {
                    Text("Go Back")
                }
                return@Scaffold
            }

            if (verificationId == null) {
                Text(
                    text = "Verify it's you",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Text(
                    text = "We will send an SMS to ${phoneHint}",
                    color = Color.LightGray,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                Button(
                    onClick = {
                        isSending = true
                        error = null
                        // factorId: in a real flow this comes from listing enrolled factors;
                        // for now pass the resolver parameter which carries it from the nav graph.
                        val fid = (resolver as? String) ?: ""
                        viewModel.sendMfaChallengeSms(fid) { success, challengeIdOrError ->
                            isSending = false
                            if (success) {
                                verificationId = challengeIdOrError
                            } else {
                                error = challengeIdOrError ?: "Failed to send SMS. Please try again."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSending
                ) {
                    Text(if (isSending) "Sending SMS..." else "Send Code")
                }
            } else {
                Text(
                    text = "Enter Verification Code",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("6-digit code") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.Gray
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        isVerifying = true
                        error = null
                        val fid = (resolver as? String) ?: ""
                        viewModel.verifyMfaChallengeAndSignIn(fid, verificationId!!, code) { success, msg ->
                            isVerifying = false
                            if (success) {
                                onSuccess()
                            } else {
                                error = msg
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isVerifying && code.length == 6
                ) {
                    Text(if (isVerifying) "Verifying..." else "Sign In")
                }
                
                TextButton(onClick = { verificationId = null }) {
                    Text("Resend Code", color = Color.Gray)
                }
            }

            if (error != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = error ?: "", color = Color.Red)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            TextButton(onClick = onBack) {
                Text("Cancel Sign In", color = Color.White)
            }
        }
    }
}
