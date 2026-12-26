package com.example

import com.jarvis.assistant.audio.AudioStreamEngine
import com.jarvis.assistant.audio.OwnerVoiceLock
import com.jarvis.assistant.coding.CodingEngine
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.ui.orb.OrbMood
import com.jarvis.assistant.ui.orb.OrbVisualState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class JarvisLogicTest {

    @Test
    fun parseCodeFiles_extractsMultipleDelimitedFiles() {
        val sample = """
            Here is your Linux Python project:
            ### FILE: src/app.py
            ```python
            print("hello linux")
            ```
            ### FILE: README.md
            ```md
            # Demo App
            ```
        """.trimIndent()

        val files = CodingEngine.parseCodeFiles(sample, "py")
        assertEquals(2, files.size)
        assertEquals("src/app.py", files[0].path)
        assertEquals("python", files[0].language)
        assertTrue(files[0].content.contains("hello linux"))
        assertEquals("README.md", files[1].path)
    }

    @Test
    fun restrictedPackage_blocksBankingWalletAndAuthApps() {
        assertTrue(JarvisAccessibilityService.isRestrictedPackage("com.google.android.apps.walletnfcrel"))
        assertTrue(JarvisAccessibilityService.isRestrictedPackage("com.phonepe.app"))
        assertTrue(JarvisAccessibilityService.isRestrictedPackage("com.x8bit.bitwarden"))
        assertTrue(JarvisAccessibilityService.isRestrictedPackage("com.example.mybankapp"))
        assertFalse(JarvisAccessibilityService.isRestrictedPackage("com.android.chrome"))
        assertFalse(JarvisAccessibilityService.isRestrictedPackage("org.videolan.vlc"))
    }

    @Test
    fun normalizedRms_returnsZeroForSilenceAndClampsPeak() {
        val silence = ByteArray(100) { 0 }
        assertEquals(0f, AudioStreamEngine.computeNormalizedRms(silence, silence.size), 0.0001f)

        val peak = ByteArray(100)
        for (i in 0 until peak.size step 2) {
            peak[i] = 0xFF.toByte()
            peak[i + 1] = 0x7F.toByte()
        }
        assertEquals(1f, AudioStreamEngine.computeNormalizedRms(peak, peak.size), 0.0001f)
    }

    @Test
    fun orbMood_detectsSentimentAcrossHindiEnglishHinglishAndStates() {
        assertEquals(OrbMood.FOCUS, OrbMood.detectMood("Kotlin code fix karo bug aa raha hai", OrbVisualState.STANDBY))
        assertEquals(OrbMood.CARING, OrbMood.detectMood("Thank you Anu so sweet", OrbVisualState.SPEAKING))
        assertEquals(OrbMood.EXCITED, OrbMood.detectMood("Wow mast zabardast idea hai!", OrbVisualState.SPEAKING))
        assertEquals(OrbMood.SLEEPY, OrbMood.detectMood("bahut neend aa rahi hai good night", OrbVisualState.STANDBY))
        assertEquals(OrbMood.LISTENING, OrbMood.detectMood("", OrbVisualState.LISTENING))
        assertEquals(OrbMood.THINKING, OrbMood.detectMood("", OrbVisualState.THINKING))
        assertEquals(OrbMood.CALM, OrbMood.detectMood("", OrbVisualState.STANDBY))
    }

    @Test
    fun sanitizeZipEntryPath_blocksPathTraversalAndBadChars() {
        assertEquals("src/main/App.kt", CodingEngine.sanitizeZipEntryPath("../../src\\main/App.kt"))
        assertEquals("etc/passwd", CodingEngine.sanitizeZipEntryPath("/etc/passwd"))
        assertEquals("dir/file_1.txt", CodingEngine.sanitizeZipEntryPath("dir/file:1.txt"))
        assertEquals("", CodingEngine.sanitizeZipEntryPath("../../.."))
    }

    @Test
    fun parseAutopilotSections_extractsFixesIdeasAndPrompt() {
        val sample = """
            ### FILE: main.py
            ```python
            print("ok")
            ```
            ### FIXES_APPLIED
            - Added missing os import
            - Fixed division by zero check

            ### BONUS_IDEAS
            - Add dark mode dashboard
            - Add voice shortcut support
            - Export CSV reports

            ### AI_BUILDER_PROMPT
            Build a Python CLI organizer with unit tests and clean README.
        """.trimIndent()

        val parsed = CodingEngine.parseAutopilotSections(sample)
        assertTrue(parsed.fixesSummary.contains("missing os import"))
        assertEquals(3, parsed.bonusIdeas.size)
        assertTrue(parsed.aiBuilderPrompt.contains("Python CLI organizer"))
    }

    @Test
    fun ownerVoiceLock_rejectsSilenceMatchesSameToneAndRoundTrips() {
        val silence = ByteArray(16000) { 0 }
        assertNull(OwnerVoiceLock.extractFeatureVector(silence))

        val toneA1 = synthSinePcm(freqHz = 210.0, durationSamples = 8000)
        val toneA2 = synthSinePcm(freqHz = 214.0, durationSamples = 8000)
        val toneB = synthSinePcm(freqHz = 950.0, durationSamples = 8000)

        val vecA1 = OwnerVoiceLock.extractFeatureVector(toneA1)
        val vecA2 = OwnerVoiceLock.extractFeatureVector(toneA2)
        val vecB = OwnerVoiceLock.extractFeatureVector(toneB)

        assertNotNull(vecA1)
        assertNotNull(vecA2)
        assertNotNull(vecB)

        val owner = OwnerVoiceLock.mergeVoiceprints(listOf(vecA1!!, vecA2!!))
        assertNotNull(owner)

        val serialized = OwnerVoiceLock.serializeVoiceprint(owner!!)
        val restored = OwnerVoiceLock.deserializeVoiceprint(serialized)
        assertNotNull(restored)

        val sameMatch = OwnerVoiceLock.verifyCandidate(vecA1, restored!!, threshold = 0.78f)
        val diffMatch = OwnerVoiceLock.verifyCandidate(vecB!!, restored, threshold = 0.78f)

        assertTrue("Similar tone should match high similarity", sameMatch.matched)
        assertFalse("Very different tone should not match", diffMatch.matched)
        assertTrue(sameMatch.score > diffMatch.score)
    }

    private fun synthSinePcm(freqHz: Double, durationSamples: Int, sampleRate: Int = 16000): ByteArray {
        val bytes = ByteArray(durationSamples * 2)
        for (i in 0 until durationSamples) {
            val v = (sin(2.0 * PI * freqHz * i / sampleRate) * 14000.0).toInt().toShort()
            bytes[i * 2] = (v.toInt() and 0xFF).toByte()
            bytes[i * 2 + 1] = ((v.toInt() shr 8) and 0xFF).toByte()
        }
        return bytes
    }
}
