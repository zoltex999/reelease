package dev.zoltex.reelease.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zoltex.reelease.data.Locales
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.pause.Notifications
import dev.zoltex.reelease.ui.screens.AppsScreen
import dev.zoltex.reelease.ui.screens.HomeScreen
import dev.zoltex.reelease.ui.screens.InstagramScreen
import dev.zoltex.reelease.ui.screens.LanguageScreen
import dev.zoltex.reelease.ui.screens.NotificationAskSheet
import dev.zoltex.reelease.ui.screens.PauseFlow
import dev.zoltex.reelease.ui.screens.PermissionScreen
import dev.zoltex.reelease.ui.screens.SettingsScreen
import dev.zoltex.reelease.ui.screens.WelcomeScreen
import dev.zoltex.reelease.ui.theme.Palette

enum class Route { Language, Welcome, Apps, Permission, Home, Settings, Instagram, LanguageSettings }

private val stackSaver = Saver<MutableState<List<Route>>, List<String>>(
    save = { state -> state.value.map { it.name } },
    restore = { names -> mutableStateOf(names.map(Route::valueOf)) },
)

private val appsSaver = Saver<MutableState<Set<TargetApp>>, List<String>>(
    save = { state -> state.value.map { it.name } },
    restore = { names -> mutableStateOf(names.map(TargetApp::valueOf).toSet()) },
)

@Composable
fun ReeleaseRoot(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val serviceActive by vm.serviceActive.collectAsStateWithLifecycle()
    val serviceEnabled by vm.serviceEnabledNow.collectAsStateWithLifecycle()
    val current = settings
    val currentStats = stats
    if (current == null || currentStats == null) {
        Box(Modifier.fillMaxSize().background(Palette.Bg))
        return
    }
    val context = LocalContext.current
    val activity = LocalActivity.current as FragmentActivity
    var stack by rememberSaveable(saver = stackSaver) {
        mutableStateOf(listOf(if (current.onboardingDone) Route.Home else Route.Language))
    }
    var language by rememberSaveable { mutableStateOf(current.language ?: Locales.deviceDefault()) }
    var selectedApps by rememberSaveable(saver = appsSaver) {
        mutableStateOf(vm.installed.filterValues { it != null }.keys)
    }
    var pauseOpen by rememberSaveable { mutableStateOf(false) }
    var askNotifications by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        askNotifications = false
    }

    fun push(route: Route) {
        stack = stack + route
    }

    fun pop() {
        if (stack.size > 1) stack = stack.dropLast(1)
    }

    fun goHome() {
        stack = listOf(Route.Home)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshService() }

    val onboardingDone by rememberUpdatedState(current.onboardingDone)
    LaunchedEffect(Unit) {
        vm.homeRequest.collect {
            if (onboardingDone) {
                pauseOpen = false
                goHome()
            }
        }
    }

    LaunchedEffect(serviceEnabled, stack.last()) {
        if (serviceEnabled && stack.last() == Route.Permission) {
            vm.completeOnboarding()
            goHome()
        }
    }

    BackHandler(enabled = stack.size > 1 && !pauseOpen && !askNotifications) { pop() }

    val openAccessibility = {
        context.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        AnimatedContent(
            targetState = stack.last(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "route",
        ) { route ->
            when (route) {
                Route.Language -> LanguageScreen(language, { language = it }) {
                    push(Route.Welcome)
                    vm.chooseLanguage(language)
                }
                Route.LanguageSettings -> LanguageScreen(language, { language = it }) {
                    pop()
                    vm.chooseLanguage(language)
                }
                Route.Welcome -> WelcomeScreen { push(Route.Apps) }
                Route.Apps -> AppsScreen(
                    installed = vm.installed,
                    selected = selectedApps,
                    onToggle = { app -> selectedApps = if (app in selectedApps) selectedApps - app else selectedApps + app },
                    onContinue = {
                        vm.selectApps(selectedApps)
                        push(Route.Permission)
                    },
                )
                Route.Permission -> PermissionScreen(openAccessibility)
                Route.Home -> HomeScreen(
                    stats = currentStats,
                    serviceActive = serviceActive,
                    notices = current.changedApps.filter { current.protects(it) && vm.installed[it] != null },
                    onSettings = { push(Route.Settings) },
                    onEnableService = openAccessibility,
                    onDismissNotice = { vm.dismissChanged(it) },
                    modifier = Modifier.alpha(if (pauseOpen || askNotifications) 0.45f else 1f),
                )
                Route.Settings -> SettingsScreen(
                    settings = current,
                    installed = vm.installed,
                    paused = current.isPaused(System.currentTimeMillis()),
                    onBack = ::pop,
                    onInstagram = { push(Route.Instagram) },
                    onToggleApp = { app, on -> vm.setAppEnabled(app, on) },
                    onLanguage = { push(Route.LanguageSettings) },
                    onPause = {
                        goHome()
                        pauseOpen = true
                    },
                )
                Route.Instagram -> InstagramScreen(
                    settings = current,
                    onBack = ::pop,
                    onReelsTab = { vm.setReelsTab(it) },
                    onExplore = { vm.setExplore(it) },
                    onFeedReels = { vm.setFeedReels(it) },
                    onFeedVideosOnly = { vm.setFeedVideosOnly(it) },
                    onDmMode = { vm.setDmMode(it) },
                )
            }
        }

        AnimatedVisibility(
            visible = pauseOpen,
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 4 },
        ) {
            PauseFlow(
                streakDays = currentStats.streakDays,
                authenticate = { onResult -> Biometrics.confirm(activity, onResult) },
                onClose = { pauseOpen = false },
                onConfirm = { minutes, reason ->
                    vm.startPause(minutes, reason)
                    pauseOpen = false
                    if (!current.notificationAsked && !Notifications.canPost(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        vm.markNotificationAsked()
                        askNotifications = true
                    }
                },
            )
        }

        AnimatedVisibility(
            visible = askNotifications,
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 4 },
        ) {
            NotificationAskSheet(
                onAllow = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                onLater = { askNotifications = false },
            )
        }
    }
}
