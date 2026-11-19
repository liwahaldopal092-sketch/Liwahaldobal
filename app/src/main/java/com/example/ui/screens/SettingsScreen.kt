package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AudioSettings
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.audio.SfxCue
import com.example.ui.components.EsportsScreenBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    state: ClubUiState,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onUpdateAudioSettings: (AudioSettings) -> Unit,
    onPlayTestSfx: (SfxCue) -> Unit,
    onOpenAccountSecurity: () -> Unit,
    onOpenCallHistory: () -> Unit,
    onOpenAdminPortal: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val audio = state.audioSettings

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("settings_screen")
        ) {
            SubScreenTopBar(
                title = s.settingsTitle,
                subtitle = if (isAr) "المظهر، اللغة، الصوت والموسيقى، والأمان" else "Theme, Language, Audio & Account Security",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("settings_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dark / Light Theme
                item {
                    GlassCard(accentColor = MaterialTheme.colorScheme.primary) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (state.darkThemeEnabled) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isAr) "مظهر التطبيق (ليلي / نهاري)" else "Appearance Theme (Dark / Light)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = state.darkThemeEnabled,
                                onClick = { onSetDarkTheme(true); onPlayTestSfx(SfxCue.CLICK) },
                                leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(if (isAr) "الوضع الداكن" else "Dark Mode") },
                                modifier = Modifier.weight(1f).testTag("theme_mode_dark_chip")
                            )
                            FilterChip(
                                selected = !state.darkThemeEnabled,
                                onClick = { onSetDarkTheme(false); onPlayTestSfx(SfxCue.CLICK) },
                                leadingIcon = { Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(if (isAr) "الوضع الفاتح" else "Light Mode") },
                                modifier = Modifier.weight(1f).testTag("theme_mode_light_chip")
                            )
                        }
                    }
                }

                // Language Switcher
                item {
                    GlassCard(accentColor = MaterialTheme.colorScheme.secondary) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(s.languageSwitcher, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = lang == AppLanguage.AR,
                                onClick = { onSetLanguage(AppLanguage.AR); onPlayTestSfx(SfxCue.CLICK) },
                                label = { Text("العربية (RTL)") },
                                modifier = Modifier.weight(1f).testTag("lang_chip_ar")
                            )
                            FilterChip(
                                selected = lang == AppLanguage.EN,
                                onClick = { onSetLanguage(AppLanguage.EN); onPlayTestSfx(SfxCue.CLICK) },
                                label = { Text("English (LTR)") },
                                modifier = Modifier.weight(1f).testTag("lang_chip_en")
                            )
                        }
                    }
                }

                // Audio, Music & Interactive Sound Effects
                item {
                    GlassCard(accentColor = ElectricCyan) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = ElectricCyan)
                            Text(
                                text = if (isAr) "الصوت والموسيقى والتأثيرات التفاعلية" else "Audio, Background Music & SFX",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isAr) "كتم كل الأصوات" else "Mute All Audio", color = MaterialTheme.colorScheme.onSurface)
                            Switch(
                                checked = audio.muteAll,
                                onCheckedChange = { onUpdateAudioSettings(audio.copy(muteAll = it)) },
                                modifier = Modifier.testTag("audio_mute_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isAr) "الموسيقى الخلفية التكيفية" else "Adaptive Background Music", color = MaterialTheme.colorScheme.onSurface)
                            Switch(
                                checked = audio.musicEnabled,
                                onCheckedChange = { onUpdateAudioSettings(audio.copy(musicEnabled = it)) },
                                modifier = Modifier.testTag("audio_music_switch")
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text("${if (isAr) "مستوى الصوت العام" else "Master Volume"}: ${(audio.masterVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(
                            value = audio.masterVolume,
                            onValueChange = { onUpdateAudioSettings(audio.copy(masterVolume = it)) },
                            modifier = Modifier.testTag("audio_master_slider")
                        )

                        Text("${if (isAr) "مستوى الموسيقى" else "Music Volume"}: ${(audio.musicVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(
                            value = audio.musicVolume,
                            onValueChange = { onUpdateAudioSettings(audio.copy(musicVolume = it)) },
                            modifier = Modifier.testTag("audio_music_slider")
                        )

                        Text("${if (isAr) "مستوى المؤثرات الصوتية" else "SFX Volume"}: ${(audio.sfxVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(
                            value = audio.sfxVolume,
                            onValueChange = { onUpdateAudioSettings(audio.copy(sfxVolume = it)) },
                            modifier = Modifier.testTag("audio_sfx_slider")
                        )

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onPlayTestSfx(SfxCue.REWARD_CELEBRATION) },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("audio_test_sfx_btn")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isAr) "اختبار نغمة التفاعل" else "Test Interactive SFX")
                        }
                    }
                }

                // Shortcuts for Security, Call History & Operator Sign-In
                item {
                    GlassCard(accentColor = ElectricPurple) {
                        NeonGradientButton(
                            text = if (isAr) "الحساب والأمان وكلمة المرور" else "Account, Password & Sessions",
                            icon = Icons.Default.Security,
                            onClick = onOpenAccountSecurity,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "open_account_security_btn"
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenCallHistory,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("settings_call_history_btn")
                        ) {
                            Icon(Icons.Default.History, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(s.callHistoryTitle)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenAdminPortal,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("settings_admin_portal_btn")
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AmberGold)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isAr) "بوابة دخول الإدارة المحمية" else "Protected Operator Login Portal")
                        }
                    }
                }
            }
        }
    }
}
