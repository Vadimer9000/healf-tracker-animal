package com.petpulse.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.navigation.AiChatRoute
import com.petpulse.tracker.core.navigation.MainShellRoute
import com.petpulse.tracker.core.navigation.ShowcaseRoute
import com.petpulse.tracker.core.notifications.CareEntryPoint
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.feature.aichat.AiChatScreen
import com.petpulse.tracker.feature.main.MainAppShell
import com.petpulse.tracker.feature.main.MainAppViewModel
import com.petpulse.tracker.feature.showcase.DesignShowcaseScreen
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        EntryPointAccessors.fromApplication(applicationContext, CareEntryPoint::class.java)
            .autoSyncScheduler()
            .onAppForeground()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val mainViewModel: MainAppViewModel = hiltViewModel()
            val state by mainViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (state.userPreferences.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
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
                hapticsEnabled = state.userPreferences.hapticsEnabled
            ) {
                val navController = rememberNavController()
                NavHost(
                    navController = navController,
                    startDestination = MainShellRoute
                ) {
                    composable<MainShellRoute> {
                        MainAppShell(
                            viewModel = mainViewModel,
                            onOpenShowcase = { navController.navigate(ShowcaseRoute) },
                            onOpenAiChat = { navController.navigate(AiChatRoute) }
                        )
                    }
                    composable<AiChatRoute> {
                        AiChatScreen(
                            onBack = { navController.popBackStack() },
                            activePetUuid = state.activePet?.uuid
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
