package com.sovereign.board.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovereign.board.data.model.AgentPersona
import com.sovereign.board.data.remote.GeminiApiClient
import com.sovereign.board.ui.components.AgentRowItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onNavigateToResults: (String) -> Unit) {
    var apiKey by remember { mutableStateOf("") }
    var scenario by remember { mutableStateOf("") }
    var personas by remember { mutableStateOf(AgentPersona.getAllPersonas()) }
    var isLoading by remember { mutableStateOf(false) }
    var loadingStatus by remember { mutableStateOf("") }
    
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Text(text = "מועצת הריבון (Sovereign Board)", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.End
            ) {
                // שדה הזנת מפתח API
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("מפתח API של Gemini") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // שדה הזנת התרחיש
                OutlinedTextField(
                    value = scenario,
                    onValueChange = { scenario = it },
                    label = { Text("התרחיש או הדילמה האסטרטגית") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    maxLines = 5
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "בחר את חברי המועצה לדיון:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // רשימת הסוכנים עם Checkboxes
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(personas) { persona ->
                        AgentRowItem(
                            persona = persona,
                            onCheckedChange = { isChecked ->
                                personas = personas.map {
                                    if (it.id == persona.id) it.copy(isSelected = isChecked) else it
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // כפתור הפעלה
                Button(
                    onClick = {
                        if (apiKey.isBlank() || scenario.isBlank()) return@Button
                        
                        isLoading = true
                        coroutineScope.launch {
                            try {
                                val selectedAgents = personas.filter { it.isSelected && it.id != "10_devil_advocate" && it.id != "11_chairman" }
                                val fullLog = StringBuilder()
                                
                                fullLog.append("=== פרוטוקול מועצת הריבון ===\n\n")
                                fullLog.append("【התרחיש המרכזי】\n$scenario\n\n----------------------------------------\n\n")

                                val individualAnalyses = mutableMapOf<String, String>()

                                // שלב א': הרצה מקבילית של הסוכנים הנבחרים
                                loadingStatus = "מריץ את הסוכנים הנבחרים במקביל..."
                                val deferredResults = selectedAgents.map { agent ->
                                    async(Dispatchers.IO) {
                                        val prompt = "${agent.systemPrompt}\n\nהסיטואציה להתמודדות היא:\n$scenario"
                                        val response = GeminiApiClient.callGemini(prompt, apiKey)
                                        agent.id to response
                                    }
                                }

                                deferredResults.awaitAll().forEach { (id, res) ->
                                    individualAnalyses[id] = res
                                    fullLog.append("【ניתוח סוכן: $id】\n$res\n\n----------------------------------------\n\n")
                                }

                                // שלב ב': פרקליט השטן (אם נבחר או תמיד כחלק מהלוגיקה)
                                loadingStatus = "מפעיל את פרקליט השטן (Black Swan)..."
                                val devilPersona = personas.find { it.id == "10_devil_advocate" }
                                if (devilPersona != null && devilPersona.isSelected) {
                                    val devilPrompt = "${devilPersona.systemPrompt}\n\nלהלן ניתוחי חברי המועצה:\n$individualAnalyses\n\nנתח את סיכוני הקיצון."
                                    val devilRes = GeminiApiClient.callGemini(devilPrompt, apiKey)
                                    fullLog.append("【ניתוח סיכונים ו-Black Swan (פרקליט השטן)】\n$devilRes\n\n----------------------------------------\n\n")
                                }

                                // שלב ג': יו"ר המועצה (סינתזה)
                                loadingStatus = "מגבש החלטה סופית באמצעות יו\"ר המועצה..."
                                val chairmanPersona = personas.find { it.id == "11_chairman" }
                                if (chairmanPersona != null && chairmanPersona.isSelected) {
                                    val chairmanPrompt = "${chairmanPersona.systemPrompt}\n\nלהלן פרוטוקול הדיון המלא:\n$fullLog\n\nגבש החלטה אופרטיבית סופית."
                                    val chairmanRes = GeminiApiClient.callGemini(chairmanPrompt, apiKey)
                                    fullLog.append("【החלטה אופרטיבית - יו\"ר המועצה】\n$chairmanRes\n")
                                }

                                isLoading = false
                                onNavigateToResults(fullLog.toString())

                            } catch (e: Exception) {
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading
                ) {
                    Text(text = if (isLoading) loadingStatus else "הפעל את מועצת הריבון")
                }
            }

            if (isLoading) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(text = loadingStatus, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}