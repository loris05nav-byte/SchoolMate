package com.moneole.hub.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import com.moneole.hub.ui.adaptive.LocalWindowInfo
import com.moneole.hub.ui.adaptive.rememberWindowInfo
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moneole.hub.ui.components.softCard
import com.moneole.hub.ui.theme.LocalBrand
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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

private data class Tab(val route: String, val label: String, val icon: ImageVector, val short: String = label)

private val tabs = listOf(
    Tab(Routes.HOME, "Accueil", Icons.Outlined.Home),
    Tab(Routes.GRADES, "Notes", Icons.Outlined.Grade),
    Tab(Routes.HOMEWORK, "Devoirs", Icons.AutoMirrored.Outlined.Assignment),
    Tab(Routes.TIMETABLE, "Emploi du temps", Icons.Outlined.CalendarMonth, "EDT"),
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
    val window = rememberWindowInfo()
    val selectedTab = tabs.firstOrNull { route == it.route || (it.route == Routes.MORE && route in moreChildren) }?.route
    val showRail = !isLogin && window.useRail

    CompositionLocalProvider(LocalWindowInfo provides window) {
    Row(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            // Encoches et barre de navigation latérale (téléphone couché, tablette).
            .then(
                if (isLogin) Modifier
                else Modifier.windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal)),
            ),
    ) {
    if (showRail) SideRail(selectedTab) { nav.navigateTab(it) }
    Scaffold(
        modifier = Modifier.weight(1f),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (!isLogin && route != Routes.HOME) {
                LargeHeader(
                    title = titleFor(route),
                    onBack = if (!isTopLevel) ({ nav.popBackStack(); Unit }) else null,
                )
            }
        },
        bottomBar = {
            if (!isLogin && !window.useRail) {
                FloatingTabBar(
                    selectedRoute = selectedTab,
                    showLabel = !window.isSmallPhone,
                    onSelect = { nav.navigateTab(it) },
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = start,
            modifier = Modifier.padding(padding)
                .then(if (showRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier),
            enterTransition = { fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 10 } },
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
    }
}

@Composable
private fun LargeHeader(title: String, onBack: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier.size(42.dp).softCard(CircleShape, 6.dp).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
        } else {
            Spacer(Modifier.width(4.dp))
        }
        AnimatedContent(targetState = title, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "title") {
            Text(it, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
        }
    }
}

/** Barre d'onglets flottante : l'onglet actif s'étire en pilule dégradée avec son libellé. */
@Composable
private fun FloatingTabBar(selectedRoute: String?, showLabel: Boolean, onSelect: (String) -> Unit) {
    val brand = LocalBrand.current
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().softCard(RoundedCornerShape(30.dp), 18.dp).padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = tab.route == selectedRoute
                val tint by animateColorAsState(
                    if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, label = "tabTint",
                )
                Row(
                    Modifier
                        .animateContentSize(tween(250))
                        .clip(RoundedCornerShape(50))
                        .then(if (selected) Modifier.background(brand.accent) else Modifier)
                        .clickable { onSelect(tab.route) }
                        .padding(horizontal = if (selected && showLabel) 16.dp else 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(tab.icon, tab.label, tint = tint, modifier = Modifier.size(22.dp))
                    if (selected && showLabel) {
                        Spacer(Modifier.width(8.dp))
                        Text(tab.short, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Rail latéral flottant (tablette, téléphone couché) : même style que la barre du bas. */
@Composable
private fun SideRail(selectedRoute: String?, onSelect: (String) -> Unit) {
    val brand = LocalBrand.current
    Box(
        Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding().padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(76.dp).softCard(RoundedCornerShape(30.dp), 18.dp).padding(6.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEach { tab ->
                val selected = tab.route == selectedRoute
                val tint by animateColorAsState(
                    if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, label = "railTint",
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .animateContentSize(tween(250))
                        .clip(RoundedCornerShape(22.dp))
                        .then(if (selected) Modifier.background(brand.accent) else Modifier)
                        .clickable { onSelect(tab.route) }
                        .padding(vertical = if (selected) 12.dp else 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tab.icon, tab.label, tint = tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(tab.short, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                }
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
