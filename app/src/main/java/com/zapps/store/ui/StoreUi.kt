package com.zapps.store.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.zapps.store.core.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val allTabs = listOf(
    Tab("apps", "APPS", Icons.Rounded.Apps),
    Tab("games", "GAMES", Icons.Rounded.SportsEsports),
    Tab("myapps", "MY APPS", Icons.Rounded.SystemUpdate),
    Tab("alerts", "ALERTS", Icons.Rounded.Notifications),
    Tab("account", "ACCOUNT", Icons.Rounded.Person)
)

@Composable
private fun KeyBar(tabs: List<Tab>, route: String, open: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(PanelColor).navigationBarsPadding().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        tabs.forEach { tab ->
            val selected = tab.route == route
            val tone = if (selected) Blue else Muted
            Column(
                Modifier.weight(1f).clip(Cut)
                    .background(Blue.copy(alpha = if (selected) 0.18f else 0.03f))
                    .border(1.dp, Blue.copy(alpha = if (selected) 0.8f else 0.2f), Cut)
                    .selectable(selected, role = Role.Tab) { open(tab.route) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(tab.icon, null, tint = tone, modifier = Modifier.size(20.dp))
                Text(tab.label, color = tone, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun StoreUi(destination: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val message: (String) -> Unit = remember {
        { text -> scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(text) } }
    }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val wanted by destination.collectAsState()
    val user by Session.user.collectAsState()
    val tabs = allTabs.filter { it.route != "alerts" || user != null }

    LaunchedEffect(wanted) {
        wanted?.let { target ->
            if (allTabs.any { it.route == target }) nav.openTab(target) else nav.navigate(target) { launchSingleTop = true }
            destination.value = null
        }
    }
    // Signing out while on Alerts leaves a tab that no longer exists.
    LaunchedEffect(user, route) {
        if (user == null && route == "alerts") nav.openTab("apps")
    }

    CompositionLocalProvider(LocalMessage provides message) {
        HudBackground(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = Ink,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = { if (tabs.any { it.route == route }) KeyBar(tabs, route.orEmpty()) { nav.openTab(it) } }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                    StoreNavigation(nav)
                    DownloadOverlay(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun StoreNavigation(nav: NavHostController) {
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
    val user by Session.user.collectAsState()

    NavHost(
        nav, startDestination = "apps",
        enterTransition = { fadeIn(tween(150)) }, exitTransition = { fadeOut(tween(100)) },
        popEnterTransition = { fadeIn(tween(150)) }, popExitTransition = { fadeOut(tween(100)) }
    ) {
        composable("apps") { BrowseScreen("app", go) }
        composable("games") { BrowseScreen("game", go) }
        composable("myapps") { MyAppsScreen(go) }
        composable("alerts") { NotificationsScreen(go) }
        composable("account") { AccountScreen(go) }
        composable("app/{id}") { entry -> DetailScreen(entry.arguments?.getString("id").orEmpty(), back, go) }
        composable("developer/{id}") { entry -> DeveloperProfileScreen(entry.arguments?.getString("id").orEmpty(), back, go) }
        composable("signin") { SignInScreen(back, go) }
        composable("signup") { SignUpScreen(back) }
        composable("forgot") { ForgotPasswordScreen(back) }

        // Screens below need an account; after sign out they step back.
        fun signedIn(name: String, content: @Composable (com.zapps.store.data.User) -> Unit) {
            composable(name) {
                val current = user
                if (current != null) content(current) else Page("Sign in required", back) {
                    PrimaryButton("SIGN IN") { go("signin") }
                }
            }
        }
        signedIn("profile") { ProfileScreen(it, back) }
        signedIn("security") { SecurityScreen(it, back) }
        signedIn("settings") { SettingsScreen(it, back) }
        signedIn("billing") { BillingScreen(back) }
        signedIn("liked") { LikedAppsScreen(back, go) }
        signedIn("developer-dashboard") { if (it.isDeveloper) DeveloperDashboard(it, back, go) else Page("Not allowed", back) {} }
        signedIn("add-app") { AddAppScreen(it, back) }
        signedIn("admin") { if (it.isAdmin) AdminDashboard(back, go) else Page("Not allowed", back) {} }
        signedIn("admin-users") { if (it.isAdmin) AdminUsersScreen(it, back) else Page("Not allowed", back) {} }
        signedIn("admin-apps") { if (it.isAdmin) AdminAppsScreen(back, go) else Page("Not allowed", back) {} }
    }
}
