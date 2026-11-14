package com.sovereign.board.data.model

data class ScenarioRequest(
    val scenarioText: String,
    val selectedAgentIds: List<String>,
    val apiKey: String
)

data class SessionResult(
    val scenario: String,
    val agentAnalyses: Map<String, String>,
    val devilAdvocateAnalysis: String?,
    val chairmanSynthesis: String?,
    val fullProtocol: String
)