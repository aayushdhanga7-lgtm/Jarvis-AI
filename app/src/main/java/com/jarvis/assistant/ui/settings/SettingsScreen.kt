package com.jarvis.assistant.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.AnuPdfExporter
import com.jarvis.assistant.data.JarvisSettings
import kotlinx.coroutines.launch
import com.jarvis.assistant.data.JarvisVoice
import com.jarvis.assistant.data.PreferredLanguage
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.ui.components.JarvisMonochromeCard
import com.jarvis.assistant.ui.components.JarvisSectionLabel
import com.jarvis.assistant.ui.components.JarvisStatusBadge
import com.jarvis.assistant.ui.components.JarvisSubScreenTopBar
import com.jarvis.assistant.ui.orb.OrbModelStyle
import com.jarvis.assistant.ui.theme.JarvisThemeMode
import com.jarvis.assistant.wake.VoskWakeStatus

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    wakeStatus: VoskWakeStatus,
    voskError: String?,
    onBack: () -> Unit,
    onSaveApiKey: (String) -> Boolean,
    onClearApiKey: () -> Unit,
    onSaveLiveModel: (String) -> Unit,
    onSaveTextModel: (String) -> Unit,
    onSelectVoice: (JarvisVoice) -> Unit,
    onPreviewVoice: (JarvisVoice) -> Unit,
    onSelectLanguage: (PreferredLanguage) -> Unit,
    onSetThemeMode: (JarvisThemeMode) -> Unit,
    onSelectOrbModel: (OrbModelStyle) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onImportVoskZip: (android.net.Uri) -> Unit,
    onToggleAutoMood: (Boolean) -> Unit,
    voiceEnrollProgress: Int,
    voiceEnrollBusy: Boolean,
    voiceEnrollStatus: String,
    onEnrollOwnerVoiceSample: () -> Unit,
    onClearOwnerVoice: () -> Unit,
    onToggleOwnerVoiceLock: (Boolean) -> Unit,
    onSetOwnerVoiceThreshold: (Float) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleHistorySaving: (Boolean) -> Unit,
    onSetCleanupIntervalDays: (Int) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCoding: () -> Unit,
    onOpenPrompts: () -> Unit,
    onOpenPhoneControl: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apiKeyInput by remember { mutableStateOf("") }
    var showKeyText by remember { mutableStateOf(false) }
    var liveModelInput by remember(settings.liveModel) { mutableStateOf(settings.liveModel) }
    var textModelInput by remember(settings.textModel) { mutableStateOf(settings.textModel) }

    val exportGuidePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = AnuPdfExporter.exportTextPdf(
                    context = context,
                    uri = uri,
                    title = "Anu AI — Master Specification & Guide",
                    subtitle = "Complete Architecture, Features, Voices, Linux/Kali Coding & Setup Guide",
                    bodyText = AnuPdfExporter.buildAnuMasterSpecification()
                )
                Toast.makeText(
                    context,
                    res.getOrElse { it.localizedMessage ?: "PDF export failed" },
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val a11yConnected = JarvisAccessibilityService.isConnected()

    val enrollMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onEnrollOwnerVoiceSample()
        else Toast.makeText(context, "Mic permission needed to record your voice sample.", Toast.LENGTH_SHORT).show()
    }

    val voskZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportVoskZip(uri)
    }

    val wakePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val micGranted = perms[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted) onToggleWakeWord(true)
        else Toast.makeText(context, "Microphone permission is required for wake word.", Toast.LENGTH_SHORT).show()
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            JarvisSubScreenTopBar(
                title = "Settings",
                subtitle = "Encrypted Local Configuration",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. API Key & Model Management
                item {
                    JarvisSectionLabel("1. API Key & Gemini Models")
                    JarvisMonochromeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Gemini API Key (Android Keystore AES-256)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            JarvisStatusBadge(label = if (settings.hasApiKey) "SAVED" else "UNSET", active = settings.hasApiKey)
                        }
                        if (settings.hasApiKey) {
                            Text(
                                "Stored key: ${settings.maskedApiKey}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            label = { Text("Enter Gemini API Key") },
                            placeholder = { Text("Never hardcoded or logged") },
                            singleLine = true,
                            visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKeyText = !showKeyText }) {
                                    Icon(
                                        if (showKeyText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_api_key_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val ok = onSaveApiKey(apiKeyInput)
                                    if (ok) {
                                        apiKeyInput = ""
                                        Toast.makeText(context, "API key encrypted & saved", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Encryption failed", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                enabled = apiKeyInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_save_key_btn")
                            ) {
                                Text("SAVE KEY", style = MaterialTheme.typography.labelLarge)
                            }
                            if (settings.hasApiKey) {
                                OutlinedButton(
                                    onClick = {
                                        onClearApiKey()
                                        Toast.makeText(context, "API key removed", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("CLEAR", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text("Live WebSocket Model", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(JarvisSettings.LIVE_MODEL_PRESETS) { preset ->
                                FilterChip(
                                    selected = settings.liveModel == preset,
                                    onClick = {
                                        liveModelInput = preset
                                        onSaveLiveModel(preset)
                                    },
                                    label = { Text(preset.removePrefix("models/"), style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = liveModelInput,
                                onValueChange = { liveModelInput = it },
                                singleLine = true,
                                label = { Text("Custom Live Model ID") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { onSaveLiveModel(liveModelInput) },
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("SET", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Text("Coding & Prompt Model", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(JarvisSettings.TEXT_MODEL_PRESETS) { preset ->
                                FilterChip(
                                    selected = settings.textModel == preset,
                                    onClick = {
                                        textModelInput = preset
                                        onSaveTextModel(preset)
                                    },
                                    label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Voice Selection & Live Preview
                item {
                    JarvisSectionLabel("2. Assistant Voice & Live Preview")
                    JarvisMonochromeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Active Voice: ${settings.voice.apiName}", style = MaterialTheme.typography.titleMedium)
                        }
                        JarvisVoice.entries.forEach { voice ->
                            val selected = settings.voice == voice
                            Surface(
                                onClick = { onSelectVoice(voice) },
                                color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(voice.apiName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                voice.tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            "${voice.subtitle} · ${voice.tone}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onSelectVoice(voice)
                                            onPreviewVoice(voice)
                                        },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("preview_voice_${voice.apiName.lowercase()}")
                                    ) {
                                        Text("PREVIEW", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        JarvisSectionLabel("Preferred Language")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PreferredLanguage.entries) { lang ->
                                FilterChip(
                                    selected = settings.preferredLanguage == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Offline Wake Word (Vosk)
                item {
                    JarvisSectionLabel("3. Offline Wake Word (Vosk)")
                    JarvisMonochromeCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hey Anu / OK Anu / Anu", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "On-device Vosk foreground service listening for Hey Anu, OK Anu, or Anu. Zero cloud audio uploaded while waiting.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.wakeWordEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (!wantEnable) {
                                        onToggleWakeWord(false)
                                    } else {
                                        val needed = mutableListOf<String>()
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                            needed.add(Manifest.permission.RECORD_AUDIO)
                                        }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            needed.add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        if (needed.isEmpty()) onToggleWakeWord(true)
                                        else wakePermLauncher.launch(needed.toTypedArray())
                                    }
                                },
                                modifier = Modifier.testTag("settings_wake_switch")
                            )
                        }
                        JarvisStatusBadge(label = wakeStatus.label, active = wakeStatus == VoskWakeStatus.LISTENING)
                        if (!voskError.isNullOrBlank()) {
                            Text(voskError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { voskZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("IMPORT MODEL ZIP", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = onOpenBatterySettings,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Outlined.BatteryAlert, contentDescription = "Battery optimization", modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            "Tip: Download vosk-model-small-en-us-0.15.zip and import it above. For screen-off listening, exclude Anu from battery optimization.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 3B. On-Device Owner Voice Lock ("Only My Voice")
                item {
                    JarvisSectionLabel("3B. Owner Voice Lock (My Voice Only)")
                    JarvisMonochromeCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Lock Anu to My Voice", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Verifies your voiceprint locally before starting live sessions. Encrypted inside Android Keystore AES-256.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.ownerVoiceLockEnabled && settings.hasOwnerVoiceprint,
                                enabled = settings.hasOwnerVoiceprint,
                                onCheckedChange = onToggleOwnerVoiceLock,
                                modifier = Modifier.testTag("settings_voice_lock_switch")
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            JarvisStatusBadge(
                                label = when {
                                    settings.ownerVoiceLockEnabled && settings.hasOwnerVoiceprint -> "LOCK ARMED"
                                    settings.hasOwnerVoiceprint -> "ENROLLED"
                                    else -> "NOT ENROLLED"
                                },
                                active = settings.ownerVoiceLockEnabled && settings.hasOwnerVoiceprint
                            )
                            Text(
                                text = "Samples: $voiceEnrollProgress / 3",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (voiceEnrollStatus.isNotBlank()) {
                            Text(
                                text = voiceEnrollStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) onEnrollOwnerVoiceSample()
                                    else enrollMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                enabled = !voiceEnrollBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("enroll_voice_button")
                            ) {
                                Text(
                                    text = if (voiceEnrollBusy) "RECORDING..."
                                    else if (settings.hasOwnerVoiceprint) "RE-ENROLL (${voiceEnrollProgress}/3)"
                                    else "ENROLL MY VOICE (${voiceEnrollProgress}/3)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (settings.hasOwnerVoiceprint) {
                                OutlinedButton(
                                    onClick = onClearOwnerVoice,
                                    enabled = !voiceEnrollBusy,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("clear_voice_lock_button")
                                ) {
                                    Text("CLEAR", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Text(
                            "Match Sensitivity",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            val levels = listOf(0.72f to "Relaxed", 0.78f to "Balanced", 0.85f to "Strict")
                            levels.forEach { (thresh, label) ->
                                val isSelected = kotlin.math.abs(settings.ownerVoiceThreshold - thresh) < 0.02f
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSetOwnerVoiceThreshold(thresh) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                )
                            }
                        }

                        Text(
                            "Honesty note: Lightweight on-device acoustic voiceprint gate for personal convenience — not bank-grade biometric security.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 4. Theme, Mood Colors & 3D Core Model
                item {
                    JarvisSectionLabel("4. Theme, Mood Colors & 3D Core")
                    JarvisMonochromeCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto Mood Colors & Emojis", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Shift orb color and expression automatically from chat mood & voice state.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoMoodEnabled,
                                onCheckedChange = onToggleAutoMood,
                                modifier = Modifier.testTag("settings_auto_mood_switch")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = settings.themeMode == JarvisThemeMode.BLACK,
                                onClick = { onSetThemeMode(JarvisThemeMode.BLACK) },
                                label = { Text("PURE BLACK", style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                            FilterChip(
                                selected = settings.themeMode == JarvisThemeMode.WHITE,
                                onClick = { onSetThemeMode(JarvisThemeMode.WHITE) },
                                label = { Text("PURE WHITE", style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text("3D Holographic Core Style (Drag on Home to Rotate)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OrbModelStyle.entries.forEach { style ->
                            val isSelected = settings.orbModelStyle == style
                            Surface(
                                onClick = { onSelectOrbModel(style) },
                                color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("orb_model_${style.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(style.label, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            style.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    JarvisStatusBadge(
                                        label = if (isSelected) "ACTIVE" else "USE",
                                        active = isSelected
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Phone Control Permission
                item {
                    JarvisSectionLabel("5. Phone Control Permission")
                    JarvisMonochromeCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Accessibility Service", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Financial, wallet, authenticator, and password apps remain strictly blocked.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            JarvisStatusBadge(
                                label = if (a11yConnected) "ON" else "OFF",
                                active = a11yConnected
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("ENABLE ACCESSIBILITY", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = onOpenPhoneControl,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("OPEN HUB", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // 6. History & Cleanup Reminder Interval
                item {
                    JarvisSectionLabel("6. History, Memory & Cleanup Reminder")
                    JarvisMonochromeCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Save Conversation History", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Auto-cleanup always asks permission before deleting anything.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.historySavingEnabled,
                                onCheckedChange = onToggleHistorySaving
                            )
                        }
                        Text("Cleanup Reminder Interval", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(JarvisSettings.CLEANUP_INTERVAL_OPTIONS) { (days, label) ->
                                FilterChip(
                                    selected = settings.cleanupReminderDays == days,
                                    onClick = { onSetCleanupIntervalDays(days) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                }

                // 7. Workspaces & Quick Hubs
                item {
                    JarvisSectionLabel("7. Workspaces & Data")
                    SettingsNavRow(
                        icon = Icons.Outlined.History,
                        title = "History & Long-Term Memory",
                        subtitle = "Search, approve, export, or delete with verification",
                        onClick = onOpenHistory
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingsNavRow(
                        icon = Icons.Outlined.Code,
                        title = "Coding Workspace",
                        subtitle = "19 stacks + Linux / Kali Linux Dev Mode",
                        onClick = onOpenCoding
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingsNavRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "Master Prompt Studio",
                        subtitle = "14 structured prompt engineering templates",
                        onClick = onOpenPrompts
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingsNavRow(
                        icon = Icons.Outlined.PhoneAndroid,
                        title = "Phone Control Hub",
                        subtitle = "Native device controls & audit log",
                        onClick = onOpenPhoneControl
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingsNavRow(
                        icon = Icons.Outlined.PictureAsPdf,
                        title = "Export Anu Master Guide (PDF)",
                        subtitle = "Save complete Anu specification, commands & setup PDF",
                        onClick = { exportGuidePdfLauncher.launch("Anu_AI_Master_Specification.pdf") }
                    )
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}
