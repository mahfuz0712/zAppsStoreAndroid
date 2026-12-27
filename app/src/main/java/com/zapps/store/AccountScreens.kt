package com.zapps.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zapps.store.data.model.UserProfile
import com.zapps.store.data.remote.ApiClient
import com.zapps.store.data.remote.SignInRequest
import com.zapps.store.data.remote.SignUpRequest
import com.zapps.store.data.remote.OtpRequest
import com.zapps.store.data.remote.ResendOtpRequest
import com.zapps.store.data.remote.VerifyTwoFactorRequest
import kotlinx.coroutines.launch

private val AccountBlack = Color(0xFF050A10)
private val AccountPanel = Color(0xFF0B1622)
private val AccountBlue = Color(0xFF20BFFF)
private val AccountMuted = Color(0xFF8DA5B8)

@Composable
fun SignInScreen(
    onSignedIn: (UserProfile) -> Unit,
    onSignUp: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var twoFactorCode by remember { mutableStateOf("") }
    var tempToken by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().background(AccountBlack).verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("zApps", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text("ACCOUNT ACCESS / SECURE SESSION", color = AccountBlue, fontSize = 10.sp, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(34.dp))
        Text(if (tempToken == null) "Welcome back." else "Two-factor verification", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(if (tempToken == null) "Sign in to your zApps Store account." else "Enter the code from your authenticator or a backup code.", color = AccountMuted)
        Spacer(Modifier.height(22.dp))
        if (tempToken == null) {
            AccountField("EMAIL", email, { email = it }, false)
            Spacer(Modifier.height(12.dp))
            AccountField("PASSWORD", password, { password = it }, true)
        } else {
            AccountField("AUTHENTICATOR / BACKUP CODE", twoFactorCode, { twoFactorCode = it }, false)
        }
        error?.let { Text(it, color = Color(0xFFFF6B75), modifier = Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                scope.launch {
                    loading = true; error = null
                    try {
                        if (tempToken == null) {
                            val response = ApiClient.authApi.signIn(SignInRequest(email.trim(), password))
                            val result = response.data
                            if (result?.requiresTwoFA == true) tempToken = result.tempToken
                            else {
                                val token = result?.accessToken ?: throw IllegalStateException(response.message ?: "Sign in failed")
                                ApiClient.saveAccessToken(token)
                                val me = ApiClient.authApi.getMe()
                                onSignedIn(me.data ?: throw IllegalStateException(me.message ?: "Could not load account"))
                            }
                        } else {
                            val response = ApiClient.authApi.verifyTwoFactor(VerifyTwoFactorRequest(tempToken!!, twoFactorCode.trim()))
                            val token = response.data?.accessToken ?: throw IllegalStateException(response.message ?: "Verification failed")
                            ApiClient.saveAccessToken(token)
                            val me = ApiClient.authApi.getMe()
                            onSignedIn(me.data ?: throw IllegalStateException(me.message ?: "Could not load account"))
                        }
                    } catch (e: Exception) { error = e.message ?: "Unable to sign in." }
                    finally { loading = false }
                }
            },
            enabled = !loading && if (tempToken == null) email.isNotBlank() && password.isNotBlank() else twoFactorCode.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = AccountBlue, contentColor = AccountBlack),
            shape = CutCornerShape(6.dp)
        ) { Text(if (loading) "PLEASE WAIT…" else if (tempToken == null) "SIGN IN" else "VERIFY") }
        TextButton(onClick = onSignUp, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("New to zApps Store? CREATE ACCOUNT", color = AccountBlue)
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("BACK TO STORE", color = AccountMuted) }
    }
}

@Composable
fun SignUpScreen(onComplete: () -> Unit, onSignIn: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var otpStage by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(AccountBlack).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("zApps", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text("NEW ACCOUNT / REGISTRATION", color = AccountBlue, fontSize = 10.sp, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(30.dp))
        Text(if (otpStage) "Verify your email." else "Join the network.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(if (otpStage) "Enter the 6-digit code sent to $email. The code expires in 2 minutes." else "Create your zApps Store account.", color = AccountMuted)
        Spacer(Modifier.height(20.dp))
        if (!otpStage) {
            AccountField("FULL NAME", name, { name = it }, false)
            Spacer(Modifier.height(10.dp))
            AccountField("EMAIL", email, { email = it }, false)
            Spacer(Modifier.height(10.dp))
            AccountField("PASSWORD", password, { password = it }, true)
        } else {
            AccountField("EMAIL VERIFICATION CODE", otp, { otp = it.filter(Char::isDigit).take(6) }, false)
        }
        error?.let { Text(it, color = Color(0xFFFF6B75), modifier = Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(18.dp))
        Button(onClick = {
            scope.launch {
                loading = true; error = null
                try {
                    if (!otpStage) {
                        require(name.trim().length >= 2) { "Enter your full name." }
                        require(email.contains("@")) { "Enter a valid email." }
                        require(password.length >= 8 && password.any(Char::isUpperCase) && password.any(Char::isDigit)) { "Password must be 8+ characters with an uppercase letter and a number." }
                        val result = ApiClient.authApi.signUp(SignUpRequest(name.trim(), email.trim(), password))
                        if (!result.success) throw IllegalStateException(result.message ?: "Could not create account.")
                        otpStage = true
                    } else {
                        require(otp.length == 6) { "Enter the 6-digit verification code." }
                        val result = ApiClient.authApi.verifyOtp(OtpRequest(email.trim(), otp))
                        if (!result.success) throw IllegalStateException(result.message ?: "Verification failed.")
                        onComplete()
                    }
                } catch (e: Exception) { error = e.message ?: "Registration failed." }
                finally { loading = false }
            }
        }, enabled = !loading && if (otpStage) otp.length == 6 else name.isNotBlank() && email.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = AccountBlue, contentColor = AccountBlack), shape = CutCornerShape(6.dp)) {
            Text(if (loading) "PLEASE WAIT…" else if (otpStage) "VERIFY EMAIL" else "CREATE ACCOUNT")
        }
        if (otpStage) TextButton(onClick = {
            scope.launch {
                loading = true
                error = null
                try {
                    val result = ApiClient.authApi.resendOtp(ResendOtpRequest(email.trim()))
                    if (!result.success) error = result.message ?: "Could not resend verification code."
                } catch (e: Exception) {
                    error = e.message ?: "Could not resend verification code."
                } finally {
                    loading = false
                }
            }
        }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("RESEND CODE", color = AccountBlue) }
        TextButton(onClick = onSignIn, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("ALREADY REGISTERED? SIGN IN", color = AccountBlue) }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("BACK TO STORE", color = AccountMuted) }
    }
}

@Composable
fun RoleDashboardScreen(user: UserProfile, onStore: () -> Unit, onSignOut: () -> Unit) {
    val scope = rememberCoroutineScope()
    var headline by remember { mutableStateOf("Loading account overview…") }
    var stats by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var detail by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(user._id, user.role) {
        loading = true
        try {
            when (user.role) {
                "admin" -> {
                    val users = ApiClient.accountApi.getAllUsers().data.orEmpty()
                    val apps = ApiClient.accountApi.getAllAppsAdmin().data.orEmpty()
                    stats = listOf("TOTAL USERS" to users.size.toString(), "TOTAL APPS" to apps.size.toString(), "LIVE APPS" to apps.count { it.status == "live" }.toString(), "DEVELOPER APPLICATIONS" to users.count { it.hasAppliedForDeveloperAccount }.toString())
                    detail = users.filter { it.hasAppliedForDeveloperAccount }.take(8).map { "${it.name} — developer application" }
                    headline = "ADMIN CONTROL CENTER"
                }
                "developer" -> {
                    val result = ApiClient.accountApi.getDeveloperStats().data
                    val apps = ApiClient.accountApi.getMyApps().data.orEmpty()
                    stats = listOf("TOTAL APPS" to (result?.totalApps ?: 0).toString(), "LIVE APPS" to (result?.liveApps ?: 0).toString(), "DOWNLOADS" to (result?.totalDownloads ?: 0L).toString(), "REPOSITORIES" to (result?.repositories ?: 0).toString())
                    detail = apps.take(8).map { "${it.name} · ${it.version} · ${it.category}" }
                    headline = "DEVELOPER CONSOLE"
                }
                else -> {
                    val liked = ApiClient.accountApi.getLikedApps().data.orEmpty()
                    stats = listOf("LIKED APPS" to liked.size.toString(), "ACCOUNT STATUS" to user.status.uppercase(), "ACCOUNT ROLE" to "USER")
                    detail = liked.take(8).map { "${it.name} · ${it.version}" }
                    headline = "USER ACCOUNT"
                }
            }
        } catch (e: Exception) {
            headline = e.message ?: "Unable to load dashboard data."
        } finally { loading = false }
    }

    Column(Modifier.fillMaxSize().background(AccountBlack).verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("zApps", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
        Text(headline, color = AccountBlue, fontSize = 10.sp, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(18.dp))
        Text("Welcome, ${user.name}", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(user.email, color = AccountMuted)
        Spacer(Modifier.height(22.dp))
        if (loading) CircularProgressIndicator(color = AccountBlue)
        stats.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f).background(AccountPanel, CutCornerShape(7.dp)).padding(14.dp)) {
                        Text(label, color = AccountMuted, fontSize = 9.sp, letterSpacing = 1.sp)
                        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(when (user.role) { "admin" -> "PENDING DEVELOPER APPLICATIONS"; "developer" -> "YOUR APPLICATIONS"; else -> "LIKED APPLICATIONS" }, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (detail.isEmpty() && !loading) Text("Nothing to show yet.", color = AccountMuted)
        detail.forEach { item -> Text(item, color = AccountMuted, modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp).background(AccountPanel, CutCornerShape(5.dp)).padding(12.dp)) }
        Spacer(Modifier.height(22.dp))
        OutlinedButton(onClick = onStore, modifier = Modifier.fillMaxWidth()) { Text("BACK TO STORE", color = AccountBlue) }
        TextButton(onClick = onSignOut, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("SIGN OUT", color = Color(0xFFFF7780)) }
    }
}

@Composable
private fun AccountField(label: String, value: String, onValueChange: (String) -> Unit, password: Boolean) {
    Column {
        Text(label, color = AccountBlue, fontSize = 9.sp, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = AccountBlue, unfocusedBorderColor = AccountMuted.copy(alpha = 0.45f),
                cursorColor = AccountBlue, focusedContainerColor = AccountPanel, unfocusedContainerColor = AccountPanel
            )
        )
    }
}
