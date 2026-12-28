package com.petpulse.tracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.SeasonalThemeResolver
import com.petpulse.tracker.core.navigation.AiChatRoute
import com.petpulse.tracker.core.navigation.CalendarRoute
import com.petpulse.tracker.core.navigation.MainShellRoute
import com.petpulse.tracker.core.navigation.NotificationSettingsRoute
import com.petpulse.tracker.core.navigation.ShowcaseRoute
import com.petpulse.tracker.core.navigation.SupportRoute
import com.petpulse.tracker.core.notifications.CareEntryPoint
import com.petpulse.tracker.core.notifications.NotificationDeepLink
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.feature.account.AccountViewModel
import com.petpulse.tracker.feature.account.AuthGateScreen
import com.petpulse.tracker.feature.account.AuthLoadingScreen
import com.petpulse.tracker.feature.aichat.AiChatScreen
import com.petpulse.tracker.core.ui.components.DockTab
import com.petpulse.tracker.feature.calendar.CalendarScreen
import com.petpulse.tracker.feature.main.MainAppShell
import com.petpulse.tracker.feature.main.MainAppViewModel
import com.petpulse.tracker.feature.settings.NotificationSettingsScreen
import com.petpulse.tracker.feature.showcase.DesignShowcaseScreen
import com.petpulse.tracker.feature.support.SupportScreen
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import java.time.LocalDate

private data class PendingDeepLink(
    val route: String,
    val threadUuid: String? = null,
    val petUuid: String? = null,
    val nonce: Long = System.nanoTime()
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<PendingDeepLink?>(null)

    override fun onStart() {
        super.onStart()
        EntryPointAccessors.fromApplication(applicationContext, CareEntryPoint::class.java)
            .autoSyncScheduler()
            .onAppForeground()
    }

    override fun onStop() {
        EntryPointAccessors.fromApplication(applicationContext, CareEntryPoint::class.java)
            .autoSyncScheduler()
            .onAppBackground()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)?.let { pendingDeepLink = it }
    }

    private fun extractDeepLink(intent: Intent?): PendingDeepLink? {
        val route = intent?.getStringExtra(NotificationDeepLink.EXTRA_OPEN_ROUTE)?.takeIf { it.isNotBlank() }
            ?: return null
        val threadUuid = intent.getStringExtra(NotificationDeepLink.EXTRA_THREAD_UUID)?.takeIf { it.isNotBlank() }
        val petUuid = intent.getStringExtra(NotificationDeepLink.EXTRA_PET_UUID)?.takeIf { it.isNotBlank() }
        intent.removeExtra(NotificationDeepLink.EXTRA_OPEN_ROUTE)
        intent.removeExtra(NotificationDeepLink.EXTRA_THREAD_UUID)
        intent.removeExtra(NotificationDeepLink.EXTRA_PET_UUID)
        return PendingDeepLink(route = route, threadUuid = threadUuid, petUuid = petUuid)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink = extractDeepLink(intent)

        setContent {
            val mainViewModel: MainAppViewModel = hiltViewModel()
            val accountViewModel: AccountViewModel = hiltViewModel()
            val state by mainViewModel.uiState.collectAsStateWithLifecycle()
            val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (state.userPreferences.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val lifecycleOwner = LocalLifecycleOwner.current
            var today by remember { mutableStateOf(LocalDate.now()) }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val nowDate = LocalDate.now()
                        if (nowDate != today) today = nowDate
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val seasonalOverlay = remember(
                today,
                state.userPreferences.seasonalThemesEnabled,
                state.userPreferences.birthdayThemeEnabled,
                accountState.session.birthDate
            ) {
                SeasonalThemeResolver.resolve(
                    today = today,
                    seasonalThemesEnabled = state.userPreferences.seasonalThemesEnabled,
                    birthdayThemeEnabled = state.userPreferences.birthdayThemeEnabled,
                    accountBirthDateIso = accountState.session.birthDate
                )
            }

            LaunchedEffect(useDarkTheme) {
                val style = if (useDarkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            PetPulseTheme(
                darkTheme = useDarkTheme,
                colorPalette = state.userPreferences.colorPalette,
                hapticsEnabled = state.userPreferences.hapticsEnabled,
                seasonalOverlay = seasonalOverlay
            ) {
                when {
                    !accountState.isSessionLoaded -> {
                        AuthLoadingScreen()
                    }
                    !accountState.session.isAuthenticated -> {
                        AuthGateScreen(
                            state = accountState,
                            onCheckHealth = accountViewModel::checkHealth,
                            onLogin = { url, email, pass ->
                                accountViewModel.login(url, email, pass)
                            },
                            onRegister = { url, email, pass, confirmPass, name ->
                                accountViewModel.register(url, email, pass, confirmPass, name)
                            },
                            onForgotPassword = { url, email, onCodeSent ->
                                accountViewModel.forgotPassword(url, email, onCodeSent)
                            },
                            onResetPassword = { url, email, code, newPass, confirmNewPass, onSuccess ->
                                accountViewModel.resetPassword(url, email, code, newPass, confirmNewPass, onSuccess)
                            },
                            onClearMessages = accountViewModel::clearMessages
                        )
                    }
                    else -> {
                        val navController = rememberNavController()
                        val safePopBack: () -> Unit = {
                            if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                                navController.popBackStack()
                            }
                        }

                        val link = pendingDeepLink
                        LaunchedEffect(link?.nonce) {
                            if (link == null) return@LaunchedEffect
                            when (link.route) {
                                NotificationDeepLink.ROUTE_AI_CHAT -> {
                                    navController.navigate(
                                        AiChatRoute(petUuid = link.petUuid, threadUuid = link.threadUuid)
                                    ) { launchSingleTop = true }
                                }
                                NotificationDeepLink.ROUTE_CALENDAR -> {
                                    navController.navigate(CalendarRoute(petUuid = link.petUuid)) {
                                        launchSingleTop = true
                                    }
                                }
                                NotificationDeepLink.ROUTE_NOTIFICATIONS -> {
                                    navController.navigate(NotificationSettingsRoute) {
                                        launchSingleTop = true
                                    }
                                }
                                NotificationDeepLink.ROUTE_CARE -> {
                                    link.petUuid?.let { mainViewModel.selectPet(it) }
                                    mainViewModel.selectTab(DockTab.CARE)
                                    navController.popBackStack(MainShellRoute, inclusive = false)
                                }
                                NotificationDeepLink.ROUTE_TODAY -> {
                                    link.petUuid?.let { mainViewModel.selectPet(it) }
                                    mainViewModel.selectTab(DockTab.TODAY)
                                    navController.popBackStack(MainShellRoute, inclusive = false)
                                }
                            }
                            pendingDeepLink = null
                        }

                        NavHost(
                            navController = navController,
                            startDestination = MainShellRoute
                        ) {
                            composable<MainShellRoute> {
                                MainAppShell(
                                    viewModel = mainViewModel,
                                    accountViewModel = accountViewModel,
                                    onOpenShowcase = {
                                        navController.navigate(ShowcaseRoute) { launchSingleTop = true }
                                    },
                                    onOpenAiChat = {
                                        navController.navigate(AiChatRoute(petUuid = state.activePet?.uuid)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenCalendar = {
                                        navController.navigate(CalendarRoute(petUuid = state.activePet?.uuid)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenNotificationSettings = {
                                        navController.navigate(NotificationSettingsRoute) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenSupport = { openTickets ->
                                        navController.navigate(SupportRoute(openTicketsTab = openTickets)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable<AiChatRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<AiChatRoute>()
                                AiChatScreen(
                                    onBack = safePopBack,
                                    onOpenSupport = {
                                        navController.navigate(SupportRoute(openTicketsTab = false)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    activePetUuid = route.petUuid ?: state.activePet?.uuid,
                                    initialThreadUuid = route.threadUuid
                                )
                            }
                            composable<CalendarRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<CalendarRoute>()
                                CalendarScreen(
                                    onBack = safePopBack,
                                    onOpenNotifications = {
                                        navController.navigate(NotificationSettingsRoute) {
                                            launchSingleTop = true
                                        }
                                    },
                                    initialPetUuid = route.petUuid
                                )
                            }
                            composable<NotificationSettingsRoute> {
                                NotificationSettingsScreen(onBack = safePopBack)
                            }
                            composable<SupportRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<SupportRoute>()
                                SupportScreen(
                                    onBack = safePopBack,
                                    initialTabTickets = route.openTicketsTab
                                )
                            }
                            composable<ShowcaseRoute> {
                                DesignShowcaseScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}
