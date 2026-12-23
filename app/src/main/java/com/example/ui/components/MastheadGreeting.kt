package com.example.ui.components

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Splits a short editorial quip (2–4 words) into two visually balanced lines
 * for the Playfair Display masthead headline, breaking naturally after a comma when present.
 */
fun formatTwoLineGreetingLines(raw: String): Pair<String, String> {
    val cleaned = raw.trim()
        .trimEnd('.', '!', '?')
        .replace(Regex("""\s+"""), " ")
    if (cleaned.isBlank()) return "" to ""

    val commaIndex = cleaned.indexOf(',')
    if (commaIndex in 1 until cleaned.lastIndex) {
        val left = cleaned.substring(0, commaIndex + 1).trim()
        val right = cleaned.substring(commaIndex + 1).trim()
        if (left.isNotBlank() && right.isNotBlank()) {
            return left to right
        }
    }

    val words = cleaned.split(' ').filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "" to ""
        words.size == 1 -> words[0] to ""
        words.size == 2 -> words[0] to words[1]
        words.size == 3 -> {
            val split1Len = words[0].length + words[1].length
            val split2Len = words[1].length + words[2].length
            if (words[0].length >= split2Len || split1Len > words[2].length + 4) {
                words[0] to "${words[1]} ${words[2]}"
            } else {
                "${words[0]} ${words[1]}" to words[2]
            }
        }
        else -> {
            val mid = (words.size + 1) / 2
            words.take(mid).joinToString(" ") to words.drop(mid).joinToString(" ")
        }
    }
}

/**
 * Generates a short (2–4 word) playful yet composed editorial quip inspired by
 * the current weather, time of day, or day of week—never literally repeating labels.
 */
fun buildContextualFallbackGreeting(
    timeMillis: Long,
    hourOfDay: Int,
    weatherCondition: String?,
    temperatureC: Double?,
    hasUpcomingEvent: Boolean,
): String {
    val cal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
    val cond = weatherCondition.orEmpty().lowercase(Locale.US)
    val isCold = temperatureC != null && temperatureC <= 13.0
    val isHot = temperatureC != null && temperatureC >= 32.0
    val seed = abs(dayOfYear * 7 + (hourOfDay / 4))

    val weatherPool: List<String> = when {
        "storm" in cond || "thunder" in cond -> listOf(
            "Wild skies, calm desk",
            "Storm out, focus in",
            "Stay dry, think sharp",
        )
        "rain" in cond || "drizzle" in cond || "shower" in cond -> listOf(
            "Soft rain, sharp mind",
            "Built for deep work",
            "Umbrella weather, bright ideas",
        )
        "fog" in cond || "mist" in cond || "haze" in cond || "hazy" in cond -> listOf(
            "Soft light, steady focus",
            "Muted view, clear head",
            "Gentle drift, bold pace",
        )
        "snow" in cond -> listOf(
            "Crisp air, warm mug",
            "Fresh blank page",
            "Quiet world, steady hands",
        )
        "cloud" in cond || "overcast" in cond -> listOf(
            "Low clouds, calm pace",
            "No glare, pure focus",
            "Soft light, steady focus",
        )
        isHot -> listOf(
            "Cool head, warm drive",
            "Find shade, keep pace",
            "Stay hydrated, stay sharp",
        )
        isCold -> listOf(
            "Brisk air, warm brew",
            "Chilly out, cozy focus",
            "Warm cup, crisp start",
        )
        else -> emptyList()
    }

    val dayAndTimePool: List<String> = when {
        dayOfWeek == Calendar.MONDAY && hourOfDay in 5..11 -> listOf(
            "Slow dawn, steady start",
            "Clean slate, easy pace",
            "Fresh start, clear mind",
        )
        dayOfWeek == Calendar.WEDNESDAY -> listOf(
            "Calm light, steady stride",
            "Midweek quiet, easy pace",
            "Steady course, clear view",
        )
        dayOfWeek == Calendar.FRIDAY && hourOfDay in 12..18 -> listOf(
            "Gentle close, unwind soon",
            "Slow dusk, easy pace",
            "Light fades, ease in",
        )
        dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY -> when (hourOfDay) {
            in 5..11 -> listOf(
                "No rush, just rhythm",
                "Slow start, quiet room",
                "Easy light, open morning",
            )
            in 12..17 -> listOf(
                "Unscheduled and unbothered",
                "Room to breathe",
                "Soft afternoon, easy pace",
            )
            else -> listOf(
                "Soft dusk, easy pace",
                "Savor the slow hour",
                "Easy pace tonight",
            )
        }
        hourOfDay in 5..11 -> listOf(
            "Fresh page, steady pulse",
            "Soft light, clear head",
            "Quiet morning, easy pace",
        )
        hourOfDay in 12..16 -> listOf(
            "Less noise, more clarity",
            "Keep the tempo gentle",
            "Calm air, steady pace",
        )
        hourOfDay in 17..21 -> listOf(
            "Soft dusk, easy pace",
            "Quiet twilight, wind down",
            "Trade hurry for ease",
        )
        else -> listOf(
            "Quiet hours, easy pace",
            "Dim light, calm mind",
            "Still night, rest well",
        )
    }

    val eventQuips = listOf(
        "On schedule, at ease",
        "Quiet focus, ready ahead",
        "Calm pace, clear path",
    )

    val chosenPool = when {
        hasUpcomingEvent && seed % 5 == 0 -> eventQuips
        weatherPool.isNotEmpty() && seed % 2 == 0 -> weatherPool
        else -> dayAndTimePool
    }
    return chosenPool[seed % chosenPool.size]
}
