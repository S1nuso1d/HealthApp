package com.example.healtapp.features.recommendations.presentation

enum class RecommendationPriorityKind {
    HIGH,
    MEDIUM,
    LOW,
}

object RecommendationFormatting {

    fun priorityKind(priority: String): RecommendationPriorityKind {
        val key = priority.trim().lowercase()
        return when {
            key in setOf("high", "high_priority", "высокий", "critical") -> RecommendationPriorityKind.HIGH
            key in setOf("medium", "средний", "normal") -> RecommendationPriorityKind.MEDIUM
            else -> RecommendationPriorityKind.LOW
        }
    }

    fun priorityLabelRu(priority: String): String = when (priorityKind(priority)) {
        RecommendationPriorityKind.HIGH -> "Важно"
        RecommendationPriorityKind.MEDIUM -> "Средне"
        RecommendationPriorityKind.LOW -> "Можно позже"
    }

    fun categoryLabelRu(category: String): String = when (category.trim().lowercase()) {
        "hydration", "water" -> "Вода"
        "sleep" -> "Сон"
        "activity", "steps" -> "Активность"
        "nutrition", "meal", "meals", "food" -> "Питание"
        "health", "vitals" -> "Здоровье"
        "state" -> "Самочувствие"
        "correlation" -> "Связь в записях"
        else -> "Рекомендация"
    }

    /**
     * The legacy tip may be a clipped description concatenated with the action.
     * Prefer the two original fields and never guess a missing ending.
     */
    fun body(description: String, action: String?, legacyTip: String?): RecommendationBody {
        val evidence = description.trim().takeIf { it.isNotEmpty() }
        val step = action?.trim()?.takeIf { it.isNotEmpty() && it != evidence }
        return RecommendationBody(
            evidence = evidence,
            action = step,
            fallback = legacyTip?.trim()?.takeIf { evidence == null && step == null && it.isNotEmpty() },
        )
    }
}

data class RecommendationBody(val evidence: String?, val action: String?, val fallback: String?)
