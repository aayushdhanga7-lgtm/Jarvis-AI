package com.jarvis.assistant.coding

import android.content.Context
import android.net.Uri
import com.jarvis.assistant.data.CodeProjectEntity
import com.jarvis.assistant.data.JarvisRepository
import com.jarvis.assistant.live.GeminiRestClient
import com.jarvis.assistant.live.GeminiTextResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class CodingMode(val label: String, val instruction: String) {
    AUTOPILOT(
        "Autopilot",
        "Generate a complete multi-file project, then run an automatic second self-audit & bug-fix pass, propose 3 clever bonus feature ideas, and create a ready-to-copy AI-Builder Prompt for handing to another AI assistant."
    ),
    GENERATE("Generate", "Generate complete, working, production-ready source code matching the user's requirements. Include project structure, setup, and run steps."),
    PROJECT("Full Project", "Architect and generate a multi-file project with clear directory tree, all essential source files, dependency manifest, README, and run instructions."),
    EXPLAIN("Explain", "Explain the supplied code clearly line by line in simple language. Highlight architecture, complexity, and edge cases."),
    DEBUG("Debug & Fix", "Identify all bugs, logic flaws, and compiler/interpreter errors in the code. Explain root causes and provide the complete corrected version."),
    OPTIMIZE("Optimize", "Refactor and optimize the code for readability, maintainability, and performance while preserving behavior."),
    CONVERT("Convert", "Convert the supplied code faithfully to the target programming language using idiomatic patterns and dependencies."),
    TESTS("Unit Tests", "Generate thorough unit tests covering normal cases, edge cases, and failure paths, plus instructions to run them."),
    DOCS("Docs / README", "Generate concise technical documentation and a clean README with prerequisites, installation, usage, and architecture notes.")
}

enum class ProgrammingLanguage(val label: String, val extension: String, val linuxCompatible: Boolean = true) {
    PYTHON("Python", "py"),
    KOTLIN("Kotlin", "kt"),
    JAVA("Java", "java"),
    JAVASCRIPT("JavaScript", "js"),
    TYPESCRIPT("TypeScript", "ts"),
    C("C", "c"),
    CPP("C++", "cpp"),
    CSHARP("C#", "cs"),
    BASH("Bash", "sh"),
    SQL("SQL", "sql"),
    HTML("HTML", "html"),
    CSS("CSS", "css"),
    DART("Dart", "dart"),
    FLUTTER("Flutter", "dart"),
    REACT("React", "tsx"),
    ANDROID("Android", "kt", linuxCompatible = false),
    WEB("Web App", "html"),
    LINUX_APP("Linux App", "py"),
    DATABASE("Database", "sql")
}

data class CodeFileArtifact(
    val path: String,
    val language: String,
    val content: String
)

data class CodingResponse(
    val rawOutput: String,
    val files: List<CodeFileArtifact>,
    val verificationStatus: String = "GENERATED — NOT EXECUTED",
    val linuxMode: Boolean,
    val fixesAppliedSummary: String = "",
    val bonusIdeas: List<String> = emptyList(),
    val aiBuilderPrompt: String = "",
    val autoFixedPassRan: Boolean = false
)

/**
 * Master AI Coding, Auto-Fix Self-Audit, Smart Ideas, AI-Builder Prompt, & Real ZIP Export engine.
 * Never executes generated code automatically and never claims unverified compilation/execution.
 */
class CodingEngine(
    private val restClient: GeminiRestClient,
    private val repository: JarvisRepository
) {
    suspend fun runCodingTask(
        mode: CodingMode,
        language: ProgrammingLanguage,
        linuxMode: Boolean,
        userRequest: String,
        existingCode: String = "",
        targetLanguageForConvert: ProgrammingLanguage? = null
    ): Result<CodingResponse> {
        if (mode == CodingMode.AUTOPILOT) {
            return runAutopilotWithAutoFix(
                language = language,
                linuxMode = linuxMode,
                userRequest = userRequest,
                existingCode = existingCode
            )
        }

        val settings = repository.settings.value
        val apiKey = repository.securePreferences.getApiKey()

        val linuxBlock = buildLinuxBlock(linuxMode)
        val systemInstruction = """
            You are ANU, a sweet, clever, senior software architect and coding buddy.
            Understand Hindi, English, and Hinglish instructions naturally. Reply in the user's preferred language style for explanations while keeping code clean and idiomatic.
            Primary Language/Stack: ${language.label}
            Mode: ${mode.label} — ${mode.instruction}
            $linuxBlock
            CRITICAL INTEGRITY RULES:
            - NEVER claim you compiled, executed, or tested the code unless real execution output was supplied.
            - Explicitly label output as generated/unexecuted when providing run instructions.
            - When generating multiple files, delimit each file clearly using:
              ### FILE: path/to/filename.ext
              ```language
              <complete file content>
              ```
            - Include installation & execution steps after the files.
        """.trimIndent()

        val promptBuilder = StringBuilder()
        promptBuilder.append("Task: ").append(userRequest.trim()).append("\n")
        if (mode == CodingMode.CONVERT && targetLanguageForConvert != null) {
            promptBuilder.append("Convert from ${language.label} to ${targetLanguageForConvert.label}.\n")
        }
        if (existingCode.isNotBlank()) {
            promptBuilder.append("\nExisting source code:\n```\n").append(existingCode.trim()).append("\n```\n")
        }

        return when (
            val result = restClient.generate(
                apiKey = apiKey,
                model = settings.textModel,
                systemInstruction = systemInstruction,
                userPrompt = promptBuilder.toString(),
                temperature = 0.25
            )
        ) {
            is GeminiTextResult.Success -> {
                val files = parseCodeFiles(result.text, language.extension)
                Result.success(
                    CodingResponse(
                        rawOutput = result.text,
                        files = files,
                        verificationStatus = "GENERATED — NOT EXECUTED",
                        linuxMode = linuxMode
                    )
                )
            }
            is GeminiTextResult.Error -> Result.failure(IllegalStateException(result.message))
        }
    }

    /**
     * Two-pass Autopilot:
     * 1) Generates full working source code & project files.
     * 2) Automatically runs a second Gemini self-audit/auto-fix review pass that repairs issues,
     *    lists fixes made, proposes 3 bonus feature ideas, and writes a ready-to-copy AI-Builder prompt.
     */
    suspend fun runAutopilotWithAutoFix(
        language: ProgrammingLanguage,
        linuxMode: Boolean,
        userRequest: String,
        existingCode: String = ""
    ): Result<CodingResponse> {
        val draftResult = runCodingTask(
            mode = CodingMode.PROJECT,
            language = language,
            linuxMode = linuxMode,
            userRequest = userRequest,
            existingCode = existingCode
        )
        val draft = draftResult.getOrElse { return Result.failure(it) }
        return runAutoFixAudit(
            language = language,
            linuxMode = linuxMode,
            userRequest = userRequest,
            codeToAudit = draft.rawOutput
        )
    }

    /**
     * Runs a real Gemini self-audit & auto-fix pass over existing/generated code,
     * returning repaired files, a summary of fixes applied, 3 bonus ideas, and an AI-Builder blueprint prompt.
     */
    suspend fun runAutoFixAudit(
        language: ProgrammingLanguage,
        linuxMode: Boolean,
        userRequest: String,
        codeToAudit: String
    ): Result<CodingResponse> {
        val settings = repository.settings.value
        val apiKey = repository.securePreferences.getApiKey()
        val linuxBlock = buildLinuxBlock(linuxMode)

        val systemInstruction = """
            You are ANU in MASTER AUTO-FIX ARCHITECT mode.
            Perform a strict code review & self-repair pass on the provided ${language.label} code/project:
            1. Find and fix syntax bugs, missing imports, type mismatches, null-safety issues, broken references, and edge cases.
            2. Output ALL complete fixed files using exact delimiters:
               ### FILE: path/to/file.ext
               ```language
               <full corrected content>
               ```
            3. After all files, output these EXACT 3 sections:
               ### FIXES_APPLIED
               - <bullet list of bugs/issues found and fixed, or confirm no bugs found>

               ### BONUS_IDEAS
               - <idea 1: practical cool upgrade>
               - <idea 2: UX or automation upgrade>
               - <idea 3: smart future feature>

               ### AI_BUILDER_PROMPT
               <A clean, complete, copy-paste-ready master prompt written so any other AI coding assistant can build this entire project from scratch effortlessly, including architecture, stack, files, UI style, and verification checklist.>
            $linuxBlock
            INTEGRITY RULE: Never claim code was actually compiled or executed on-device. Write in friendly, clear Hinglish/English matching the user's style.
        """.trimIndent()

        val userPrompt = """
            Original goal: ${userRequest.ifBlank { "Audit, fix, and improve the code below." }}

            Code/Draft to audit and auto-fix:
            $codeToAudit
        """.trimIndent()

        return when (
            val result = restClient.generate(
                apiKey = apiKey,
                model = settings.textModel,
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                temperature = 0.2
            )
        ) {
            is GeminiTextResult.Success -> {
                val text = result.text
                val files = parseCodeFiles(text, language.extension)
                val parsed = parseAutopilotSections(text)
                Result.success(
                    CodingResponse(
                        rawOutput = text,
                        files = files,
                        verificationStatus = "AUTO-FIXED DRAFT — NOT EXECUTED",
                        linuxMode = linuxMode,
                        fixesAppliedSummary = parsed.fixesSummary,
                        bonusIdeas = parsed.bonusIdeas,
                        aiBuilderPrompt = parsed.aiBuilderPrompt,
                        autoFixedPassRan = true
                    )
                )
            }
            is GeminiTextResult.Error -> Result.failure(IllegalStateException(result.message))
        }
    }

    /**
     * Packages generated files + README.md + AI_BUILDER_PROMPT.md + optional GitHub Actions APK workflow
     * into a real .zip archive at the SAF document Uri chosen by the user (zero storage permissions needed).
     */
    suspend fun exportProjectZip(
        context: Context,
        uri: Uri,
        projectTitle: String,
        language: ProgrammingLanguage,
        files: List<CodeFileArtifact>,
        rawOutput: String,
        fixesSummary: String,
        bonusIdeas: List<String>,
        aiBuilderPrompt: String,
        includeAndroidApkWorkflow: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val outStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open destination ZIP file."))

            var entryCount = 0
            val addedNames = mutableSetOf<String>()

            ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
                fun writeEntry(rawName: String, content: String) {
                    val safeName = sanitizeZipEntryPath(rawName)
                    if (safeName.isEmpty() || !addedNames.add(safeName)) return
                    zos.putNextEntry(ZipEntry(safeName))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                    entryCount++
                }

                if (files.isNotEmpty()) {
                    files.forEach { file ->
                        writeEntry(file.path, file.content)
                    }
                } else if (rawOutput.isNotBlank()) {
                    writeEntry("main.${language.extension}", rawOutput)
                }

                val readmeText = buildReadmeContent(
                    title = projectTitle.ifBlank { "${language.label} Project" },
                    language = language,
                    files = files,
                    fixesSummary = fixesSummary,
                    bonusIdeas = bonusIdeas
                )
                writeEntry("README.md", readmeText)

                val promptText = aiBuilderPrompt.ifBlank {
                    "Build this ${language.label} project:\n\n$projectTitle\n\nFiles:\n" +
                        files.joinToString("\n") { "- ${it.path}" }
                }
                writeEntry("AI_BUILDER_PROMPT.md", promptText)

                if (includeAndroidApkWorkflow) {
                    writeEntry(".github/workflows/build-apk.yml", ANDROID_APK_WORKFLOW_YAML)
                }
            }

            Result.success(entryCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveProject(
        title: String,
        language: ProgrammingLanguage,
        linuxMode: Boolean,
        promptSummary: String,
        files: List<CodeFileArtifact>,
        verificationStatus: String = "GENERATED — NOT EXECUTED",
        notes: String = ""
    ): Long {
        val arr = JSONArray()
        files.forEach { f ->
            arr.put(
                JSONObject()
                    .put("path", f.path)
                    .put("language", f.language)
                    .put("content", f.content)
            )
        }
        return repository.saveCodeProject(
            CodeProjectEntity(
                title = title.trim().ifBlank { "${language.label} Project" },
                language = language.label,
                linuxMode = linuxMode,
                promptSummary = promptSummary.take(240),
                filesJson = arr.toString(),
                verificationStatus = verificationStatus,
                notes = notes
            )
        )
    }

    private fun buildLinuxBlock(linuxMode: Boolean): String = if (linuxMode) {
        """
        LINUX & KALI LINUX GENERAL SOFTWARE DEVELOPMENT MODE:
        - Produce clean, POSIX/Debian/Kali-compatible code and standard dev tooling steps (apt, python3-venv, gcc/g++, javac, node/npm, git).
        - Support file-processing, desktop GUI/CLI utilities, build systems, debugging, and dependency management.
        - SAFETY BOUNDARY: Keep strictly to legitimate general software development. Refuse hacking, credential theft, vulnerability exploitation, network attacks, bypasses, or unauthorized access functionality.
        """.trimIndent()
    } else {
        "Standard cross-platform software development mode."
    }

    private fun buildReadmeContent(
        title: String,
        language: ProgrammingLanguage,
        files: List<CodeFileArtifact>,
        fixesSummary: String,
        bonusIdeas: List<String>
    ): String = buildString {
        appendLine("# $title")
        appendLine()
        appendLine("Generated by **Anu AI Assistant** (${language.label}).")
        appendLine("> **Status:** GENERATED — NOT EXECUTED. Review code before running or building.")
        appendLine()
        appendLine("## Files Included")
        if (files.isEmpty()) {
            appendLine("- `main.${language.extension}`")
        } else {
            files.forEach { appendLine("- `${sanitizeZipEntryPath(it.path)}`") }
        }
        appendLine("- `AI_BUILDER_PROMPT.md` (Ready-to-paste prompt for another AI assistant)")
        if (fixesSummary.isNotBlank()) {
            appendLine()
            appendLine("## Auto-Fix Review Notes")
            appendLine(fixesSummary)
        }
        if (bonusIdeas.isNotEmpty()) {
            appendLine()
            appendLine("## Bonus Feature Ideas")
            bonusIdeas.forEach { appendLine("- $it") }
        }
    }

    companion object {
        data class AutopilotSections(
            val fixesSummary: String,
            val bonusIdeas: List<String>,
            val aiBuilderPrompt: String
        )

        /**
         * Strips traversal segments, backslashes, and leading slashes to keep ZIP entries strictly safe.
         */
        fun sanitizeZipEntryPath(raw: String): String {
            val normalized = raw
                .replace('\\', '/')
                .replace("\u0000", "")
                .trim()
                .trimStart('/')
            val safeParts = normalized.split('/')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "." && it != ".." }
                .map { part -> part.replace(Regex("""[<>:"|?*]"""), "_") }
            return safeParts.joinToString("/")
        }

        fun parseAutopilotSections(markdown: String): AutopilotSections {
            val fixesRaw = extractSection(markdown, "FIXES_APPLIED", listOf("BONUS_IDEAS", "AI_BUILDER_PROMPT"))
            val ideasRaw = extractSection(markdown, "BONUS_IDEAS", listOf("AI_BUILDER_PROMPT", "FIXES_APPLIED"))
            val promptRaw = extractSection(markdown, "AI_BUILDER_PROMPT", emptyList())

            val ideas = ideasRaw.lines()
                .map { it.trim().removePrefix("-").removePrefix("*").trim() }
                .filter { it.length > 4 }
                .take(5)

            return AutopilotSections(
                fixesSummary = fixesRaw.trim(),
                bonusIdeas = ideas,
                aiBuilderPrompt = promptRaw.trim()
            )
        }

        private fun extractSection(text: String, heading: String, stopHeadings: List<String>): String {
            val startRegex = Regex("""###\s*$heading\s*:?\s*\n""", RegexOption.IGNORE_CASE)
            val match = startRegex.find(text) ?: return ""
            val after = text.substring(match.range.last + 1)
            if (stopHeadings.isEmpty()) return after.trim()
            var endIdx = after.length
            stopHeadings.forEach { stop ->
                val stopMatch = Regex("""###\s*$stop\s*:?""", RegexOption.IGNORE_CASE).find(after)
                if (stopMatch != null && stopMatch.range.first < endIdx) {
                    endIdx = stopMatch.range.first
                }
            }
            return after.substring(0, endIdx).trim()
        }

        fun parseCodeFiles(markdown: String, fallbackExt: String): List<CodeFileArtifact> {
            val files = mutableListOf<CodeFileArtifact>()
            val headerRegex = Regex(
                """###\s*FILE:\s*([^\n]+)\s*\n```([a-zA-Z0-9_+#-]*)\n([\s\S]*?)```""",
                RegexOption.MULTILINE
            )
            headerRegex.findAll(markdown).forEach { m ->
                val path = m.groupValues[1].trim().trim('`', '*', ' ')
                val lang = m.groupValues[2].trim().ifEmpty { fallbackExt }
                val code = m.groupValues[3].trimEnd()
                if (path.isNotEmpty() && code.isNotEmpty()) {
                    files.add(CodeFileArtifact(path, lang, code))
                }
            }
            if (files.isEmpty()) {
                val blockRegex = Regex("""```([a-zA-Z0-9_+#-]*)\n([\s\S]*?)```""", RegexOption.MULTILINE)
                blockRegex.findAll(markdown).forEachIndexed { idx, m ->
                    val lang = m.groupValues[1].trim().ifEmpty { fallbackExt }
                    val code = m.groupValues[2].trimEnd()
                    if (code.isNotEmpty()) {
                        val ext = extensionForFence(lang, fallbackExt)
                        val name = if (idx == 0) "main.$ext" else "module_${idx + 1}.$ext"
                        files.add(CodeFileArtifact(name, lang, code))
                    }
                }
            }
            return files
        }

        fun deserializeFiles(filesJson: String): List<CodeFileArtifact> {
            return try {
                val arr = JSONArray(filesJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            CodeFileArtifact(
                                path = obj.optString("path", "file_${i + 1}.txt"),
                                language = obj.optString("language", "txt"),
                                content = obj.optString("content", "")
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun extensionForFence(fence: String, fallback: String): String {
            return when (fence.lowercase()) {
                "python", "py" -> "py"
                "kotlin", "kt" -> "kt"
                "java" -> "java"
                "javascript", "js" -> "js"
                "typescript", "ts" -> "ts"
                "tsx" -> "tsx"
                "c" -> "c"
                "cpp", "c++" -> "cpp"
                "cs", "csharp" -> "cs"
                "bash", "sh", "shell" -> "sh"
                "sql" -> "sql"
                "html" -> "html"
                "css" -> "css"
                "dart" -> "dart"
                "json" -> "json"
                "xml" -> "xml"
                "yaml", "yml" -> "yml"
                "md", "markdown" -> "md"
                else -> fallback
            }
        }

        private val ANDROID_APK_WORKFLOW_YAML = """
            name: Build Debug APK
            on:
              push:
                branches: [ main, master ]
              workflow_dispatch:
            jobs:
              build:
                runs-on: ubuntu-latest
                steps:
                  - uses: actions/checkout@v4
                  - uses: actions/setup-java@v4
                    with:
                      distribution: 'temurin'
                      java-version: '21'
                  - uses: android-actions/setup-android@v3
                  - name: Build Debug APK
                    run: |
                      chmod +x gradlew || true
                      ./gradlew :app:assembleDebug --stacktrace
                  - name: Upload APK Artifact
                    uses: actions/upload-artifact@v4
                    with:
                      name: app-debug-apk
                      path: app/build/outputs/apk/debug/*.apk
        """.trimIndent()
    }
}
