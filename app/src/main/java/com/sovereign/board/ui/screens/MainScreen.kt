package com.sovereign.board.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovereign.GeminiClient
import com.sovereign.SessionLogger
import com.sovereign.SovereignEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.function.Consumer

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

enum class SectionRole {
    CHAIRMAN,
    DEVIL_ADVOCATE,
    MANIPULATOR,
    STRATEGIST,
    PHILOSOPHER,
    ERROR,
    GENERAL
}

data class ParsedBoardSection(
    val id: String,
    val displayTitle: String,
    val roleLabel: String,
    val role: SectionRole,
    val priority: Int,
    val body: String
)

private fun cleanMarkdownArtifacts(raw: String): String {
    return raw
        .replace(Regex("(?m)^#{1,6}\\s*"), "")
        .replace("**", "")
        .replace("__", "")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}

private fun resolveAgentMetadata(rawHeader: String, agents: List<AgentItem>): Triple<String, String, SectionRole> {
    val normalized = rawHeader.trim()

    if (normalized.contains("יו\"ר") || normalized.contains("יו״ר") || normalized.contains("chairman", ignoreCase = true) || normalized.contains("החלטה אופרטיבית")) {
        return Triple("יו\"ר המועצה — הכרעה אופרטיבית", "הכרעה סופית", SectionRole.CHAIRMAN)
    }
    if (normalized.contains("פרקליט השטן") || normalized.contains("Black Swan", ignoreCase = true) || normalized.contains("devil", ignoreCase = true) || normalized.contains("סיכונים")) {
        return Triple("פרקליט השטן (Black Swan)", "בדיקת קיצון וסיכונים", SectionRole.DEVIL_ADVOCATE)
    }
    if (normalized.contains("מניפולטור") || normalized.contains("manipulator", ignoreCase = true)) {
        return Triple("מניפולטור עליון", "הנדסת תודעה ופיתוי", SectionRole.MANIPULATOR)
    }

    val matchedAgent = agents.firstOrNull { agent ->
        normalized.contains(agent.key, ignoreCase = true) ||
                normalized.contains(agent.title.substringBefore(" ("), ignoreCase = true)
    }

    if (matchedAgent != null) {
        val role = when (matchedAgent.key) {
            "11_chairman" -> SectionRole.CHAIRMAN
            "10_devil_advocate" -> SectionRole.DEVIL_ADVOCATE
            "12_manipulator" -> SectionRole.MANIPULATOR
            "01_machiavellian", "02_stoic", "03_shadow" -> SectionRole.PHILOSOPHER
            else -> SectionRole.STRATEGIST
        }
        val tag = when (role) {
            SectionRole.PHILOSOPHER -> "כוח, חוסן וצל"
            SectionRole.STRATEGIST -> "אסטרטגיה ותמרון"
            else -> "חבר מועצה"
        }
        return Triple(matchedAgent.title, tag, role)
    }

    return Triple(cleanMarkdownArtifacts(normalized), "עמדת מועצה", SectionRole.GENERAL)
}

private fun parseBoardOutput(rawResult: String, agents: List<AgentItem>): List<ParsedBoardSection> {
    val trimmed = rawResult.trim()
    if (trimmed.isEmpty()) return emptyList()

    val isErrorResponse = (
            trimmed.startsWith("שגיאה") ||
                    trimmed.startsWith("Error", ignoreCase = true) ||
                    trimmed.contains("API key not valid", ignoreCase = true) ||
                    trimmed.contains("HTTP 4") ||
                    trimmed.contains("HTTP 5")
            ) && !trimmed.contains("【")

    if (isErrorResponse) {
        return listOf(
            ParsedBoardSection(
                id = "error_0",
                displayTitle = "התראת מערכת / תקשורת",
                roleLabel = "שגיאת ריצה",
                role = SectionRole.ERROR,
                priority = 0,
                body = cleanMarkdownArtifacts(trimmed)
            )
        )
    }

    val headerRegex = Regex("【([^】]+)】")
    val matches = headerRegex.findAll(trimmed).toList()

    if (matches.isEmpty()) {
        return listOf(
            ParsedBoardSection(
                id = "general_0",
                displayTitle = "פרוטוקול מועצת הריבון",
                roleLabel = "סיכום דיון",
                role = SectionRole.GENERAL,
                priority = 1,
                body = cleanMarkdownArtifacts(trimmed)
            )
        )
    }

    val sections = mutableListOf<ParsedBoardSection>()

    val prefixText = trimmed.substring(0, matches.first().range.first).trim()
    if (prefixText.isNotEmpty()) {
        sections.add(
            ParsedBoardSection(
                id = "intro_0",
                displayTitle = "הגדרת המערכה",
                roleLabel = "רקע",
                role = SectionRole.GENERAL,
                priority = 50,
                body = cleanMarkdownArtifacts(prefixText)
            )
        )
    }

    matches.forEachIndexed { index, matchResult ->
        val rawTitle = matchResult.groupValues[1]
        val contentStart = matchResult.range.last + 1
        val contentEnd = if (index + 1 < matches.size) matches[index + 1].range.first else trimmed.length
        val content = cleanMarkdownArtifacts(trimmed.substring(contentStart, contentEnd))

        if (content.isNotEmpty()) {
            val (displayTitle, roleLabel, role) = resolveAgentMetadata(rawTitle, agents)
            val priority = when (role) {
                SectionRole.CHAIRMAN -> 1
                SectionRole.DEVIL_ADVOCATE -> 2
                SectionRole.MANIPULATOR -> 3
                else -> 10 + index
            }
            sections.add(
                ParsedBoardSection(
                    id = "sec_${index}_${role.name}",
                    displayTitle = displayTitle,
                    roleLabel = roleLabel,
                    role = role,
                    priority = priority,
                    body = content
                )
            )
        }
    }

    return sections.sortedBy { it.priority }
}

private fun buildEmailSubject(turnNumber: Int, scenarioTitle: String): String {
    val cleanTopic = scenarioTitle
        .replace("\n", " ")
        .trim()
        .let { if (it.length > 55) it.take(52) + "..." else it }
        .ifBlank { "דיון אסטרטגי" }
    return "מועצת הריבון | סיבוב $turnNumber — $cleanTopic"
}

private fun buildEmailBody(
    turnNumber: Int,
    baseScenario: String,
    turnContextNote: String,
    sections: List<ParsedBoardSection>,
    fallbackRaw: String
): String {
    return buildString {
        appendLine("מועצת הריבון — סיכום סיבוב $turnNumber")
        appendLine("========================================")
        appendLine("תרחיש המערכה:")
        appendLine(baseScenario.trim())
        if (turnContextNote.isNotBlank() && turnNumber > 1) {
            appendLine()
            appendLine("עדכון שטח לסיבוב $turnNumber:")
            appendLine(turnContextNote.trim())
        }
        appendLine("========================================")
        appendLine()

        if (sections.isEmpty()) {
            appendLine(cleanMarkdownArtifacts(fallbackRaw))
            return@buildString
        }

        val chairmanSections = sections.filter { it.role == SectionRole.CHAIRMAN }
        val otherSections = sections.filter { it.role != SectionRole.CHAIRMAN }

        if (chairmanSections.isNotEmpty()) {
            chairmanSections.forEach { sec ->
                appendLine("■ ${sec.displayTitle}")
                appendLine("----------------------------------------")
                appendLine(sec.body)
                appendLine()
            }
        }

        if (otherSections.isNotEmpty()) {
            appendLine("עמדות חברי המועצה:")
            appendLine("========================================")
            otherSections.forEach { sec ->
                appendLine()
                appendLine("▸ ${sec.displayTitle} [${sec.roleLabel}]")
                appendLine("----------------------------------------")
                appendLine(sec.body)
            }
        }
    }.trim()
}

private fun launchGmailCompose(
    context: Context,
    subject: String,
    body: String,
    onResultStatus: (String) -> Unit
) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        setPackage("com.google.android.gm")
    }

    try {
        context.startActivity(sendIntent)
        onResultStatus("נפתח ב-Gmail (הזן כתובת נמען לשליחה)")
    } catch (_: Exception) {
        val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(Intent.createChooser(fallbackIntent, "שלח סיכום סבב במייל"))
            onResultStatus("נפתח בורר אפליקציות המייל")
        } catch (_: Exception) {
            onResultStatus("לא נמצאה אפליקציית מייל מותקנת במכשיר")
        }
    }
}

@Composable
private fun sideBarAccentColor(role: SectionRole): Color {
    val isDark = isSystemInDarkTheme()
    return when (role) {
        SectionRole.CHAIRMAN -> if (isDark) Color(0xFFE5B852) else Color(0xFFC28A19)
        SectionRole.DEVIL_ADVOCATE -> if (isDark) Color(0xFFE57373) else Color(0xFFC62828)
        SectionRole.MANIPULATOR -> if (isDark) Color(0xFFBA8CE8) else Color(0xFF7B42BC)
        SectionRole.STRATEGIST -> if (isDark) Color(0xFF64B5F6) else Color(0xFF1976D2)
        SectionRole.PHILOSOPHER -> if (isDark) Color(0xFFB0B5A6) else Color(0xFF616758)
        SectionRole.ERROR -> if (isDark) Color(0xFFFF6B6B) else Color(0xFFD32F2F)
        SectionRole.GENERAL -> if (isDark) Color(0xFF90A4AE) else Color(0xFF546E7A)
    }
}

@Composable
private fun BoardSectionCard(section: ParsedBoardSection) {
    val accentStripe = sideBarAccentColor(section.role)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // פס צד עדין כחציצה חזותית מימין לטקסט ב-RTL
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                    .background(accentStripe)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentStripe.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = section.roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = section.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.weight(1f)
                    )
                }

                Divider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                Text(
                    text = section.body,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun readImageAttachments(
    context: Context,
    uris: List<Uri>
): List<GeminiClient.ImageAttachment> {
    if (uris.isEmpty()) return emptyList()
    val result = mutableListOf<GeminiClient.ImageAttachment>()
    for (uri in uris) {
        try {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                result.add(GeminiClient.ImageAttachment(bytes, mime))
            }
        } catch (_: Exception) {
            // דילוג על קובץ שלא ניתן לקריאה
        }
    }
    return result
}

private fun invokeRunBoardWithImages(
    promptPayload: String,
    selectedKeys: List<String>,
    apiKey: String,
    images: List<GeminiClient.ImageAttachment>,
    onLiveStatus: (String) -> Unit
): String {
    val callback = Consumer<String> { liveStatus -> onLiveStatus(liveStatus) }
    return SovereignEngine.runBoardWithImages(
        promptPayload,
        selectedKeys,
        apiKey,
        images,
        callback
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToMissionLog: () -> Unit = {},
    resumedMission: SessionLogger.MissionRecord? = null,
    onResumedMissionConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sovereign_prefs", Context.MODE_PRIVATE) }
    val clipboardManager = LocalClipboardManager.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
    var scenario by remember { mutableStateOf(prefs.getString("scenario", "") ?: "") }
    var selectedImageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var statusMessage by remember { mutableStateOf("") }
    var activeInfoAgent by remember { mutableStateOf<AgentItem?>(null) }
    var boardResult by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var copyStatus by remember { mutableStateOf("") }

    // ניהול מצב מערכה מבוסס וקטור מצב של היו"ר (למניעת הצפה וחיתוך בסיבובים הבאים)
    var activeMissionId by remember { mutableStateOf<String?>(null) }
    var rootScenario by remember { mutableStateOf("") }
    var lastChairmanVerdict by remember { mutableStateOf("") }
    var fieldFeedback by remember { mutableStateOf("") }
    var currentTurnUpdateSummary by remember { mutableStateOf("") }
    var turnNumber by remember { mutableStateOf(1) }
    val emailedTurns = remember { mutableStateMapOf<Int, Boolean>() }

    val coroutineScope = rememberCoroutineScope()

    val multiImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            selectedImageUris = uris
        }
    }

    LaunchedEffect(resumedMission) {
        if (resumedMission != null) {
            activeMissionId = resumedMission.id
            rootScenario = resumedMission.scenario
            lastChairmanVerdict = resumedMission.stateVector
            turnNumber = resumedMission.turnNumber + 1
            currentTurnUpdateSummary = "המשך מערכה מיומן המבצעים"
            emailedTurns.clear()
            scenario = resumedMission.scenario
            boardResult = resumedMission.lastProtocol.ifBlank { resumedMission.stateVector }
            statusMessage = "נטען מבצע: ${resumedMission.title} (ממשיך לסיבוב $turnNumber)"
            onResumedMissionConsumed()
        }
    }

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
            practicalDetails = "סינתזה אדברסרית אבסולוטית, ניסוח קו אופרטיבי יחיד ויצירת מתווה פעולה מדויק של עשה ואל תעשה.",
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

    fun executeBoardRun(
        promptPayload: String,
        selectedKeys: List<String>,
        missionIdForSave: String?,
        scenarioForSave: String,
        turnForSave: Int,
        imageUris: List<Uri>,
        initialStatus: String
    ) {
        isLoading = true
        statusMessage = initialStatus

        coroutineScope.launch(Dispatchers.IO) {
            try {
                val imageAttachments = readImageAttachments(context, imageUris)
                val result = invokeRunBoardWithImages(
                    promptPayload = promptPayload,
                    selectedKeys = selectedKeys,
                    apiKey = apiKey,
                    images = imageAttachments,
                    onLiveStatus = { liveStatus ->
                        mainHandler.post {
                            statusMessage = liveStatus
                        }
                    }
                )
                val verdict = SessionLogger.extractChairmanVerdict(result)
                val saved = SessionLogger.saveOrUpdateMission(
                    context,
                    missionIdForSave,
                    scenarioForSave,
                    turnForSave,
                    result
                )
                withContext(Dispatchers.Main) {
                    if (saved != null) {
                        activeMissionId = saved.id
                    }
                    lastChairmanVerdict = verdict
                    boardResult = result
                    selectedImageUris = emptyList()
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "הגדרות ופרופיל אישי"
                            )
                        }
                        IconButton(onClick = onNavigateToMissionLog) {
                            Icon(
                                imageVector = Icons.Default.List,
                                contentDescription = "יומן מבצעים היסטורי"
                            )
                        }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        multiImagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (selectedImageUris.isEmpty()) "צרף תמונות / צילומי מסך"
                        else "החלף תמונות (${selectedImageUris.size})"
                    )
                }

                if (selectedImageUris.isNotEmpty()) {
                    AssistChip(
                        onClick = { selectedImageUris = emptyList() },
                        label = { Text("${selectedImageUris.size} תמונות מצורפות") },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "הסר תמונות",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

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
                    val hasImages = selectedImageUris.isNotEmpty()
                    if (apiKey.isBlank() || (scenario.isBlank() && !hasImages)) {
                        statusMessage = "נא להזין מפתח API ותרחיש או לצרף תמונה/צילום מסך."
                        return@Button
                    }

                    val selectedKeys = selectedAgents.filter { it.value }.keys.toList()
                    if (selectedKeys.isEmpty()) {
                        statusMessage = "נא לבחור לפחות סוכן אחד או קומבינציה."
                        return@Button
                    }

                    val effectiveScenario = if (scenario.isBlank()) {
                        if (selectedImageUris.size > 1) {
                            "נתח את התמונות/צילומי המסך המצורפים, השווה ביניהם והפק אסטרטגיית פעולה."
                        } else {
                            "נתח את התמונה/צילום המסך המצורף והפק אסטרטגיית פעולה."
                        }
                    } else {
                        scenario
                    }

                    activeMissionId = null
                    rootScenario = effectiveScenario
                    lastChairmanVerdict = ""
                    currentTurnUpdateSummary = ""
                    turnNumber = 1
                    emailedTurns.clear()
                    val imagesToSend = selectedImageUris.toList()

                    executeBoardRun(
                        promptPayload = effectiveScenario,
                        selectedKeys = selectedKeys,
                        missionIdForSave = null,
                        scenarioForSave = effectiveScenario,
                        turnForSave = 1,
                        imageUris = imagesToSend,
                        initialStatus = "מפעיל את מועצת הריבון (סיבוב 1)..."
                    )
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLoading) "המועצה דנה כעת... (נא להמתין)" else "הפעַל את מועצת הריבון")
            }
        }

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

        if (boardResult != null) {
            val parsedSections = remember(boardResult) {
                parseBoardOutput(boardResult!!, agents)
            }
            val baseScenarioForTurn = if (rootScenario.isNotBlank()) rootScenario else scenario
            val isTurnEmailed = emailedTurns[turnNumber] == true

            AlertDialog(
                onDismissRequest = { boardResult = null },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val subject = buildEmailSubject(turnNumber, baseScenarioForTurn)
                                val body = buildEmailBody(
                                    turnNumber = turnNumber,
                                    baseScenario = baseScenarioForTurn,
                                    turnContextNote = currentTurnUpdateSummary,
                                    sections = parsedSections,
                                    fallbackRaw = boardResult!!
                                )
                                launchGmailCompose(
                                    context = context,
                                    subject = subject,
                                    body = body,
                                    onResultStatus = { msg ->
                                        copyStatus = msg
                                        emailedTurns[turnNumber] = true
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isTurnEmailed) "שלח שוב ל-Gmail" else "שלח סבב ל-Gmail",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = {
                                val cleanText = buildEmailBody(
                                    turnNumber = turnNumber,
                                    baseScenario = baseScenarioForTurn,
                                    turnContextNote = currentTurnUpdateSummary,
                                    sections = parsedSections,
                                    fallbackRaw = boardResult!!
                                )
                                clipboardManager.setText(AnnotatedString(cleanText))
                                copyStatus = "סיכום הסבב הועתק ללוח!"
                            }) {
                                Text(
                                    text = "📋 העתק",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            TextButton(onClick = {
                                boardResult = null
                                copyStatus = ""
                                turnNumber = 1
                                activeMissionId = null
                                rootScenario = ""
                                lastChairmanVerdict = ""
                                currentTurnUpdateSummary = ""
                                emailedTurns.clear()
                            }) {
                                Text(
                                    text = "סיום",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                },
                title = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isTurnEmailed) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "✓ נפתח ב-Gmail",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            Text(
                                text = "🏛️ דיון המועצה — סיבוב $turnNumber",
                                textAlign = TextAlign.Right,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (turnNumber > 1 && currentTurnUpdateSummary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "עדכון שטח לסיבוב: $currentTurnUpdateSummary",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Right,
                                    maxLines = 2,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (copyStatus.isNotEmpty()) {
                            Text(
                                text = copyStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(parsedSections, key = { it.id }) { section ->
                                BoardSectionCard(section = section)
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
                                    .height(76.dp)
                            )

                            Button(
                                onClick = {
                                    if (fieldFeedback.isBlank()) return@Button

                                    val currentVerdict = if (lastChairmanVerdict.isNotBlank()) {
                                        lastChairmanVerdict
                                    } else {
                                        SessionLogger.extractChairmanVerdict(boardResult!!)
                                    }

                                    val baseScenario = if (rootScenario.isNotBlank()) rootScenario else scenario
                                    val nextTurn = turnNumber + 1
                                    val feedbackText = fieldFeedback.trim()

                                    // מזריקים לסיבוב הבא רק את תמצית וקטור המצב של היו"ר + עדכון השטח החדש (ללא הפלט הגולמי המלא)
                                    val compactNextPayload = buildString {
                                        append("תרחיש בסיס: ").append(baseScenario)
                                        if (currentVerdict.isNotBlank()) {
                                            append("\n\nתמצית החלטת יו\"ר קודמת (סיבוב ").append(turnNumber).append("):\n")
                                            append(currentVerdict)
                                        }
                                        append("\n\nהתפתחות ועדכון מהשטח לסיבוב ").append(nextTurn).append(":\n")
                                        append(feedbackText)
                                    }

                                    turnNumber = nextTurn
                                    currentTurnUpdateSummary = feedbackText
                                    val missionIdSnapshot = activeMissionId
                                    val selectedKeys = selectedAgents.filter { it.value }.keys.toList()

                                    boardResult = null
                                    fieldFeedback = ""
                                    copyStatus = ""

                                    executeBoardRun(
                                        promptPayload = compactNextPayload,
                                        selectedKeys = selectedKeys,
                                        missionIdForSave = missionIdSnapshot,
                                        scenarioForSave = baseScenario,
                                        turnForSave = nextTurn,
                                        imageUris = emptyList(),
                                        initialStatus = "מפעיל את סיבוב $nextTurn של המערכה..."
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    text = "🔄 המשך סיבוב מערכה (Turn הבא)",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            )
        }
    }
}