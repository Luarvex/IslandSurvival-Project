package com.islandsurvival.app.domain

/**
 * 滿意度問卷 (1.0.0, surveys.sql). The admins pick the questions, a reward, the share of players
 * drawn and the dates; a drawn, signed-in player sees a card on the 今日 page and answers once.
 * The reward comes as system mail.
 */
enum class SurveyKind(val wire: String) {
    STARS("stars"), SINGLE("single"), MULTI("multi"), TEXT("text");

    companion object {
        fun from(wire: String?): SurveyKind? = entries.firstOrNull { it.wire == wire }
    }
}

data class SurveyQuestion(val kind: SurveyKind, val text: String, val options: List<String> = emptyList(), val required: Boolean = false)

data class Survey(
    val id: Long,
    val title: String,
    val intro: String,
    val questions: List<SurveyQuestion>,
    val reward: CodeReward?,
    val endsMs: Long,
)

/**
 * One answer. Stars 1–5, the index of one option, the indexes of the ticked options, or text.
 * [Empty] for a question left blank.
 */
sealed interface SurveyAnswer {
    data object Empty : SurveyAnswer
    data class Stars(val n: Int) : SurveyAnswer
    data class One(val index: Int) : SurveyAnswer
    data class Many(val indexes: Set<Int>) : SurveyAnswer
    data class Words(val text: String) : SurveyAnswer
}

object SurveyRules {
    const val TEXT_MAX = 500

    fun blank(a: SurveyAnswer?): Boolean = when (a) {
        null, SurveyAnswer.Empty -> true
        is SurveyAnswer.Many -> a.indexes.isEmpty()
        is SurveyAnswer.Words -> a.text.isBlank()
        else -> false
    }

    /** Indexes of the required questions still unanswered (empty: ready to send). */
    fun missing(s: Survey, answers: Map<Int, SurveyAnswer>): List<Int> =
        s.questions.indices.filter { s.questions[it].required && blank(answers[it]) }

    /** The answers as the server wants them: one JSON value per question, in order. */
    fun toJson(s: Survey, answers: Map<Int, SurveyAnswer>): String = s.questions.indices.joinToString(",", "[", "]") { i ->
        when (val a = answers[i]) {
            is SurveyAnswer.Stars -> a.n.coerceIn(1, 5).toString()
            is SurveyAnswer.One -> a.index.toString()
            is SurveyAnswer.Many -> if (a.indexes.isEmpty()) "null" else a.indexes.sorted().joinToString(",", "[", "]")
            is SurveyAnswer.Words -> if (a.text.isBlank()) "null" else org.json.JSONObject.quote(a.text.trim().take(TEXT_MAX))
            else -> "null"
        }
    }
}
