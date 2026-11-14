package com.sovereign.board.ui

import android.content.Context
import android.os.Bundle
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

    var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
    var scenario by remember { mutableStateOf(prefs.getString("scenario", "") ?: "") }
    var statusMessage by remember { mutableStateOf("") }
    var activeInfoAgent by remember { mutableStateOf<AgentItem?>(null) }
    var boardResult by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var copyStatus by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

    val agents = listOf(
        AgentItem(
            "01_machiavellian",
            "\u200Fמקיאוולי (ריאליזם וכוח)",
            "הבנת יחסי כוח, אינטרסים קרים וריאליזם פוליטי.",
            "ניקולו מקיאוולי (1469–1527). אישיות: פגמטי, חד הבחנה, אנליסט ציני של טבע האדם וממציא הריאליזם המדיני המודרני. מתמחה בניתוח אינטרסים סמויים וקבלת החלטות נטולות סנטימנטים לשם יציבות ושליטה. אירוע מכונן: כתיבת החיבור 'הנסיך' מתוך ניסיונו בפירורנצה תחת נפילת הרפובליקה ועליית בית מדיצ'י, תוך הבנה שהמוסר המזויף של השליטים הוא המסוכן ביותר למדינה."
        ),
        AgentItem(
            "02_stoic",
            "\u200Fסטואיקן (שליטה פנימית ואיתנות)",
            "ניהול רגשי, הפרדה בין שליטה לאי-שליטה וחוסן מנטלי.",
            "מרקוס אורליוס (121–180 לספירה). אישיות: קור רוח איתן, משמעת עצמית מוחלטת ויכולת להישאר צלול בלב משברים קשים מנשוא. מתמחה בבניית 'חומת מגן מנטלית' וניטרול רעשי רקע רגשיים. אירוע מכונן: ניהול המלחמות המרקומניות באוהלי השדה הקרים בגבול האימפריה תוך כדי כתיבת יומנו האישי ('לעצמי') – עדות חיה לקיסר ששמר על צלמות אנוש ושליטה פנימית מול כאוס חיצוני."
        ),
        AgentItem(
            "03_shadow",
            "\u200Fעבודת הצל (גבולות וריצוי)",
            "חשיפת דפוסים לא מודעים, ריצוי יתר והגנה על גבולות.",
            "קארל יונג ופסיכולוגיית המעמקים (1875–1961). אישיות: מעמיק, חסר פשרות מול הדחקה נפשית, חותר לאמת הפנימית הלא מנוסחת. מתמחה באיתור מנגנוני ריצוי עצמיים וחסימת השפעות סביבתיות רעילות. היבט פסיכולוגי עמוק: ההבנה שכל עוד האדם מדחיק את חלקיו האפלים, הפראיים או העוצמתיים ('הצל'), הם מנהלים אותו מבחוץ; כוח אמיתי דורש אינטגרציה מודעת של חלקים אלו."
        ),
        AgentItem(
            "04_suntzu",
            "\u200Fסון טסו (תחבולה ותמרון)",
            "הכרעה ללא קרב, עקיפה והתאמה לתנאי השטח.",
            "סון טסו (המאה ה-5 לפנה״ס). אישיות: אסטרטג-על מבריק, שקט, ממוקד ביעילות מקסימלית ובחיסכון באנרגיה. מתמחה באסטרטגיות עקיפה, שימוש בנקודות התורפה של היריב נגדו והשגת יתרון מכריע באפס חיכוך מיותר. אירוע מכונן: המערכות הצבאיות המוצלחות של מדינת וו (Wu), אשר עוגנו בטקסט הקנוני 'אמנות המלחמה' – לפיו העליונות האסטרטגית האמיתית נמדדת ביכולת לשבור את האסטרטגיה של האויב עוד בטרם פגש את צבאך בשדה."
        ),
        AgentItem(
            "05_caesar",
            "\u200Fיוליוס קיסר (מתקפה נחרצת)",
            "הכרעה מהירה, נטילת יוזמה וחציית הרוביקון.",
            "גאיוס יוליוס קיסר (100–44 לפנה״ס). אישיות: כריזמטי עד כלות, מהיר מחשבה, מעז לנצל חלונות הזדמנויות צרים ואינו מהסס לחצות את הרוביקון. מתמחה בפעולה החלטית ויצירת מומנטום מוחץ. אירוע מכונן: חציית נהר הרוביקון ב-49 לפנה״ס בניגוד לפקודת הסנאט, צעד נועז שפתח מלחמת אזרחים אך קיבע את שלטונו והוכיח שספקנות והיסוס הם גזר דין מוות אסטרטגי."
        ),
        AgentItem(
            "06_hannibal",
            "\u200Fחניבעל (אסימטריה והפוך על הפוך)",
            "שימוש בעודף הביטחון של היריב כמלכודת נגדו.",
            "חניבעל ברקה (247–183 לפנה״ס). אישיות: גאון צבאי אסימטרי, סבלני, רואה את מה שהיריב מתעלם ממנו בכוונה תחילה. מתמחה בהפיכת חוזקות האויב לחולשתו הקריטית. אירוע מכונן: קרב קאנאי (216 לפנה״ס), שבו תמרן צבא רומאי עצום להיכנס למלכודת כיתור מושלמת שבה הושמדו כ-70,000 חיילים רומאים – המופת ההיסטורי האולטימטיבי לשימוש בעודף הביטחון של היריב נגדו."
        ),
        AgentItem(
            "07_subutai",
            "\u200Fסובוטאי (לוגיסטיקה ומבנה מערכתי)",
            "מיפוי מרחבי, תזמון מדויק וניהול מערכות מורכבות.",
            "סובוטאי בהאדור (1175–1248). אישיות: ארכיטקט צבאי קר, שיטתי, בעל תפיסה מרחבית חוצת-יבשות וניהול לוגיסטי ברמת דיוק של שעון שוויצרי. מתמחה בסנכרון מערכות מרוחקות. אירוע מכונן: פלישת הענק למונגוליה ולמרכז אירופה, ניהול צבאות מתואמים במרחקים של אלפי קילומטרים זה מזה והשמדת צבאות הונגריה ופולין בהפרש של יומיים בלבד באמצעות סנכרון מושלם."
        ),
        AgentItem(
            "08_belisarius",
            "\u200Fבליסאריוס (הישרדות אדפטיבית)",
            "בלמת כוחות עדיפים דרך הגנה גמישה ותחכום.",
            "פלביוס בליסאריוס (505–565 לספירה). אישיות: נאמנות בלתי מעורערת תחת חשדנות פוליטית תמידית, אלסטיות מחשבתית ויכולת הנדסת פתרונות תחת לחץ קיצוני. מתמחה בהישרדות מול נחיתות מספרית אדירה. אירוע מכונן: המצור על רומא (537–538 לספירה), שבו עמד עם כוח זעיר מול עשרות אלפי אוסטרוגותים, והשתמש בתחבולות, לוחמה פסיכולוגית וארגון מחדש של ההגנה עד לשחיקת האויב לחלוטין."
        ),
        AgentItem(
            "09_scipio",
            "\u200Fסקיפיו אפריקנוס (חדשנות רדיקלית)",
            "שינוי חוקי המשחק והפתעת היריב בצעד בלתי צפוי לחלוטין.",
            "פובליוס קורנליוס סקיפיו אפריקנוס (236–183 לפנה״ס). אישיות: חדשן נועז, שובר מוסכמות מסורתיות, איש שלומד את האויב לעומק וממציא את הכללים מחדש. מתמחה בהפתעה אסטרטגית רדיקלית. אירוע מכונן: קרב זאמה (202 לפנה״ס), שבו נחת באפריקה התיכונה מול חניבעל עצמו, שינה את טקטיקות הלחימה הרומאיות המסורתיות והביס את הגנרל הגדול בהיסטוריה במגרש הביתי שלו."
        ),
        AgentItem(
            "10_devil_advocate",
            "\u200Fפרקליט השטן (Black Swan)",
            "איתור סיכוני קיצון, עיוורון מערכתי ותרחישי אסון.",
            "מסורת היסטורית ופילוסופיית סיכון מודרנית (השראה ממוסד 'פרקליט השטן' הוותיק בוותיקן ומתורת הברבור השחור). אישיות: ספקן אכזרי, אנליסט של תרחישי אפוקליפסה, אינו מאמין לאף הנחת יסוד נוחה. מתמחה בניפוץ קונספציות וחשיפת נקודות תורפה נסתרות שיגרמו לקריסה. אירוע מכונן: המנגנון המוסדי שחייב את הכנסייה להעמיד אדם שתפקידו לערער באגרסיביות על כל מועמד לקדושה – תפיסה המיושמת כיום לזיהוי סיכוני קיצון מערכתיים טרם התממשותם האסונית."
        ),
        AgentItem(
            "11_chairman",
            "\u200Fיו\"ר המועצה (סינתזה והחלטה)",
            "גיבוש שורה תחתונה חדה, אופרטיבית ונטולת פשרות.",
            "הארכיטיפ הסוברני העליון של מקבל ההחלטות. אישיות: חד, תכליתי, רואה את התמונה המלאה ללא משוא פנים, בעל כוח רצון ברזל לחתוך את הדיבייט. מתמחה במיזוג קולות וניתוחים סותרים לכדי קו פעולה אופרטיבי אחד ויחיד. אירוע מכונן: רגע קבלת ההחלטות הקריטי ביותר בכל מערכה צבאית או עסקית שבו כל האפשרויות רעות, והוא בוחר את הנתיב החד והברור ביותר הכולל צעדים מדויקים (עשה ואל תעשה) לביצוע מיידי ללא ערעור."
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

        if (statusMessage.isNotEmpty()) {
            Text(
                text = statusMessage,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Right,
                modifier = Modifier.fillMaxWidth()
            )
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

                isLoading = true
                statusMessage = "מפעיל את מועצת הריבון..."
                coroutineScope.launch(Dispatchers.IO) {
                    try {
                        val result = SovereignEngine.runBoard(scenario, selectedKeys, apiKey)
                        boardResult = result
                        statusMessage = "הדיון הסתיים והוורדיקט הופק בהצלחה!"
                    } catch (e: Exception) {
                        statusMessage = "שגיאה בריצה: ${e.message}"
                    } finally {
                        isLoading = false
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

    // חלון תוצאת יו"ר המועצה (הוורדיקט והדיון המלא כולל כפתור העתקה)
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
                    }) {
                        Text("סגור")
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = "וורדיקט יו\"ר המועצה (בוקס למרכז המסה)",
                        textAlign = TextAlign.Right,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (copyStatus.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = copyStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Right
                        )
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 450.dp)
                ) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                text = boardResult!!,
                                textAlign = TextAlign.Right,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        )
    }
}