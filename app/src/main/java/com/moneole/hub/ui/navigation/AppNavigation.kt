package com.moneole.hub.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moneole.hub.MonEcoleApp
import com.moneole.hub.ui.screens.AbsencesScreen
import com.moneole.hub.ui.screens.GradesScreen
import com.moneole.hub.ui.screens.HomeScreen
import com.moneole.hub.ui.screens.HomeworkScreen
import com.moneole.hub.ui.screens.LoginScreen
import com.moneole.hub.ui.screens.MessageDetailScreen
import com.moneole.hub.ui.screens.MessagesScreen
import com.moneole.hub.ui.screens.MoreScreen
import com.moneole.hub.ui.screens.ProfileScreen
import com.moneole.hub.ui.screens.SettingsScreen
import com.moneole.hub.ui.screens.TimelineScreen
import com.moneole.hub.ui.screens.TimetableScreen
import com.moneole.hub.ui.screens.VieScolaireScreen
import com.moneole.hub.viewmodel.AbsencesViewModel
import com.moneole.hub.viewmodel.GradesViewModel
import com.moneole.hub.viewmodel.HomeViewModel
import com.moneole.hub.viewmodel.HomeworkViewModel
import com.moneole.hub.viewmodel.LoginViewModel
import com.moneole.hub.viewmodel.MessageDetailViewModel
import com.moneole.hub.viewmodel.MessagesViewModel
import com.moneole.hub.viewmodel.SettingsViewModel
import com.moneole.hub.viewmodel.TimelineViewModel
import com.moneole.hub.viewmodel.TimetableViewModel
import com.moneole.hub.viewmodel.VieScolaireViewModel
import com.moneole.hub.viewmodel.appViewModel

object Routes {
    const val LOGIN = "login?expired={expired}"
    const val HOME = "home"
    const val GRADES = "grades"
    const val HOMEWORK = "homework"
    const val TIMETABLE = "timetable"
    const val MORE = "more"
    const val ABSENCES = "absences"
    const val VIE_SCOLAIRE = "viescolaire"
    const val MESSAGES = "messages"
    const val MESSAGE = "message/{id}"
    const val TIMELINE = "timeline"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"

    fun login(expired: Boolean = false) = "login?expired=$expired"
    fun message(id: Long) = "message/$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Accueil", Icons.Outlined.Home),
    Tab(Routes.GRADES, "Notes", Icons.Outlined.Grade),
    Tab(Routes.HOMEWORK, "Devoirs", Icons.AutoMirrored.Outlined.Assignment),
    Tab(Routes.TIMETABLE, "Emploi du temps", Icons.Outlined.CalendarMonth),
    Tab(Routes.MORE, "Plus", Icons.Outlined.MoreHoriz),
)

/** Ecrans regroupés sous l'onglet « Plus ». */
private val moreChildren = setOf(
    Routes.ABSENCES, Routes.VIE_SCOLAIRE, Routes.MESSAGES, Routes.MESSAGE, Routes.TIMELINE, Routes.PROFILE, Routes.SETTINGS,
)

private fun titleFor(route: String?): String = when (route) {
    Routes.HOME -> "Accueil"
    Routes.GRADES -> "Notes"
    Routes.HOMEWORK -> "Devoirs"
    Routes.TIMETABLE -> "Emploi du temps"
    Routes.MORE -> "Plus"
    Routes.ABSENCES -> "Absences et retards"
    Routes.VIE_SCOLAIRE -> "Vie scolaire"
    Routes.MESSAGES -> "Messages"
    Routes.MESSAGE -> "Message"
    Routes.TIMELINE -> "Activité récente"
    Routes.PROFILE -> "Profil"
    Routes.SETTINGS -> "Paramètres"
    else -> ""
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val container = (LocalContext.current.applicationContext as MonEcoleApp).container
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val isLogin = route == null || route.startsWith("login")
    val isTopLevel = tabs.any { it.route == route }

    // Session expirée et non renouvelable : retour à l'écran de connexion.
    LaunchedEffect(Unit) {
        container.session.expiredEvents.collect {
            nav.navigate(Routes.login(expired = true)) { popUpTo(0) { inclusive = true } }
        }
    }

    val start = remember { if (container.store.profile != null) Routes.HOME else Routes.LOGIN }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (!isLogin && route != Routes.HOME) {
                TopAppBar(
                    title = { Text(titleFor(route), style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        if (!isTopLevel) {
                            IconButton(onClick = { nav.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            }
        },
        bottomBar = {
            if (!isLogin) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        val selected = route == tab.route || (tab.route == Routes.MORE && route in moreChildren)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.navigateTab(tab.route) },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = start,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 12 } },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 12 } },
        ) {
            composable(
                Routes.LOGIN,
                arguments = listOf(navArgument("expired") { type = NavType.BoolType; defaultValue = false }),
            ) { entry ->
                val expired = entry.arguments?.getBoolean("expired") == true
                val vm = appViewModel { LoginViewModel(it.auth, it.pronote, it.store, if (expired) "Session expirée, reconnecte-toi." else null) }
                LoginScreen(vm) {
                    nav.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
                }
            }
            composable(Routes.HOME) {
                val vm = appViewModel { HomeViewModel(it.repository, it.store) }
                HomeScreen(vm, snackbar) { r -> if (tabs.any { t -> t.route == r }) nav.navigateTab(r) else nav.navigate(r) }
            }
            composable(Routes.GRADES) { GradesScreen(appViewModel { GradesViewModel(it.repository) }, snackbar) }
            composable(Routes.HOMEWORK) { HomeworkScreen(appViewModel { HomeworkViewModel(it.repository, it.appContext) }, snackbar) }
            composable(Routes.TIMETABLE) { TimetableScreen(appViewModel { TimetableViewModel(it.repository) }, snackbar) }
            composable(Routes.MORE) { MoreScreen { r -> nav.navigate(r) } }
            composable(Routes.ABSENCES) { AbsencesScreen(appViewModel { AbsencesViewModel(it.repository) }, snackbar) }
            composable(Routes.VIE_SCOLAIRE) { VieScolaireScreen(appViewModel { VieScolaireViewModel(it.repository) }, snackbar) }
            composable(Routes.MESSAGES) {
                MessagesScreen(appViewModel { MessagesViewModel(it.repository) }, snackbar) { id -> nav.navigate(Routes.message(id)) }
            }
            composable(Routes.MESSAGE, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                MessageDetailScreen(appViewModel(key = "message_$id") { MessageDetailViewModel(it.repository, it.appContext, id) }, snackbar)
            }
            composable(Routes.TIMELINE) { TimelineScreen(appViewModel { TimelineViewModel(it.repository) }, snackbar) }
            composable(Routes.PROFILE) {
                ProfileScreen(appViewModel { SettingsViewModel(it) }) { nav.goToLoginAfterLogout() }
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(appViewModel { SettingsViewModel(it) }) { nav.goToLoginAfterLogout() }
            }
        }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavHostController.goToLoginAfterLogout() {
    navigate(Routes.login()) { popUpTo(0) { inclusive = true } }
}
