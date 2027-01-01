package com.zapps.store.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.zapps.store.core.Session
import com.zapps.store.core.UpdateWorker
import com.zapps.store.data.fetch
import com.zapps.store.data.send

const val WEB_URL = "https://zappsstore-frontend.onrender.com"

@Composable
fun SignInScreen(back: () -> Unit, go: (String) -> Unit) {
    val context = LocalContext.current
    val user by Session.user.collectAsState()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var tempToken by rememberSaveable { mutableStateOf("") }
    val action = rememberAction()

    // Also closes the screen after a browser sign in.
    LaunchedEffect(user?._id) {
        if (user != null) {
            UpdateWorker.checkNow(context)
            back()
        }
    }

    Page("Sign in", back) {
        if (tempToken.isBlank()) {
            Field("Email", email, { email = it }, keyboard = KeyboardType.Email)
            Field("Password", password, { password = it }, password = true)
            PrimaryButton("SIGN IN", Modifier.fillMaxWidth(), !action.busy && email.isNotBlank() && password.isNotBlank()) {
                action.start {
                    val result = fetch { signIn(mapOf("email" to email.trim(), "password" to password)) }
                    if (result.requiresTwoFA) tempToken = result.tempToken
                    else Session.complete(result.accessToken)
                }
            }
            SecondaryButton("CONTINUE WITH GOOGLE", Modifier.fillMaxWidth()) { Session.startProviderSignIn(context, "google-sign-in") }
            SecondaryButton("CONTINUE WITH GITHUB", Modifier.fillMaxWidth()) { Session.startProviderSignIn(context, "github/sign-in") }
            TextButton({ go("forgot") }) { Text("Forgot password?") }
            TextButton({ go("signup") }) { Text("Create an account") }
        } else {
            Text("Enter the code from your authenticator, or a backup code.", color = Muted)
            Field("Code", code, { code = it })
            PrimaryButton("VERIFY", Modifier.fillMaxWidth(), !action.busy && code.isNotBlank()) {
                action.start {
                    Session.complete(fetch { verifyTwoFactor(mapOf("tempToken" to tempToken, "code" to code.trim())) }.accessToken)
                }
            }
            TextButton({ tempToken = ""; code = "" }) { Text("Back to sign in") }
        }
    }
}

@Composable
fun SignUpScreen(back: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var verifying by rememberSaveable { mutableStateOf(false) }
    val action = rememberAction()
    val message = LocalMessage.current

    Page("Create account", back) {
        if (!verifying) {
            Field("Name", name, { name = it })
            Field("Email", email, { email = it }, keyboard = KeyboardType.Email)
            Field("Password (8 or more characters)", password, { password = it }, password = true)
            PrimaryButton("SIGN UP", Modifier.fillMaxWidth(), !action.busy && name.isNotBlank() && email.isNotBlank() && password.length >= 8) {
                action.start {
                    send { signUp(mapOf("name" to name.trim(), "email" to email.trim(), "password" to password)) }
                    verifying = true
                }
            }
        } else {
            Text("We sent a code to $email. It expires in 2 minutes.", color = Muted)
            Field("Code", otp, { otp = it }, keyboard = KeyboardType.Number)
            PrimaryButton("VERIFY", Modifier.fillMaxWidth(), !action.busy && otp.isNotBlank()) {
                action.start {
                    send { verifyOtp(mapOf("email" to email.trim(), "otp" to otp.trim())) }
                    message("Account created. Please sign in.")
                    back()
                }
            }
            TextButton({ action.start { message(send { resendOtp(mapOf("email" to email.trim())) }) } }) { Text("Send a new code") }
        }
    }
}

@Composable
fun ForgotPasswordScreen(back: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var resetToken by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(1) }
    val action = rememberAction()
    val message = LocalMessage.current

    Page("Reset password", back) {
        when (step) {
            1 -> {
                Field("Email", email, { email = it }, keyboard = KeyboardType.Email)
                PrimaryButton("SEND CODE", Modifier.fillMaxWidth(), !action.busy && email.isNotBlank()) {
                    action.start {
                        message(send { forgotPassword(mapOf("email" to email.trim())) })
                        step = 2
                    }
                }
            }
            2 -> {
                Field("Code", otp, { otp = it }, keyboard = KeyboardType.Number)
                PrimaryButton("VERIFY", Modifier.fillMaxWidth(), !action.busy && otp.isNotBlank()) {
                    action.start {
                        resetToken = fetch { verifyForgotOtp(mapOf("email" to email.trim(), "otp" to otp.trim())) }.resetToken
                        step = 3
                    }
                }
                TextButton({ action.start { message(send { resendForgotOtp(mapOf("email" to email.trim())) }) } }) { Text("Send a new code") }
            }
            else -> {
                Field("New password (8 or more characters)", password, { password = it }, password = true)
                PrimaryButton("CHANGE PASSWORD", Modifier.fillMaxWidth(), !action.busy && password.length >= 8) {
                    action.start {
                        send { resetPassword(mapOf("email" to email.trim(), "resetToken" to resetToken, "newPassword" to password)) }
                        Session.forget()
                        message("Password changed. Please sign in.")
                        back()
                    }
                }
            }
        }
    }
}
