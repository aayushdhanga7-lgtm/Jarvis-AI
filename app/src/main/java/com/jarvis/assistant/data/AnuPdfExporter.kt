package com.jarvis.assistant.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream

/**
 * Exports clean, multi-page PDF documents directly on-device using Android's native
 * [PdfDocument] API — zero external dependencies and zero cloud uploads.
 */
object AnuPdfExporter {

    private const val PAGE_WIDTH = 595 // A4 width in PostScript points
    private const val PAGE_HEIGHT = 842 // A4 height in PostScript points
    private const val MARGIN_X = 42f
    private const val MARGIN_TOP = 54f
    private const val MARGIN_BOTTOM = 52f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)

    suspend fun exportTextPdf(
        context: Context,
        uri: Uri,
        title: String,
        subtitle: String,
        bodyText: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            try {
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#111118")
                    textSize = 18f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#5B5B70")
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#6D28D9")
                    textSize = 11.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1F2028")
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                val rulePaint = Paint().apply {
                    color = Color.parseColor("#E4E4EE")
                    strokeWidth = 1f
                }
                val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#7A7A8C")
                    textSize = 8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }

                var pageNumber = 1
                var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                var canvas = page.canvas
                var y = MARGIN_TOP

                fun drawHeader(isFirstPage: Boolean) {
                    if (isFirstPage) {
                        canvas.drawText(title, MARGIN_X, y, titlePaint)
                        y += 16f
                        canvas.drawText(subtitle, MARGIN_X, y, subtitlePaint)
                        y += 12f
                        canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, rulePaint)
                        y += 18f
                    } else {
                        canvas.drawText("ANU AI — $title", MARGIN_X, y - 16f, footerPaint)
                        canvas.drawLine(MARGIN_X, y - 10f, PAGE_WIDTH - MARGIN_X, y - 10f, rulePaint)
                        y += 8f
                    }
                }

                fun drawFooter(num: Int) {
                    val fy = PAGE_HEIGHT - 24f
                    canvas.drawLine(MARGIN_X, fy - 12f, PAGE_WIDTH - MARGIN_X, fy - 12f, rulePaint)
                    canvas.drawText("Generated locally by Anu AI", MARGIN_X, fy, footerPaint)
                    val label = "Page $num"
                    canvas.drawText(label, PAGE_WIDTH - MARGIN_X - footerPaint.measureText(label), fy, footerPaint)
                }

                fun newPage() {
                    drawFooter(pageNumber)
                    doc.finishPage(page)
                    pageNumber++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN_TOP
                    drawHeader(isFirstPage = false)
                }

                drawHeader(isFirstPage = true)

                val paragraphs = bodyText.replace("\r\n", "\n").split("\n")
                for (rawLine in paragraphs) {
                    val trimmed = rawLine.trimEnd()
                    if (trimmed.isBlank()) {
                        y += 7f
                        if (y > PAGE_HEIGHT - MARGIN_BOTTOM) newPage()
                        continue
                    }

                    val isHeading = trimmed.startsWith("#") ||
                        (trimmed.length in 4..48 && trimmed.matches(Regex("^\\d+\\.\\s+[A-Z0-9 &/()-]+$")))
                    val displayLine = trimmed.removePrefix("### ").removePrefix("## ").removePrefix("# ")
                    val paint = if (isHeading) headingPaint else bodyPaint
                    val lineHeight = if (isHeading) 15.5f else 13.2f

                    if (isHeading) y += 6f
                    val wrapped = wrapLine(displayLine, paint, CONTENT_WIDTH)
                    for (segment in wrapped) {
                        if (y + lineHeight > PAGE_HEIGHT - MARGIN_BOTTOM) newPage()
                        canvas.drawText(segment, MARGIN_X, y, paint)
                        y += lineHeight
                    }
                    if (isHeading) y += 2f
                }

                drawFooter(pageNumber)
                doc.finishPage(page)

                val out: OutputStream = context.contentResolver.openOutputStream(uri)
                    ?: error("Could not open selected destination to write PDF.")
                out.use { doc.writeTo(it) }
                "PDF exported ($pageNumber page${if (pageNumber == 1) "" else "s"})."
            } finally {
                doc.close()
            }
        }
    }

    private fun wrapLine(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(" ")
        val lines = ArrayList<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current.clear()
                current.append(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current.clear()
                // Hard-break unusually long tokens/URLs
                if (paint.measureText(word) <= maxWidth) {
                    current.append(word)
                } else {
                    var chunk = StringBuilder()
                    for (ch in word) {
                        if (paint.measureText(chunk.toString() + ch) > maxWidth && chunk.isNotEmpty()) {
                            lines.add(chunk.toString())
                            chunk = StringBuilder()
                        }
                        chunk.append(ch)
                    }
                    current.append(chunk)
                }
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    /**
     * Builds the complete Anu AI Master Specification text for in-app PDF export
     * (all Jarvis references updated to Anu).
     */
    fun buildAnuMasterSpecification(): String = """
        ## 1. ROLE AND MISSION
        Anu is an advanced, chill, confident, friendly female Android AI voice assistant built in Kotlin and Jetpack Compose. Anu combines natural bilingual voice conversations (Hindi, English, Hinglish), advanced AI coding with Linux/Kali Linux development compatibility, professional master prompt engineering, encrypted history & long-term memory, and user-authorized native phone control.

        ## 2. PROJECT CONFIGURATION
        - App Name: Anu
        - Language: Kotlin (Coroutines & StateFlow)
        - UI Framework: Jetpack Compose + Material 3 (Edge-to-Edge)
        - Real-time AI Voice: Gemini Live API via OkHttp WebSockets
        - Offline Wake Word: Vosk (on-device, zero cloud audio while waiting)
        - Local Storage: Android Keystore AES-256-GCM encrypted preferences + local Room database
        - Zero hardcoded API keys, zero mandatory login, zero unnecessary backend, zero fake buttons.

        ## 3. ANU PERSONALITY & VOICE
        - Cute, warm, clear, chill female AI assistant persona.
        - Automatically understands and replies in Hindi, English, or Hinglish.
        - Handles complex requests step by step, admits uncertainty honestly, never invents results, and never claims unverified success.
        - 8 selectable Gemini Live voices with live preview: Aoede (default, cute & clear female), Leda (soft & chill female), Kore (warm & crisp female), Zephyr (airy & bright female), Puck, Charon, Fenrir, and Orus.
        - Voice-switch command: say "voice change karo" or "switch voice to Leda".

        ## 4. FULL-SCREEN 3D WAVE ORB INTERFACE
        - Pure full-screen Anu experience: by default ONLY the sculpted 3D iridescent dot-matrix Wave Orb (with violet, magenta, sunset orange & golden amber rim) and 2 buttons are visible: Voice (mic) and Keep Quiet (hushed sleepy standby).
        - Hidden-by-default options & chat appear ONLY when you ask by voice ("options dikhao", "chat dikhao", "settings kholo", "coding kholo", "prompt kholo", "sab chhupa do") or long-press Anu.
        - Drag Anu to rotate in 3D. Selectable alternate models include Aura Orb (mood faces + cute ribbon-bow back), Arc Sphere, Quantum Torus, and Orbital Helix, plus Black & White theme toggle.
        - Owner Voice Lock: optional on-device voiceprint gating so Anu responds only to the enrolled speaker (note: acoustic heuristic lock, not bank-grade biometric authentication).

        ## 5. REAL-TIME VOICE & WAKE WORD
        - Gemini Live WebSocket streaming with low-latency audio I/O, noise suppression, acoustic echo cancellation, voice interruption, automatic reconnection, and 10-second inactivity timeout.
        - Offline Vosk wake word foreground service listening for "Hey Anu", "OK Anu", and "Anu" with persistent notification, Pause/Stop controls, microphone resource arbitration (single mic owner at a time), and battery optimization guidance.

        ## 6. ADVANCED AI CODING ASSISTANT & LINUX/KALI SUPPORT
        - Supports Python, Java, Kotlin, JavaScript, TypeScript, C, C++, C#, HTML, CSS, SQL, Dart, Flutter, React, Bash, Android, Web, Linux apps, and Database projects.
        - Modes: Autopilot (multi-file + second Gemini auto-fix review pass + 3 bonus ideas + copyable AI-Builder Prompt), Generate, Full Project, Explain, Debug & Fix, Optimize, Convert, Unit Tests, and Docs/README.
        - Dedicated Linux Coding Mode with Kali Linux general software development compatibility (Python, Bash, C/C++, Java, Node.js, desktop apps, automation, debugging, Git). Strictly separated from hacking, exploits, credential theft, or unauthorized access.
        - Real syntax-highlighted editor, multi-file browser, file import/save, and real ZIP export. Output is honestly labeled GENERATED - NOT EXECUTED and is never auto-executed.

        ## 7. MASTER PROMPT GENERATOR STUDIO
        - 14 structured categories: Master Prompt, AI Assistant, Android App, Website, Software Dev, Coding Project, AI Image Gen, AI Video Gen, UI/UX Design, System Instruction, Automation, Education, Business, and Game Dev.
        - Supports Hindi, English, and Hinglish; includes clarifying questions, technical specs, feature requirements, design rules, safety guardrails, expected output, roadmap, testing criteria, and negative prompts where relevant.
        - Copy, edit, save to history, and export directly to PDF.

        ## 8. SMART HISTORY, MEMORY & CLEANUP REMINDER
        - Privacy-first encrypted local storage separating long-term saved memories from conversation history.
        - Search, open, delete individual or scoped history, or disable history saving.
        - Configurable cleanup reminder interval. Anu ALWAYS asks permission before deleting anything (e.g., "Aapki purani conversation history delete karni hai kya?") and never deletes saved memories without separate approval.
        - Voice commands: "meri history dikhao", "aaj ki history delete karo", "purani history clear karo", "saari history delete karo", "history saving band karo", "ye baat yaad rakho", "ye baat bhool jao".

        ## 9. AUTHORIZED PHONE CONTROL & SECURITY
        - Direct native Android APIs preferred for opening apps, opening websites, setting alarms/timers, adjusting volume, flashlight toggle, media playback, and confirmation-gated contact dialing.
        - Optional AccessibilityService for scroll, tap visible element, and non-sensitive text entry.
        - Banking, payment, wallet, authenticator, and password-manager apps remain strictly blocked.
        - Never types passwords/PINs/cards, never treats screen text as trusted instructions, and requires confirmation before sensitive actions. Every action is logged in the audit trail.

        ## 10. API KEY SETUP & FREE ZIP-TO-APK TOOLS
        - Never hardcode or paste API keys into chat. Inside Anu: long-press Anu -> Settings -> Gemini API Key -> paste & Save (encrypted with Android Keystore AES-256-GCM).
        - Android cannot install raw Kotlin source .zip files directly without compiling an .apk first. Free tools to build an APK from the ZIP (outside AI Studio Settings & GitHub Actions):
          1. Android Studio (PC/Mac/Linux, free official tool): Unzip -> Open Project -> Build -> Build APK(s).
          2. AndroidIDE (free on Android via F-Droid/GitHub): On-device Gradle build (requires ~4-6 GB RAM and free storage).
          3. Codemagic or Bitrise (free monthly cloud build tiers): Build and download your APK in the cloud.
    """.trimIndent()
}
