package com.jarvis.assistant.ui.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.JarvisSettings
import com.jarvis.assistant.memory.HistoryDeleteScope
import com.jarvis.assistant.tools.PendingPhoneAction
import com.jarvis.assistant.ui.orb.FibonacciOrb
import com.jarvis.assistant.ui.orb.MoodBackdrop
import com.jarvis.assistant.ui.orb.OrbModelStyle
import com.jarvis.assistant.ui.orb.OrbMood
import com.jarvis.assistant.ui.orb.OrbVisualState
import com.jarvis.assistant.ui.theme.JarvisThemeMode

data class HomeUiState(
    val orbState: OrbVisualState = OrbVisualState.STANDBY,
    val orbMood: OrbMood = OrbMood.CALM,
    val isManualMood: Boolean = false,
    val isQuietMode: Boolean = false,
    val controlsRevealed: Boolean = false,
    val showChatInput: Boolean = false,
    val showOrbBack: Boolean = false,
    val audioLevel: Float = 0f,
    val liveCaption: String = "",
    val statusNotice: String = "",
    val isLiveActive: Boolean = false,
    val wakeStatusLabel: String = "",
    val settings: JarvisSettings = JarvisSettings(),
    val pendingDeleteScope: HistoryDeleteScope? = null,
    val pendingDeletePrompt: String = "",
    val pendingCleanupCount: Int = 0,
    val pendingDialAction: PendingPhoneAction.DialContact? = null
)

/**
 * Pure full-screen Anu Home:
 * By default ONLY the animated 3D mood-adaptive Anu orb + dreamy MoodBackdrop fill the screen,
 * with strictly 2 subtle controls: Voice (mic) and Keep Quiet (🤫).
 * Every other option (header, mood strip, spin/model pills, chat box, bottom dock) stays hidden
 * until the user explicitly asks Anu by voice (e.g. "options dikhao", "chat dikhao", "settings kholo")
 * or long-presses Anu.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onToggleLiveVoice: () -> Unit,
    onStopAll: () -> Unit,
    onToggleKeepQuiet: () -> Unit,
    onToggleControlsRevealed: () -> Unit,
    onHideControls: () -> Unit,
    onToggleChatInput: () -> Unit,
    onToggleOrbBack: () -> Unit,
    onSendTypedCommand: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onCycleOrbModel: () -> Unit,
    onSelectMood: (OrbMood?) -> Unit,
    onDockToSide: () -> Unit,
    isDockedSideMode: Boolean = false,
    onOpenSettings: () -> Unit,
    onOpenCoding: () -> Unit,
    onOpenPrompts: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPhoneControl: () -> Unit,
    onConfirmDeleteHistory: () -> Unit,
    onDismissDeleteHistory: () -> Unit,
    onConfirmDialContact: () -> Unit,
    onDismissDialContact: () -> Unit,
    onDismissStatusNotice: () -> Unit
) {
    val context = LocalContext.current
    var commandText by remember { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleLiveVoice()
    }

    val handleVoiceTap = {
        if (uiState.isLiveActive) {
            onStopAll()
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) onToggleLiveVoice()
            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isDarkTheme = uiState.settings.themeMode == JarvisThemeMode.BLACK

    val isWaveMatrix = uiState.settings.orbModelStyle == OrbModelStyle.WAVE_MATRIX

    Surface(
        color = if (isDarkTheme && isWaveMatrix) Color(0xFF020105) else MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Dreamy mood-adaptive backdrop, or sleek OLED void-black with voice glow for WAVE_MATRIX
            MoodBackdrop(
                mood = uiState.orbMood,
                isDark = isDarkTheme,
                useSleekDarkPalette = isWaveMatrix,
                isVoiceActive = uiState.isLiveActive,
                audioLevel = uiState.audioLevel,
                modifier = Modifier.fillMaxSize()
            )

            // Centerpiece: Full-screen Anu 3D orb + strictly 2 subtle controls (Voice & Keep Quiet 🤫)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .imePadding(),
                contentAlignment = Alignment.Center
            ) {
                val orbSize = min(maxWidth, maxHeight * 0.74f).coerceIn(270.dp, 460.dp)

                if (!isDockedSideMode) {
                    FibonacciOrb(
                        state = uiState.orbState,
                        audioLevel = uiState.audioLevel,
                        particleColor = MaterialTheme.colorScheme.onBackground,
                        mutedParticleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modelStyle = uiState.settings.orbModelStyle,
                        mood = uiState.orbMood,
                        showBack = uiState.showOrbBack,
                        onClick = handleVoiceTap,
                        onLongClick = onToggleControlsRevealed,
                        modifier = Modifier
                            .size(orbSize)
                            .testTag("jarvis_orb")
                    )
                }

                // Minimal bottom floating action pair: ONLY Voice + Keep Quiet (🤫) when hidden
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Only show brief notice if needed (e.g. missing key hint / voice lock rejection)
                    if (uiState.statusNotice.isNotBlank() && !uiState.isQuietMode) {
                        Text(
                            text = uiState.statusNotice,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("home_minimal_notice")
                        )
                    }

                    // Strictly 2 pure controls visible by default: Voice + Keep Quiet 🤫
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val voiceAccentBrush = Brush.linearGradient(
                            colors = listOf(Color(0xFF8B5CF6), Color(0xFFD946EF), Color(0xFFFF6B35))
                        )
                        Surface(
                            onClick = handleVoiceTap,
                            shape = CircleShape,
                            color = when {
                                uiState.isLiveActive && isWaveMatrix -> Color(0xFFB832C9)
                                uiState.isLiveActive -> uiState.orbMood.primaryColor
                                isWaveMatrix -> Color(0xFF13111C).copy(alpha = 0.88f)
                                else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
                            },
                            border = if (isWaveMatrix) {
                                BorderStroke(width = 1.7.dp, brush = voiceAccentBrush)
                            } else {
                                BorderStroke(
                                    width = 1.5.dp,
                                    color = uiState.orbMood.primaryColor.copy(alpha = if (uiState.isLiveActive) 1f else 0.75f)
                                )
                            },
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(62.dp)
                                .testTag("voice_action_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (uiState.isLiveActive) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                    contentDescription = if (uiState.isLiveActive) "Stop voice" else "Talk to Anu",
                                    tint = if (uiState.isLiveActive) Color.White
                                    else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onToggleKeepQuiet,
                            shape = CircleShape,
                            color = if (uiState.isQuietMode) uiState.orbMood.secondaryColor.copy(alpha = 0.36f)
                            else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f),
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (uiState.isQuietMode) uiState.orbMood.secondaryColor
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(62.dp)
                                .testTag("keep_quiet_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "🤫",
                                    fontSize = 24.sp
                                )
                            }
                        }
                    }

                    // Hidden extra controls — appear ONLY when user asks Anu by voice or long-presses Anu
                    AnimatedVisibility(
                        visible = uiState.controlsRevealed,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Model cycle + Front/Back Spin pills
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = onCycleOrbModel,
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                    border = BorderStroke(1.dp, uiState.orbMood.primaryColor.copy(alpha = 0.55f)),
                                    modifier = Modifier.testTag("cycle_orb_model_chip")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = "${uiState.settings.orbModelStyle.label} · 3D",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (uiState.settings.orbModelStyle == OrbModelStyle.AURA_COMPANION) {
                                    Surface(
                                        onClick = onToggleOrbBack,
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (uiState.showOrbBack) uiState.orbMood.primaryColor.copy(alpha = 0.25f)
                                        else MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (uiState.showOrbBack) uiState.orbMood.primaryColor
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.testTag("flip_orb_back_chip")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = if (uiState.showOrbBack) "↺ FACE" else "↻ BACK",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                        }
                                    }
                                }
                            }

                            // Mood Emoji Strip
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mood_emoji_strip")
                            ) {
                                item {
                                    val autoActive = !uiState.isManualMood
                                    Surface(
                                        onClick = { onSelectMood(null) },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (autoActive) uiState.orbMood.primaryColor.copy(alpha = 0.25f)
                                        else MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (autoActive) uiState.orbMood.primaryColor
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("mood_chip_auto")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                text = "AUTO",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                        }
                                    }
                                }
                                items(OrbMood.entries) { mood ->
                                    val selected = uiState.isManualMood && uiState.orbMood == mood
                                    Surface(
                                        onClick = { onSelectMood(mood) },
                                        shape = CircleShape,
                                        color = if (selected) mood.primaryColor.copy(alpha = 0.30f)
                                        else MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) mood.primaryColor
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("mood_chip_${mood.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = mood.emoji, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            }

                            // Chat Input Bar (only visible if user explicitly asks for chat!)
                            AnimatedVisibility(visible = uiState.showChatInput) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = commandText,
                                        onValueChange = { commandText = it },
                                        placeholder = {
                                            Text("Ask Anu...", style = MaterialTheme.typography.bodyMedium)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(999.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = uiState.orbMood.primaryColor,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                            focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                            unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.75f)
                                        ),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        keyboardActions = KeyboardActions(
                                            onSend = {
                                                if (commandText.isNotBlank()) {
                                                    onSendTypedCommand(commandText)
                                                    commandText = ""
                                                }
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_command_input")
                                    )
                                    Surface(
                                        onClick = {
                                            if (commandText.isNotBlank()) {
                                                onSendTypedCommand(commandText)
                                                commandText = ""
                                            }
                                        },
                                        shape = CircleShape,
                                        color = uiState.orbMood.primaryColor,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("home_command_send")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Send",
                                                tint = MaterialTheme.colorScheme.background,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Utility Dock (Code, Prompts, History, Control, Chat)
                            Surface(
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HomeDockIcon(Icons.Outlined.Code, "Code", onOpenCoding, tag = "dock_coding")
                                    HomeDockIcon(Icons.Outlined.AutoAwesome, "Prompts", onOpenPrompts, tag = "dock_prompts")
                                    HomeDockIcon(Icons.Outlined.History, "History", onOpenHistory, tag = "dock_history")
                                    HomeDockIcon(Icons.Outlined.PhoneAndroid, "Control", onOpenPhoneControl, tag = "dock_control")
                                    HomeDockIcon(
                                        icon = Icons.Outlined.Keyboard,
                                        label = "Chat",
                                        onClick = onToggleChatInput,
                                        highlighted = uiState.showChatInput,
                                        tag = "dock_type"
                                    )
                                }
                            }
                        }
                    }
                }

                // Hidden Header Bar (appears ONLY when controlsRevealed == true)
                AnimatedVisibility(
                    visible = uiState.controlsRevealed,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(uiState.orbMood.primaryColor)
                            )
                            Text(
                                text = "ANU ${uiState.orbMood.emoji}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(onClick = onDockToSide, modifier = Modifier.testTag("dock_side_toggle_button")) {
                            Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = "Dock Anu to side", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("theme_toggle_button")) {
                            Icon(Icons.Outlined.Contrast, contentDescription = "Switch theme", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("settings_button")) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onHideControls, modifier = Modifier.testTag("hide_controls_button")) {
                            Icon(Icons.Outlined.Close, contentDescription = "Hide options", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    // Confirmation-gated History Deletion Dialog
    if (uiState.pendingDeleteScope != null) {
        AlertDialog(
            onDismissRequest = onDismissDeleteHistory,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = {
                Text("Confirm History Cleanup", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            },
            text = {
                Text(
                    text = uiState.pendingDeletePrompt.ifBlank {
                        "Aapki purani conversation history delete karni hai kya? Saved long-term memories will NOT be deleted."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteHistory,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("confirm_delete_history_btn")
                ) { Text("DELETE") }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteHistory, modifier = Modifier.testTag("cancel_delete_history_btn")) {
                    Text("KEEP", color = MaterialTheme.colorScheme.onBackground)
                }
            }
        )
    }

    // Confirmation-gated Dial Contact Dialog
    val dial = uiState.pendingDialAction
    if (dial != null) {
        AlertDialog(
            onDismissRequest = onDismissDialContact,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Confirm Call", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground) },
            text = {
                Text(
                    "Open dialer to call ${dial.displayName} (${dial.phoneNumber})?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDialContact,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) { Text("OPEN DIALER") }
            },
            dismissButton = {
                TextButton(onClick = onDismissDialContact) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onBackground)
                }
            }
        )
    }
}

@Composable
private fun HomeDockIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background.copy(alpha = 0.0f),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
