package com.sovereign.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sovereign.profile.PersonaQuizEngine
import com.sovereign.profile.UserProfilePrefs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonaQuizScreen(
    onQuizFinished: () -> Unit
) {
    val context = LocalContext.current

    // טעינת הפרופיל השמור מהמכשיר
    val savedProfile = remember { UserProfilePrefs.loadProfile(context) }

    // טעינה ונרמול של הוקטור הנבחר כך שיתאים בדיוק למפתחות הרדיו-בוטן
    var selectedVector by remember {
        val loaded = savedProfile?.archetypeTitle ?: "aggressive_caesar"
        val normalized = if (loaded.contains("stoic") || loaded.contains("סטואיקן")) {
            "stoic_silent"
        } else {
            "aggressive_caesar"
        }
        mutableStateOf(normalized)
    }

    var userRationale by remember {
        mutableStateOf(savedProfile?.userRationale ?: "")
    }

    var brutalityLevel by remember {
        mutableStateOf(savedProfile?.brutalityLevel?.toFloat() ?: 3f)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("מבחן לחץ תודעתי (The Mirror Quiz)", textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth()) }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "דילמת פתיחה: יריב עשוי לפגוע במוניטין שלך בפומבי.",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "בחר את האינסטינקט המיידי שלך תחת אש:",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // אפשרויות בחירה (וקטורים)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text("מכת נגד אגרסיבית מיד (קיסר / לוחם)", textAlign = TextAlign.Right)
                            RadioButton(
                                selected = selectedVector == "aggressive_caesar",
                                onClick = { selectedVector = "aggressive_caesar" }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text("דממה אסטרטגית והמתנה שהיריב יפול לבד (סטואיקן)", textAlign = TextAlign.Right)
                            RadioButton(
                                selected = selectedVector == "stoic_silent",
                                onClick = { selectedVector = "stoic_silent" }
                            )
                        }
                    }
                }
            }

            // שדה נימוק חופשי
            item {
                OutlinedTextField(
                    value = userRationale,
                    onValueChange = { userRationale = it },
                    label = { Text("הסבר במשפט אחד את ההיגיון מאחורי הבחירה...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Right)
                )
            }

            // סליידר מדד חיספוס
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "מדד חיספוס הדיון במועצה: ${brutalityLevel.toInt()}/5",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = brutalityLevel,
                        onValueChange = { brutalityLevel = it },
                        valueRange = 1f..5f,
                        steps = 3
                    )
                }
            }

            // כפתור שמירה וסיום
            item {
                Button(
                    onClick = {
                        val vectors = listOf(selectedVector)
                        val updatedProfile = PersonaQuizEngine.evaluateQuiz(
                            vectors,
                            userRationale,
                            brutalityLevel.toInt()
                        )
                        // כפיית שמירת הוקטור הנבחר במדויק מבלי שהמנוע ידרוס אותו
                        updatedProfile.archetypeTitle = selectedVector

                        UserProfilePrefs.saveProfile(context, updatedProfile)
                        onQuizFinished()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("שמור פרופיל ועדכן את המועצה")
                }
            }
        }
    }
}