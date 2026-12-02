package com.sovereign.board.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.sovereign.SessionLogger
import com.sovereign.board.ui.screens.MainScreen
import com.sovereign.board.ui.screens.MissionLogScreen
import com.sovereign.settings.SettingsScreen
import com.sovereign.settings.PersonaQuizScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var currentScreen by remember { mutableStateOf<Screen>(Screen.Main) }
                    var resumedMission by remember { mutableStateOf<SessionLogger.MissionRecord?>(null) }

                    when (currentScreen) {
                        is Screen.Main -> {
                            MainScreen(
                                onNavigateToSettings = { currentScreen = Screen.Settings },
                                onNavigateToMissionLog = { currentScreen = Screen.MissionLog },
                                resumedMission = resumedMission,
                                onResumedMissionConsumed = { resumedMission = null }
                            )
                        }
                        is Screen.MissionLog -> {
                            MissionLogScreen(
                                onBack = { currentScreen = Screen.Main },
                                onResumeMission = { mission ->
                                    resumedMission = mission
                                    currentScreen = Screen.Main
                                }
                            )
                        }
                        is Screen.Settings -> {
                            SettingsScreen(
                                onBack = { currentScreen = Screen.Main },
                                onNavigateToQuiz = { currentScreen = Screen.Quiz }
                            )
                        }
                        is Screen.Quiz -> {
                            PersonaQuizScreen(
                                onQuizFinished = { currentScreen = Screen.Settings }
                            )
                        }
                    }
                }
            }
        }
    }
}

sealed class Screen {
    object Main : Screen()
    object MissionLog : Screen()
    object Settings : Screen()
    object Quiz : Screen()
}