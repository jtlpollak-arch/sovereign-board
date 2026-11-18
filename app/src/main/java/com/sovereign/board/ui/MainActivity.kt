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
import com.sovereign.board.ui.screens.MainScreen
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
                    // ניהול מצב המסכים (State Machine פשוט ונקי)
                    var currentScreen by remember { mutableStateOf<Screen>(Screen.Main) }

                    when (currentScreen) {
                        is Screen.Main -> {
                            MainScreen(
                                onNavigateToSettings = { currentScreen = Screen.Settings }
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

// הגדרת מסכי האפליקציה בניווט
sealed class Screen {
    object Main : Screen()
    object Settings : Screen()
    object Quiz : Screen()
}