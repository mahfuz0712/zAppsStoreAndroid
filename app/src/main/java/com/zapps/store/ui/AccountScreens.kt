package com.zapps.store.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zapps.store.BuildConfig
import com.zapps.store.core.Push
import com.zapps.store.core.Session
import com.zapps.store.core.UpdateWorker
import com.zapps.store.core.browse
import com.zapps.store.data.ApiException
import com.zapps.store.data.TwoFactorSetup
import com.zapps.store.data.User
import com.zapps.store.data.fetch
import com.zapps.store.data.send
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

@Composable
fun AccountScreen(go: (String) -> Unit) {
    val context = LocalContext.current
    val user by Session.user.collectAsState()
    val action = rememberAction()
    var confirmAll by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { Session.load() } }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Account")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val me = user
            if (me == null) {
                Text("Sign in to review, like and buy apps, and to publish your own.", color = Muted)
                PrimaryButton("SIGN IN", Modifier.fillMaxWidth()) { go("signin") }
                SecondaryButton("CREATE ACCOUNT", Modifier.fillMaxWidth()) { go("signup") }
            } else {
                Panel {
                    Avatar(me.avatar, me.name, 64)
                    Text(me.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(me.email, color = Muted)
                    Tag(me.role)
                }
                MenuRow(Icons.Rounded.Person, "Profile", "Name, photo and contact details") { go("profile") }
                MenuRow(Icons.Rounded.Lock, "Password and security", "Password and two-factor") { go("security") }
                MenuRow(Icons.Rounded.Settings, "Settings", "Notifications, privacy and connections") { go("settings") }
                MenuRow(Icons.Rounded.CreditCard, "Billing", "Payment methods and purchases") { go("billing") }
                MenuRow(Icons.Rounded.Favorite, "Liked apps") { go("liked") }
                DeveloperSection(me, go)
                if (me.isAdmin) {
                    SectionLabel("Administration")
                    MenuRow(Icons.Rounded.Group, "Users", "Roles, access and developer requests") { go("admin-users") }
                    MenuRow(Icons.Rounded.AdminPanelSettings, "Apps", "Review and publish submissions") { go("admin-apps") }
                }
                SecondaryButton("SIGN OUT", Modifier.fillMaxWidth(), !action.busy) { action.start { Session.signOut(context) } }
                SecondaryButton("SIGN OUT OF ALL DEVICES", Modifier.fillMaxWidth(), !action.busy, danger = true) { confirmAll = true }
            }
            SectionLabel("About")
            listOf("Privacy policy" to "privacy", "Terms of service" to "terms", "Developer terms" to "dev-terms").forEach { (label, path) ->
                TextButton({ browse(context, "$WEB_URL/$path") }) { Text(label) }
            }
            Text("Version ${BuildConfig.VERSION_NAME}", color = Muted, fontSize = 12.sp)
        }
    }
    if (confirmAll) Confirm("Sign out everywhere?", "Every device will need to sign in again.", "SIGN OUT", { confirmAll = false }) {
        action.start { Session.signOut(context, everywhere = true) }
    }
}

@Composable
private fun DeveloperSection(user: User, go: (String) -> Unit) {
    val action = rememberAction()
    val message = LocalMessage.current
    val context = LocalContext.current
    SectionLabel("Developer")
    when {
        user.isDeveloper -> MenuRow(Icons.Rounded.Code, "Developer dashboard", "Your published apps and games") { go("developer-dashboard") }
        user.hasAppliedForDeveloperAccount -> Panel { Text("Your developer application is under review.", color = Muted) }
        user.githubUserName.isBlank() -> MenuRow(Icons.Rounded.Apps, "Become a developer", "Connect GitHub first") {
            action.start { Session.startGithubLink(context) }
        }
        else -> MenuRow(Icons.Rounded.Apps, "Become a developer", "Apply with ${user.githubUserName}") {
            action.start {
                send { applyForDeveloper() }
                Session.load()
                message("Application sent")
            }
        }
    }
}

private const val MAX_AVATAR_BYTES = 5 * 1024 * 1024

private suspend fun uploadAvatar(context: Context, uri: Uri) {
    val type = context.contentResolver.getType(uri) ?: "image/jpeg"
    val bytes = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
        ?: throw ApiException("Could not read the image.")
    if (bytes.size > MAX_AVATAR_BYTES) throw ApiException("Choose an image smaller than 5 MB.")
    val part = MultipartBody.Part.createFormData("avatar", "avatar.${type.substringAfter('/')}", bytes.toRequestBody(type.toMediaTypeOrNull()))
    send { updateAvatar(part) }
}

@Composable
fun ProfileScreen(user: User, back: () -> Unit) {
    val context = LocalContext.current
    val action = rememberAction()
    val message = LocalMessage.current
    var name by remember(user) { mutableStateOf(user.name) }
    var phone by remember(user) { mutableStateOf(user.phone) }
    var address by remember(user) { mutableStateOf(user.address) }
    var bio by remember(user) { mutableStateOf(user.bio) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) action.start {
            uploadAvatar(context, uri)
            Session.load()
            message("Photo updated")
        }
    }

    Page("Profile", back) {
        Avatar(user.avatar, user.name, 88)
        SecondaryButton("CHANGE PHOTO", enabled = !action.busy) { pick.launch("image/*") }
        Text(user.email, color = Muted)
        Field("Name", name, { name = it })
        Field("Phone", phone, { phone = it }, keyboard = KeyboardType.Phone)
        Field("Address", address, { address = it })
        Field("Bio", bio, { bio = it }, lines = 3)
        PrimaryButton("SAVE", Modifier.fillMaxWidth(), !action.busy && name.isNotBlank()) {
            action.start {
                // An empty phone is left out: the server requires numbers to be unique.
                val changes = buildMap<String, Any> {
                    put("name", name.trim())
                    if (phone.isNotBlank() || user.phone.isNotBlank()) put("phone", phone.trim())
                    put("address", address.trim())
                    put("bio", bio.trim())
                }
                send { updateProfile(changes) }
                Session.load()
                message("Profile saved")
            }
        }
    }
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("zApps Store", text))
}

@Composable
fun SecurityScreen(user: User, back: () -> Unit) {
    val context = LocalContext.current
    val action = rememberAction()
    val message = LocalMessage.current
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var setup by remember { mutableStateOf<TwoFactorSetup?>(null) }
    var disabling by remember { mutableStateOf(false) }

    Page("Password and security", back) {
        SectionLabel("Change password")
        Field("Current password", current, { current = it }, password = true)
        Field("New password (8 or more characters)", next, { next = it }, password = true)
        Field("Confirm new password", again, { again = it }, password = true)
        PrimaryButton("CHANGE PASSWORD", enabled = !action.busy && current.isNotBlank() && next.length >= 8 && next == again) {
            action.start {
                send { changePassword(mapOf("currentPassword" to current, "newPassword" to next)) }
                current = ""; next = ""; again = ""
                message("Password changed")
            }
        }

        SectionLabel("Two-factor authentication")
        val pending = setup
        when {
            user.twoFactorEnabled -> {
                Text("Two-factor authentication is on.", color = Good)
                SecondaryButton("TURN OFF", danger = true, enabled = !action.busy) { disabling = true }
            }
            pending == null -> {
                Text("Protect your account with a code from an authenticator app.", color = Muted)
                PrimaryButton("SET UP", enabled = !action.busy) { action.start { setup = fetch { setupTwoFactor() } } }
            }
            else -> {
                Text("1. Add this key to your authenticator app.")
                SelectionContainer { Text(pending.secret, fontFamily = FontFamily.Monospace) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("COPY KEY") { copy(context, pending.secret) }
                    SecondaryButton("OPEN APP") { browse(context, pending.provisioningUri) }
                }
                Text("2. Save these backup codes somewhere safe. They are shown only once.")
                SelectionContainer { Text(pending.backupCodes.joinToString("\n"), fontFamily = FontFamily.Monospace) }
                SecondaryButton("COPY CODES") { copy(context, pending.backupCodes.joinToString("\n")) }
                Text("3. Enter the 6 digit code.")
                Field("Code", code, { code = it.take(6) }, keyboard = KeyboardType.Number)
                PrimaryButton("TURN ON", enabled = !action.busy && code.length == 6) {
                    action.start {
                        send { verifyTwoFactorSetup(mapOf("code" to code)) }
                        setup = null; code = ""
                        Session.load()
                        message("Two-factor authentication is on")
                    }
                }
            }
        }
    }
    if (disabling) Confirm("Turn off two-factor?", "Your account will only need a password.", "TURN OFF", { disabling = false }) {
        action.start { send { toggleTwoFactor(mapOf("enabled" to false)) }; Session.load() }
    }
}

@Composable
fun SettingsScreen(user: User, back: () -> Unit) {
    val context = LocalContext.current
    val action = rememberAction()
    var deleting by remember { mutableStateOf(false) }

    fun update(field: String, value: Boolean) = action.start {
        send { updateNotificationSettings(mapOf(field to value)) }
        Session.load()
        if (field == "pushNotificationsEnabled" && value) UpdateWorker.checkNow(context)
    }

    Page("Settings", back) {
        SectionLabel("Notifications")
        Panel {
            ToggleRow("Email notifications", user.emailNotificationsEnabled, !action.busy) { update("emailNotificationsEnabled", it) }
            ToggleRow("Push notifications", user.pushNotificationsEnabled, !action.busy) { update("pushNotificationsEnabled", it) }
            ToggleRow("Security alerts", user.securityAlertsEnabled, !action.busy) { update("securityAlertsEnabled", it) }
            ToggleRow("Login alerts", user.loginAlertsEnabled, !action.busy) { update("loginAlertsEnabled", it) }
            ToggleRow("Marketing emails", user.marketingEmailsEnabled, !action.busy) { update("marketingEmailsEnabled", it) }
            ToggleRow("Weekly digest", user.weeklyDigestEnabled, !action.busy) { update("weeklyDigestEnabled", it) }
        }
        Text("Push notifications covers account activity. App update alerts are controlled in Android settings.", color = Muted, fontSize = 12.sp)

        SectionLabel("Privacy")
        Panel {
            ToggleRow("Public profile", user.profileVisibility, !action.busy) { visible ->
                action.start { send { updatePreferences(mapOf("profileVisibility" to visible)) }; Session.load() }
            }
        }

        SectionLabel("Connected accounts")
        Panel {
            Text("Google: " + if (user.googleId.isBlank()) "not connected" else "connected")
            Text("GitHub: " + user.githubUserName.ifBlank { "not connected" })
            if (user.githubUserName.isBlank()) SecondaryButton("CONNECT GITHUB", enabled = !action.busy) {
                action.start { Session.startGithubLink(context) }
            }
        }

        SectionLabel("Danger zone")
        SecondaryButton("DELETE ACCOUNT", danger = true, enabled = !action.busy) { deleting = true }
    }
    if (deleting) Confirm("Delete your account?", "This cannot be undone.", "DELETE", { deleting = false }) {
        action.start { Push.unregister(context); send { deleteAccount() }; Session.forget() }
    }
}

@Composable
fun BillingScreen(back: () -> Unit) {
    val methods = load(Unit) { fetch { paymentMethods() } }
    val purchases = load(Unit) { fetch { purchases() } }
    val action = rememberAction()
    var adding by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<String?>(null) }

    Page("Billing", back) {
        SectionLabel("Payment methods")
        val list = methods.data
        if (list == null) Text(methods.error ?: "Loading…", color = Muted)
        else {
            if (list.isEmpty()) Text("No payment methods yet.", color = Muted)
            list.forEach { method ->
                Panel {
                    Text(method.label, fontWeight = FontWeight.Bold)
                    if (method.type == "card") Text("${method.cardHolderName} · ${method.cardExpMonth}/${method.cardExpYear}", color = Muted)
                    if (method.isDefault) Tag("Default", Good)
                    Row {
                        if (!method.isDefault) TextButton({ action.start { send { setDefaultPayment(method._id) }; methods.reload() } }) { Text("MAKE DEFAULT") }
                        TextButton({ removing = method._id }) { Text("REMOVE", color = Danger) }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("ADD CARD") { adding = "card" }
            SecondaryButton("ADD MOBILE BANKING") { adding = "mobile" }
        }
        if (adding == "card") CardForm { adding = ""; methods.reload() }
        if (adding == "mobile") MobileBankingForm { adding = ""; methods.reload() }

        SectionLabel("Purchase history")
        val history = purchases.data
        if (history == null) Text(purchases.error ?: "Loading…", color = Muted)
        else if (history.isEmpty()) Text("No purchases yet.", color = Muted)
        else history.forEach { purchase ->
            Panel {
                Text(purchase.app?.name?.ifBlank { null } ?: "Removed app", fontWeight = FontWeight.Bold)
                Text("${purchase.currency} ${purchase.amount} · ${purchase.status} · ${purchase.createdAt.take(10)}", color = Muted)
            }
        }
    }
    removing?.let { id ->
        Confirm("Remove payment method?", "You can add it again later.", "REMOVE", { removing = null }) {
            action.start { send { removePayment(id) }; methods.reload() }
        }
    }
}

@Composable
private fun CardForm(saved: () -> Unit) {
    var number by remember { mutableStateOf("") }
    var holder by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    val action = rememberAction()
    Panel {
        Field("Card number (Visa or Mastercard)", number, { number = it }, keyboard = KeyboardType.Number)
        Field("Name on card", holder, { holder = it })
        Field("Expiry month (1-12)", month, { month = it.take(2) }, keyboard = KeyboardType.Number)
        Field("Expiry year (YYYY)", year, { year = it.take(4) }, keyboard = KeyboardType.Number)
        val expiryMonth = month.toIntOrNull()
        val expiryYear = year.toIntOrNull()
        PrimaryButton("SAVE CARD", enabled = !action.busy && number.isNotBlank() && holder.isNotBlank() && expiryMonth != null && expiryYear != null) {
            action.start {
                send { addCard(mapOf("cardNumber" to number, "cardHolderName" to holder.trim(), "expMonth" to expiryMonth!!, "expYear" to expiryYear!!)) }
                saved()
            }
        }
    }
}

@Composable
private fun MobileBankingForm(saved: () -> Unit) {
    var provider by remember { mutableStateOf("bkash") }
    var number by remember { mutableStateOf("") }
    val action = rememberAction()
    Panel {
        Chips(listOf("bkash", "nagad", "rocket", "upay", "mcash", "surecash"), provider) { provider = it }
        Field("Mobile number", number, { number = it }, keyboard = KeyboardType.Phone)
        PrimaryButton("SAVE ACCOUNT", enabled = !action.busy && number.isNotBlank()) {
            action.start {
                send { addMobileBanking(mapOf("provider" to provider, "accountNumber" to number)) }
                saved()
            }
        }
    }
}
