package com.jarvis.assistant.ui.orb

import androidx.compose.ui.graphics.Color

/**
 * Mood presets that dynamically shift Anu's 3D orb colors, stardust aura,
 * facial expression, and displayed emoji badge.
 */
enum class OrbMood(
    val emoji: String,
    val label: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color
) {
    CALM(
        emoji = "😌",
        label = "Calm",
        primaryColor = Color(0xFF7DE2D1),
        secondaryColor = Color(0xFFA78BFA),
        accentColor = Color(0xFFE0F7FA)
    ),
    HAPPY(
        emoji = "😊",
        label = "Happy",
        primaryColor = Color(0xFFFF85B3),
        secondaryColor = Color(0xFFFFC194),
        accentColor = Color(0xFFFFF0F6)
    ),
    LISTENING(
        emoji = "👂",
        label = "Listening",
        primaryColor = Color(0xFF4ADE80),
        secondaryColor = Color(0xFF38BDF8),
        accentColor = Color(0xFFECFDF5)
    ),
    THINKING(
        emoji = "🤔",
        label = "Thinking",
        primaryColor = Color(0xFFA855F7),
        secondaryColor = Color(0xFFEC4899),
        accentColor = Color(0xFFF3E8FF)
    ),
    EXCITED(
        emoji = "✨",
        label = "Excited",
        primaryColor = Color(0xFFFACC15),
        secondaryColor = Color(0xFFFF6B8A),
        accentColor = Color(0xFFFFFBEB)
    ),
    CARING(
        emoji = "🥰",
        label = "Caring",
        primaryColor = Color(0xFFF472B6),
        secondaryColor = Color(0xFFC084FC),
        accentColor = Color(0xFFFDF2F8)
    ),
    FOCUS(
        emoji = "💻",
        label = "Focus",
        primaryColor = Color(0xFF60A5FA),
        secondaryColor = Color(0xFF2DD4BF),
        accentColor = Color(0xFFEFF6FF)
    ),
    SLEEPY(
        emoji = "😴",
        label = "Sleepy",
        primaryColor = Color(0xFF818CF8),
        secondaryColor = Color(0xFF64748B),
        accentColor = Color(0xFFE0E7FF)
    );

    companion object {
        /**
         * Detects Anu's natural mood from orb state + Hindi/English/Hinglish text sentiment.
         */
        fun detectMood(text: String, state: OrbVisualState): OrbMood {
            val lower = text.lowercase()
            if (lower.isNotBlank()) {
                when {
                    containsAny(lower, "love", "sweet", "cute", "miss", "pyaar", "pyar", "care", "dhanyavad", "thank", "shukriya", "bestie", "aww", "hug", "sorry", "sad", "dukhi", "udaas", "upset", "tension", "stress", "comfort") ->
                        return CARING
                    containsAny(lower, "wow", "amazing", "awesome", "yay", "mast", "zabardast", "badiya", "badhiya", "super", "fire", "party", "congrats", "maza", "epic", "jackpot", "boom", "excited") ->
                        return EXCITED
                    containsAny(lower, "happy", "khush", "haha", "hehe", "lol", "funny", "joke", "has", "smile", "maje", "chill", "cool", "nice", "good morning", "good evening", "great", "hello", "hey anu", "hii") ->
                        return HAPPY
                    containsAny(lower, "code", "bug", "fix", "error", "kotlin", "python", "java", "script", "linux", "kali", "zip", "apk", "build", "compile", "database", "sql", "api", "prompt", "debug", "refactor", "algorithm", "function") ->
                        return FOCUS
                    containsAny(lower, "sleep", "neend", "soja", "so jao", "good night", "tired", "thak", "bore", "boring", "rest", "offline") ->
                        return SLEEPY
                    containsAny(lower, "soch", "think", "hmm", "why", "kaise", "kyu", "kyun", "explain", "samjhao", "analyze", "plan", "idea", "suggest") ->
                        return THINKING
                }
            }
            return when (state) {
                OrbVisualState.LISTENING -> LISTENING
                OrbVisualState.THINKING -> THINKING
                OrbVisualState.SPEAKING -> HAPPY
                OrbVisualState.WAKE_ARMED -> CALM
                OrbVisualState.RECONNECTING -> THINKING
                OrbVisualState.ERROR -> SLEEPY
                OrbVisualState.STANDBY -> CALM
            }
        }

        private fun containsAny(haystack: String, vararg needles: String): Boolean =
            needles.any { haystack.contains(it) }
    }
}
