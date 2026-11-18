package com.sovereign.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sovereign.profile.UserPersonaModel
import com.sovereign.profile.UserProfilePrefs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateToQuiz: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf(UserProfilePrefs.loadProfile(context)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("תחנת פיקוד והגדרות", textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth()) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("חזרה")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // כרטיס אפיון האישיות הסוברנית
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "אפיון אישיות סוברנית (The Mirror)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "פרופיל פעיל: ${profile.archetypeTitle}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Default.Person, contentDescription = "אישיות")
                        }

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            text = "וקטור עיוורון: ${profile.blindSpotVector}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "מדד חיספוס דיון: ${profile.brutalityLevel}/5 | סוכן נגדי: ${profile.nemesisAgent}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = onNavigateToQuiz,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("עבור מבחן לחץ / עדכן איפיון")
                        }
                    }
                }
            }

            // מקום מוכן מראש לכרטיסי הרחבה עתידיים
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ניהול ספקים ומפתחות API (הרחבה עתידית)",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Right
                            )
                            Text(
                                text = "שליטה במודלים, טוקנים וחיבורי מערכת",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Right
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.Settings, contentDescription = "הגדרות מתקדמות")
                    }
                }
            }
        }
    }
}