package com.sovereign.board.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sovereign.SovereignEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AgentItem(
    val key: String,
    val title: String,
    val period: String,
    val quote: String,
    val description: String,
    val whyChooseMe: String,
    val practicalDetails: String,
    val wikiUrl: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onNavigateToSettings: () -> Unit) {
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
            key = "01_machiavellian",
            title = "מקיאוולי",
            period = "1469–1527",
            quote = "מוטב להיות נערץ מאשר נאהב, אך לעולם לא שנוא.",
            description = "ריאליזם קר, מאבקי כוח ואינטרסים פוליטיים סמויים.",
            whyChooseMe = "כי בעולם האמיתי סנטימנטים הם פריבילגיה של המפסידים. אני מסיר את מסכות המוסר ומראה לך היכן פועלים כוח ותמריצים קרים.",
            practicalDetails = "ניתוח כדאיות קר, זיהוי מוקדי השליטה האמיתיים ופעולה נטולת פשרות לשם יציבות ושליטה מוחלטת.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%A0%D7%99%D7%A7%D7%95%D7%9C%D7%95_%D7%9E%D7%A7%D7%99%D7%90%D7%95%D7%95%D7%9C%D7%99"
        ),
        AgentItem(
            key = "02_stoic",
            title = "סטואיקן (מרקוס אורליוס)",
            period = "121–180 לספירה",
            quote = "יש לך כוח על המוח שלך – לא אירועים חיצוניים.",
            description = "ניהול רגשי, הפרדה בין שליטה לאי-שליטה וחוסן מנטלי.",
            whyChooseMe = "כי הרעש מסביב והפאניקה שלך הם הנשק הגדול של היריב. אני בונה לך חומת מגן מנטלית ששומרת עליך צלול בלב משברים.",
            practicalDetails = "ניהול משברים בקור רוח, תכנון מגננה תודעתית וקבלת החלטות מבצעיות מתוך סגירות מנטלית מוחלטת.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%9E%D7%A8%D7%A7%D7%95%D7%A1_%D7%90%D7%95%D7%A8%D7%9C%D7%99%D7%95%D7%A1"
        ),
        AgentItem(
            key = "03_shadow",
            title = "עבודת הצל (קארל יונג)",
            period = "1875–1961",
            quote = "עד שתהפוך את הלא-מודע למודע, הוא ינהל את חייך ואתה תקרא לזה גורל.",
            description = "חשיפת דפוסים לא מודעים, ריצוי יתר והגנה על גבולות.",
            whyChooseMe = "כי האויב המסוכן ביותר יושב בראש שלך בדמות הצורך לרצות. אני חושף באכזריות את הדפוסים שבהם אתה מחבל לעצמך בסיכויים.",
            practicalDetails = "איתור מנגנוני ריצוי עצמיים, זיהוי נקודות שבהן המבנה הנפשי קורס תחת לחץ, והקמת גבולות נוקשים.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%A7%D7%A8%D7%9C_%D7%92%D7%95%D7%A1%D7%98%D7%91_%D7%99%D7%95%D7%A0%D7%92"
        ),
        AgentItem(
            key = "04_suntzu",
            title = "סון טסו",
            period = "המאה ה-5 לפנה״ס",
            quote = "המלחמה המעולה ביותר היא זו ששוברת את אסטרטגיית האויב עוד בטרם פגש את צבאך.",
            description = "הכרעה ללא קרב, עקיפה והתאמה לתנאי השטח.",
            whyChooseMe = "כי המטרה העליונה היא שבירת אסטרטגיית היריב עוד בטרם ירה כדור, באפס חיכוך ובמקסימום נצילות משאבים.",
            practicalDetails = "שימוש בנקודות התורפה של היריב נגדו, הסטת מוקד הכובד והכרעה מהירה ללא מלחמות התשה.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%A1%D7%95%D7%9F_%D7%98%D7%A1%D7%95"
        ),
        AgentItem(
            key = "05_caesar",
            title = "יוליוס קיסר",
            period = "100–44 לפנה״ס",
            quote = "הפור נפל (Alea iacta est).",
            description = "הכרעה מהירה, נטילת יוזמה וחציית הרוביקון.",
            whyChooseMe = "כי היסוס הוא גזר דין מוות אסטרטגי. כשכולם ממליצים להמתין, אני נותן פקודה לחצות את הרוביקון וליצור מומנטום מוחץ.",
            practicalDetails = "זיהוי חלונות הזדמנויות צרים, ריכוז מאמץ התקפי פתאומי וכתיבת חוקי המשחק תוך כדי תנועה.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%99%D7%95%D7%9C%D7%99%D7%95%D7%A1_%D7%A7%D7%99%D7%A1%D7%A8"
        ),
        AgentItem(
            key = "06_hannibal",
            title = "חניבעל ברקה",
            period = "247–183 לפנה״ס",
            quote = "אנו נמצא דרך, או ניצור אחת.",
            description = "שימוש בעודף הביטחון של היריב כמלכודת נגדו.",
            whyChooseMe = "כי הביטחון העצמי המופרז של היריב הוא הבור הפתוח שאליו אפיל אותו. אני הופך את חוזקותיו למלכודת המוות שלו.",
            practicalDetails = "בניית מלכודות כיתור אסימטריות, הונאה מרחבית ושימוש בציפיות היריב נגדו עד לקריסתו.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%97%D7%A0%D7%99%D7%91%D7%A2%D7%9C"
        ),
        AgentItem(
            key = "07_subutai",
            title = "סובוטאי בהאדור",
            period = "1175–1248",
            quote = "המנצח אינו זה שצועק חזק יותר, אלא זה שהלוגיסטיקה והתזמון שלו מדויקים כשעון שוויצרי.",
            description = "מיפוי מרחבי, תזמון מדויק וניהול מערכות מורכבות.",
            whyChooseMe = "כי אסטרטגיה בלי לוגיסטיקה היא פנטזיה. אני מתכנן את המערכת כמו שעון שוויצרי שבו כל גלגל שיניים פועע באלפית השנייה.",
            practicalDetails = "מיפוי מרחבי וזמנים, ניהול מורכבויות חוצות-מערכות ובדיקת עמידות המבנה תחת עומסים.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%A1%D7%95%D7%91%D7%95%D7%98%D7%90%D7%99"
        ),
        AgentItem(
            key = "08_belisarius",
            title = "פלביוס בליסאריוס",
            period = "505–565 לספירה",
            quote = "כשהכוח בידי האויב, המוח והתחכום הם החומות היחידות שנותרו עומדות.",
            description = "בלמת כוחות עדיפים דרך הגנה גמישה ותחכום.",
            whyChooseMe = "כי אתה בנחיתות מספרית וצריך לבלום ענקים באמצעות אלסטיות מחשבתית ועמידה עיקשת.",
            practicalDetails = "הנדסת פתרונות הגנה תחת לחץ אדיר, שחיקת היריב והמצאת טקטיקות תוך כדי תנועה.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%91%D7%9C%D7%99%D7%A1%D7%90%D7%A8%D7%99%D7%95%D7%A1"
        ),
        AgentItem(
            key = "09_scipio",
            title = "סקיפיו אפריקנוס",
            period = "236–183 לפנה״ס",
            quote = "מי שממציא את כללי המשחק מחדש בלב טריטוריית האויב, כבר ניצח.",
            description = "שינוי חוקי המשחק והפתעת היריב בצעד בלתי צפוי לחלוטין.",
            whyChooseMe = "כי המשחק הישן אבוד ואתה חייב לשנות את הכללים לחלוטין כדי להפתיע מי שחושב שהוא בלתי מנוצח.",
            practicalDetails = "פיתוח מהלכים רדיקליים בלתי צפויים, לימוד מעמיק של חולשות המערכת ונחיתה בליבת טריטוריית היריב.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%A1%D7%A7%D7%99%D7%A4%D7%99%D7%95_%D7%90%D7%A4%D7%A8%D7%99%D7%A7%D7%A0%D7%95%D7%A1"
        ),
        AgentItem(
            key = "10_devil_advocate",
            title = "פרקליט השטן (Black Swan)",
            period = "מסורת היסטורית וסיכון מודרני",
            quote = "כל קונצנזוס הוא קונספציה קטלנית הממתינה לרגע ההתפוצצות.",
            description = "איתור סיכוני קיצון, עיוורון מערכתי ותרחישי אסון.",
            whyChooseMe = "כי כולם בחדר מרוצים מדי ויש קונצנזוס מסוכן. אני מגיע כדי לקרוע לגזרים את הנחות היסוד ולהציל אותך מאסון.",
            practicalDetails = "בדיקת מתח אכזרית (Stress Testing), איתור נקודות שבירה נסתרות ותרחישי קיצון מערכתיים.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%A4%D7%A8%D7%A7%D7%9C%D7%99%D7%98_%D7%94%D7%A9%D7%98%D7%9F"
        ),
        AgentItem(
            key = "11_chairman",
            title = "יו\"ר המועצה",
            period = "הארכיטיפ הסוברני העליון",
            quote = "הדיבייט נועד לשרת את ההכרעה, לא להחליף אותה. חתוך עכשיו.",
            description = "גיבוש שורה תחתונה חדה, אופרטיבית ונטולת פשרות.",
            whyChooseMe = "כי דיונים בלי החלטה הם בזבוז זמן. אני חותך את הרעש, ממזג את הקולות ונותן לך בוקס מדויק למרכז המסה.",
            practicalDetails = "סינתזה אדברסרית אבסולوتית, ניסוח קו אופרטיבי יחיד ויצירת מתווה פעולה מדויק של עשה ואל תעשה.",
            wikiUrl = ""
        ),
        AgentItem(
            key = "12_manipulator",
            title = "מניפולטור עליון",
            period = "השראת מילטון ('סניגורו של השטן')",
            quote = "היהירות היא החטא האהוב עלי ביותר – היא מלבישה כל מעשה נבלה באצטלה של צדקה.",
            description = "הנדסת תודעה, פיתוי מערכתי וניצול רציונליזציות.",
            whyChooseMe = "כי הניצחון האמיתי מוגש לך על מגש של כסף על ידי היריב עצמו. אני מכוון אותך איך לגרום לו להילחם בשבילך.",
            practicalDetails = "זיהוי נקודות תורפה פסיכולוגיות, ניצול הצורך של הצד השני בצידוקים מוסריים והכוונת צעדים סמויים.",
            wikiUrl = "https://he.wikipedia.org/wiki/%D7%9E%D7%9C%D7%9B%D7%95%D7%93%D7%AA_%D7%9C%D7%A4%D7%A8%D7%A7%D7%9C%D7%99%D7%98"
        )
    )

    val selectedAgents = remember { mutableStateMapOf<String, Boolean>().apply { agents.forEach { put(it.key, false) } } }

    fun applyPreset(keys: List<String>) {
        agents.forEach { agent ->
            selectedAgents[agent.key] = keys.contains(agent.key)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Text(text = "מועצת הריבון (Sovereign Board)", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "הגדרות ופרופיל אישי"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                    onClick = { applyPreset(listOf("05_caesar", "04_suntzu", "11_chairman", "12_manipulator")) },
                    label = { Text("⚡ טריו מבצעי ומניפולציה") }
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
                                    text = "${agent.title} (${agent.period})",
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
                    Column {
                        Text(
                            text = activeInfoAgent!!.title,
                            textAlign = TextAlign.Right,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "תקופת נוכחות: ${activeInfoAgent!!.period}",
                            textAlign = TextAlign.Right,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 400.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "💬 \"${activeInfoAgent!!.quote}\"",
                                textAlign = TextAlign.Right,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "למה לבחור בי?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Right
                        )
                        Text(
                            text = activeInfoAgent!!.whyChooseMe,
                            textAlign = TextAlign.Right,
                            style = MaterialTheme.typography.bodySmall
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "מאפיינים מעשיים:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Right
                        )
                        Text(
                            text = activeInfoAgent!!.practicalDetails,
                            textAlign = TextAlign.Right,
                            style = MaterialTheme.typography.bodySmall
                        )

                        // הצגת כפתור ויקיפדיה רק אם קיים קישור פעיל לדמות
                        if (activeInfoAgent!!.wikiUrl.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(activeInfoAgent!!.wikiUrl))
                                    context.startActivity(intent)
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("📖וויקיפדיה")
                            }
                        }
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
}