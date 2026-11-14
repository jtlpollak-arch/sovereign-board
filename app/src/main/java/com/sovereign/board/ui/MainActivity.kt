package com.sovereign.board.ui

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import com.sovereign.SovereignEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SovereignMainScreen()
                }
            }
        }
    }
}

data class AgentItem(val key: String, val title: String, val description: String, val details: String = "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SovereignMainScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sovereign_prefs", Context.MODE_PRIVATE) }
    val clipboardManager = LocalClipboardManager.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
    var scenario by remember { mutableStateOf(prefs.getString("scenario", "") ?: "") }
    var statusMessage by remember { mutableStateOf("") }
    var activeInfoAgent by remember { mutableStateOf<AgentItem?>(null) }
    var boardResult by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var copyStatus by remember { mutableStateOf("") }

    // ניהול מצב משחק המלחמה (Campaign State)
    var campaignHistory by remember { mutableStateOf("") }
    var fieldFeedback by remember { mutableStateOf("") }
    var turnNumber by remember { mutableStateOf(1) }

    val coroutineScope = rememberCoroutineScope()

    val agents = listOf(
        AgentItem(
            "01_machiavellian",
            "\u200Fמקיאוולי (ריאליזם וכוח)",
            "הבנת יחסי כוח, אינטרסים קרים וריאליזם פוליטי.",
            "ניקולו מקיאוולי (1469–1527). אישיות: פגמטי, חד הבחנה, אנליסט ציני של טבע האדם וממציא הריאליזם המדיני המודרני."
        ),
        AgentItem(
            "02_stoic",
            "\u200Fסטואיקן (שליטה פנימית ואיתנות)",
            "ניהול רגשי, הפרדה בין שליטה לאי-שליטה וחוסן מנטלי.",
            "מרקוס אורליוס (121–180 לספירה). אישיות: קור רוח איתן, משמעת עצמית מוחלטת."
        ),
        AgentItem(
            "03_shadow",
            "\u200Fעבודת הצל (גבולות וריצוי)",
            "חשיפת דפוסים לא מודעים, ריצוי יתר והגנה על גבולות.",
            "קארל יונג ופסיכולוגיית המעמקים (1875–1961)."
        ),
        AgentItem(
            "04_suntzu",
            "\u200Fסון טסו (תחבולה ותמרון)",
            "הכרעה ללא קרב, עקיפה והתאמה לתנאי השטח.",
            "סון טסו (המאה ה-5 לפנה״ס)."
        ),
        AgentItem(
            "05_caesar",
            "\u200Fיוליוס קיסר (מתקפה נחרצת)",
            "הכרעה מהירה, נטילת יוזמה וחציית הרוביקון.",
            "גאיוס יוליוס קיסר (100–44 לפנה״ס)."
        ),
        AgentItem(
            "06_hannibal",
            "\u200Fחניבעל (אסימטריה והפוך על הפוך)",
            "שימוש בעודף הביטחון של היריב כמלכודת נגדו.",
            "חניבעל ברקה (247–183 לפנה״ס)."
        ),
        AgentItem(
            "07_subutai",
            "\u200Fסובוטאי (לוגיסטיקה ומבנה מערכתי)",
            "מיפוי מרחבי, תזמון מדויק וניהול מערכות מורכבות.",
            "סובוטאי בהאדור (1175–1248)."
        ),
        AgentItem(
            "08_belisarius",
            "\u200Fבליסאריוס (הישרדות אדפטיבית)",
            "בלמת כוחות עדיפים דרך הגנה גמישה ותחכום.",
            "פלביוס בליסאריוס (505–565 לספירה)."
        ),
        AgentItem(
            "09_scipio",
            "\u200Fסקיפיו אפריקנוס (חדשנות רדיקלית)",
            "שינוי חוקי המשחק והפתעת היריב בצעד בלתי צפוי לחלוטין.",
            "פובליוס קורנליוס סקיפיו אפריקנוס (236–183 לפנה״ס)."
        ),
        AgentItem(
            "10_devil_advocate",
            "\u200Fפרקליט השטן (Black Swan)",
            "איתור סיכוני קיצון, עיוורון מערכתי ותרחישי אסון.",
            "מסורת היסטורית ופילוסופיית סיכון מודרנית."
        ),
        AgentItem(
            "11_chairman",
            "\u200Fיו\"ר המועצה (סינתזה והחלטה)",
            "גיבוש שורה תחתונה חדה, אופרטיבית ונטולת פשרות.",
            "הארכיטיפ הסוברני העליון החותך את הדיבייט ונותן בוקס למרכז המסה."
        )
    )

    val selectedAgents = remember { mutableStateMapOf<String, Boolean>().apply { agents.forEach { put(it.key, false) } } }

    fun applyPreset(keys: List<String>) {
        agents.forEach { agent ->
            selectedAgents[agent.key] = keys.contains(agent.key)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "מועצת הריבון (Sovereign Board)",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Right,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                prefs.edit().putString("api_key", it).apply()
            },
            label = { Text("מפתח Gemini API") },
            textStyle = TextStyle(textAlign = TextAlign.Right),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = scenario,
            onValueChange = {
                scenario = it
                prefs.edit().putString("scenario", it).apply()
            },
            label = { Text("התרחיש או הדילמה האסטרטגית") },
            textStyle = TextStyle(textAlign = TextAlign.Right),
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
        )

        Text(
            text = "קומבינציות אסטרטגיות מהירות:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Right,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InputChip(
                selected = false,
                onClick = { applyPreset(listOf("04_suntzu", "06_hannibal", "07_subutai", "09_scipio")) },
                label = { Text("🛡️ אסטרטגיה ותמרון") }
            )
            InputChip(
                selected = false,
                onClick = { applyPreset(listOf("01_machiavellian", "02_stoic", "11_chairman")) },
                label = { Text("⚖️ כוח וריאליזם") }
            )
            InputChip(
                selected = false,
                onClick = { applyPreset(listOf("03_shadow", "08_belisarius", "10_devil_advocate")) },
                label = { Text("⚠️ משברים וקיצון") }
            )
            InputChip(
                selected = false,
                onClick = { applyPreset(listOf("05_caesar", "04_suntzu", "11_chairman")) },
                label = { Text("⚡ טריו מבצעי") }
            )
            InputChip(
                selected = false,
                onClick = { applyPreset(agents.map { it.key }) },
                label = { Text("🔥 מועצה מלאה") }
            )
            InputChip(
                selected = false,
                onClick = { applyPreset(emptyList()) },
                label = { Text("❌ נקה הכל") }
            )
        }

        Text(
            text = "בחר את חברי המועצה לדיון:",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Right,
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(agents) { agent ->
                val isSelected = selectedAgents[agent.key] ?: false
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { selectedAgents[agent.key] = it }
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = agent.title,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = agent.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(onClick = { activeInfoAgent = agent }) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = "מידע נוסף",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // שורת עדכון סטטוס עם רקע בולט ומודגש
        if (statusMessage.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Text(
                    text = statusMessage,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Right,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth()
                )
            }
        }

        Button(
            onClick = {
                if (apiKey.isBlank() || scenario.isBlank()) {
                    statusMessage = "נא להזין מפתח API ותרחיש."
                    return@Button
                }

                val selectedKeys = selectedAgents.filter { it.value }.keys.toList()
                if (selectedKeys.isEmpty()) {
                    statusMessage = "נא לבחור לפחות סוכן אחד או קומבינציה."
                    return@Button
                }

                turnNumber = 1
                campaignHistory = scenario
                isLoading = true
                statusMessage = "מפעיל את מועצת הריבון (סיבוב 1)..."

                val currentHistory = campaignHistory
                coroutineScope.launch(Dispatchers.IO) {
                    try {
                        val result = SovereignEngine.runBoard(currentHistory, selectedKeys, apiKey) { liveStatus ->
                            mainHandler.post {
                                statusMessage = liveStatus
                            }
                        }
                        withContext(Dispatchers.Main) {
                            boardResult = result
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            statusMessage = "שגיאה בריצה: ${e.message}"
                        }
                    } finally {
                        withContext(Dispatchers.Main) {
                            isLoading = false
                        }
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isLoading) "המועצה דנה כעת... (נא להמתין)" else "הפעַל את מועצת הריבון")
        }
    }

    // חלון מידע קופץ (Dialog) בלחיצה על סימן הקריאה
    if (activeInfoAgent != null) {
        AlertDialog(
            onDismissRequest = { activeInfoAgent = null },
            confirmButton = {
                TextButton(onClick = { activeInfoAgent = null }) {
                    Text("סגור")
                }
            },
            title = {
                Text(
                    text = activeInfoAgent!!.title,
                    textAlign = TextAlign.Right,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = activeInfoAgent!!.description,
                        textAlign = TextAlign.Right,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeInfoAgent!!.details,
                        textAlign = TextAlign.Right,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    // חלון תוצאת יו"ר המועצה (כולל כפתור העתקה ואפשרות להמשך סיבוב - משחק מלחמה)
    if (boardResult != null) {
        AlertDialog(
            onDismissRequest = { boardResult = null },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        clipboardManager.setText(AnnotatedString(boardResult!!))
                        copyStatus = "הועתק ללוח בהצלחה!"
                    }) {
                        Text("📋 העתק ללוח")
                    }

                    TextButton(onClick = {
                        boardResult = null
                        copyStatus = ""
                        turnNumber = 1
                        campaignHistory = ""
                    }) {
                        Text("סיום קמפיין")
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = "🏛️ וורדיקט יו\"ר המועצה (סיבוב $turnNumber)",
                        textAlign = TextAlign.Right,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (copyStatus.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = copyStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Right
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        LazyColumn(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Text(
                                    text = boardResult!!,
                                    textAlign = TextAlign.Right,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = fieldFeedback,
                            onValueChange = { fieldFeedback = it },
                            label = { Text("עדכן מה קרה בשטח (תגובת הצד השני/השוק)...") },
                            textStyle = TextStyle(textAlign = TextAlign.Right),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                        )

                        Button(
                            onClick = {
                                if (fieldFeedback.isBlank()) return@Button

                                campaignHistory = "$campaignHistory\n\n=== תגובת השטח לסיבוב $turnNumber ===\n$fieldFeedback\n\n=== וורדיקט יו\"ר המועצה ===\n$boardResult"
                                turnNumber++
                                val currentHistory = campaignHistory
                                val selectedKeys = selectedAgents.filter { it.value }.keys.toList()

                                boardResult = null
                                fieldFeedback = ""
                                copyStatus = ""
                                isLoading = true
                                statusMessage = "מפעיל את סיבוב $turnNumber של המערכה..."

                                coroutineScope.launch(Dispatchers.IO) {
                                    try {
                                        val result = SovereignEngine.runBoard(currentHistory, selectedKeys, apiKey) { liveStatus ->
                                            mainHandler.post {
                                                statusMessage = liveStatus
                                            }
                                        }
                                        withContext(Dispatchers.Main) {
                                            boardResult = result
                                        }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.Main) {
                                            statusMessage = "שגיאה בריצה: ${e.message}"
                                        }
                                    } finally {
                                        withContext(Dispatchers.Main) {
                                            isLoading = false
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("🔄 המשך סיבוב מערכה (Turn הבא)")
                        }
                    }
                }
            }
        )
    }
}