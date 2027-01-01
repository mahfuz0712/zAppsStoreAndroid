package com.zapps.store.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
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

private val bottomTabs = listOf(
    Triple("store", "Store", Icons.Rounded.Explore),
    Triple("myapps", "My Apps", Icons.Rounded.SystemUpdate),
    Triple("alerts", "Alerts", Icons.Rounded.Notifications),
    Triple("account", "Account", Icons.Rounded.Person)
)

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

    LaunchedEffect(wanted) {
        wanted?.let {
            nav.openTab(it)
            destination.value = null
        }
    }

    CompositionLocalProvider(LocalMessage provides message) {
        Scaffold(
            containerColor = Black,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (bottomTabs.any { it.first == route }) NavigationBar(containerColor = PanelColor) {
                    bottomTabs.forEach { (target, label, icon) ->
                        NavigationBarItem(route == target, { nav.openTab(target) }, { Icon(icon, label) }, label = { Text(label) })
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                StoreNavigation(nav)
                DownloadOverlay(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
            }
        }
    }
}

@Composable
private fun StoreNavigation(nav: NavHostController) {
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
    val user by Session.user.collectAsState()

    NavHost(nav, startDestination = "store") {
        composable("store") { BrowseScreen(go) }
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
        signedIn("developer-dashboard") { DeveloperDashboard(it, back, go) }
        signedIn("add-app") { AddAppScreen(it, back) }
        signedIn("admin-users") { if (it.isAdmin) AdminUsersScreen(it, back) else Page("Not allowed", back) {} }
        signedIn("admin-apps") { if (it.isAdmin) AdminAppsScreen(back, go) else Page("Not allowed", back) {} }
    }
}
