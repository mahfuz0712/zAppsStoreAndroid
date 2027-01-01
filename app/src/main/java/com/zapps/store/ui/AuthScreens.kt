package com.zapps.store.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.zapps.store.core.Session
import com.zapps.store.core.UpdateWorker
import com.zapps.store.data.fetch
import com.zapps.store.data.send

const val WEB_URL = "https://zappsstore-frontend.onrender.com"

/** Emblem, heading and a framed form. */
@Composable
private fun AuthPage(title: String, subtitle: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTitle("zApps Store", back)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Reticle()
            Text(title.uppercase(), color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Panel(Modifier.widthIn(max = 460.dp)) {
                Column(Modifier.fillMaxWidth().padding(4.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            }
        }
    }
}

@Composable
private fun Divider(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(Modifier.weight(1f))
        Text(text, color = Muted, fontSize = 10.sp)
        HorizontalDivider(Modifier.weight(1f))
    }
}

@Composable
private fun Providers() {
    val context = LocalContext.current
    Divider("OR CONTINUE WITH")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton("GOOGLE", Modifier.weight(1f)) { Session.startProviderSignIn(context, "google-sign-in") }
        SecondaryButton("GITHUB", Modifier.weight(1f)) { Session.startProviderSignIn(context, "github/sign-in") }
    }
}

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

    val second = tempToken.isNotBlank()
    AuthPage(
        if (second) "Verify" else "Sign in",
        if (second) "Enter the code from your authenticator, or a backup code." else "Welcome back. You stay signed in on this phone.",
        back
    ) {
        if (!second) {
            Field("Email", email, { email = it }, keyboard = KeyboardType.Email, icon = Icons.Rounded.Email)
            Field("Password", password, { password = it }, password = true, icon = Icons.Rounded.Lock)
            TextButton({ go("forgot") }, Modifier.align(Alignment.End)) { Text("Forgot password?", fontSize = 12.sp) }
            PrimaryButton(if (action.busy) "SIGNING IN…" else "SIGN IN", Modifier.fillMaxWidth(), !action.busy && email.isNotBlank() && password.isNotBlank()) {
                action.start {
                    val result = fetch { signIn(mapOf("email" to email.trim(), "password" to password)) }
                    if (result.requiresTwoFA) tempToken = result.tempToken
                    else Session.complete(result.accessToken)
                }
            }
            Providers()
            TextButton({ go("signup") }, Modifier.align(Alignment.CenterHorizontally)) { Text("New here? Create an account") }
        } else {
            Field("Code", code, { code = it }, icon = Icons.Rounded.Lock)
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

    AuthPage(
        if (verifying) "Check email" else "Sign up",
        if (verifying) "Step 2 of 2. We sent a code to $email. It expires in 2 minutes." else "Step 1 of 2. One account for the store and the web.",
        back
    ) {
        if (!verifying) {
            Field("Name", name, { name = it }, icon = Icons.Rounded.Person)
            Field("Email", email, { email = it }, keyboard = KeyboardType.Email, icon = Icons.Rounded.Email)
            Field("Password", password, { password = it }, password = true, icon = Icons.Rounded.Lock)
            Text(
                if (password.length >= 8) "✓ Long enough" else "Use 8 or more characters",
                color = if (password.length >= 8) Good else Muted, fontSize = 11.sp
            )
            PrimaryButton(if (action.busy) "PLEASE WAIT…" else "CREATE ACCOUNT", Modifier.fillMaxWidth(), !action.busy && name.isNotBlank() && email.isNotBlank() && password.length >= 8) {
                action.start {
                    send { signUp(mapOf("name" to name.trim(), "email" to email.trim(), "password" to password)) }
                    verifying = true
                }
            }
            Providers()
            TextButton(back, Modifier.align(Alignment.CenterHorizontally)) { Text("Already have an account? Sign in") }
        } else {
            Field("Code", otp, { otp = it }, keyboard = KeyboardType.Number, icon = Icons.Rounded.Lock)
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

    AuthPage("Reset", "Step $step of 3. " + listOf("Enter your email.", "Enter the code we sent.", "Choose a new password.")[step - 1], back) {
        when (step) {
            1 -> {
                Field("Email", email, { email = it }, keyboard = KeyboardType.Email, icon = Icons.Rounded.Email)
                PrimaryButton("SEND CODE", Modifier.fillMaxWidth(), !action.busy && email.isNotBlank()) {
                    action.start {
                        message(send { forgotPassword(mapOf("email" to email.trim())) })
                        step = 2
                    }
                }
            }
            2 -> {
                Field("Code", otp, { otp = it }, keyboard = KeyboardType.Number, icon = Icons.Rounded.Lock)
                PrimaryButton("VERIFY", Modifier.fillMaxWidth(), !action.busy && otp.isNotBlank()) {
                    action.start {
                        resetToken = fetch { verifyForgotOtp(mapOf("email" to email.trim(), "otp" to otp.trim())) }.resetToken
                        step = 3
                    }
                }
                TextButton({ action.start { message(send { resendForgotOtp(mapOf("email" to email.trim())) }) } }) { Text("Send a new code") }
            }
            else -> {
                Field("New password (8 or more)", password, { password = it }, password = true, icon = Icons.Rounded.Lock)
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
