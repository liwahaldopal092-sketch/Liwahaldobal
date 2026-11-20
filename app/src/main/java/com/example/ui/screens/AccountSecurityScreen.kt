package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.GameId
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.i18n.v2Strings
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AccountSecurityScreen(
    state: ClubUiState,
    onUpdateProfile: (displayNameAr: String, displayNameEn: String, email: String, phone: String, favoriteGame: GameId) -> Unit,
    onUploadAvatar: (Uri) -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, onDone: () -> Unit) -> Unit,
    onRegenerateRecoveryKey: () -> Unit,
    onRevokeSession: (String) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val v2 = v2Strings(state.language)
    val user = state.currentUser ?: return
    val lang = state.language

    var displayName by remember(user.id) {
        mutableStateOf(if (lang == AppLanguage.AR) user.displayNameAr else user.displayNameEn)
    }
    var email by remember(user.id) { mutableStateOf(user.email) }
    var phone by remember(user.id) { mutableStateOf(user.phone) }
    var favGame by remember(user.id) { mutableStateOf(user.favoriteGame) }

    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var pwError by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadAvatar(uri)
    }

    val userSessions = remember(state.allSessions, user.id) {
        state.allSessions.filter { it.userId == user.id && !it.isAdminSession }
    }

    EsportsScreenBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("account_security_screen")) {
            SubScreenTopBar(title = v2.accountSecurityTitle, onBack = onBack)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Account Status & Edit Profile
                item {
                    GlassCard(accentColor = ElectricPurple) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(v2.editProfileTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                            StatusBadge(
                                text = if (lang == AppLanguage.AR) user.accountStatus.titleAr else user.accountStatus.titleEn,
                                color = OneVOneTheme.colors.win
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("upload_avatar_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(v2.uploadAvatarPhoto)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text(v2.displayNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("edit_display_name_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text(v2.emailLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("edit_email_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(v2.phoneLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("edit_phone_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.games.filter { !it.isChanceDemoOnly }) { g ->
                                FilterChip(
                                    selected = favGame == g.id,
                                    onClick = { favGame = g.id },
                                    label = { Text(if (lang == AppLanguage.AR) g.titleAr else g.titleEn, maxLines = 1) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        NeonGradientButton(
                            text = s.save,
                            icon = Icons.Default.Save,
                            onClick = { onUpdateProfile(displayName, displayName, email, phone, favGame) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "save_profile_btn"
                        )
                    }
                }

                // Change Password & Recovery Key
                item {
                    GlassCard(accentColor = OneVOneTheme.colors.blue) {
                        Text(v2.changePasswordTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = currentPw,
                            onValueChange = { currentPw = it; pwError = null },
                            label = { Text(v2.passwordLabel) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("change_pw_current")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newPw,
                            onValueChange = { newPw = it; pwError = null },
                            label = { Text(v2.newPasswordLabel) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("change_pw_new")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = confirmPw,
                            onValueChange = { confirmPw = it; pwError = null },
                            label = { Text(v2.confirmPasswordLabel) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("change_pw_confirm")
                        )
                        if (!pwError.isNullOrBlank()) {
                            Text(pwError!!, color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    if (newPw != confirmPw) {
                                        pwError = "Mismatch"
                                    } else {
                                        onChangePassword(currentPw, newPw) {
                                            currentPw = ""; newPw = ""; confirmPw = ""
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("change_pw_submit")
                            ) { Text(s.confirm) }

                            OutlinedButton(
                                onClick = onRegenerateRecoveryKey,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) { Text("New Recovery Key", maxLines = 1) }
                        }
                    }
                }

                // Active Sessions & Sign Out
                item {
                    GlassCard {
                        Text(v2.activeSessionsTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        if (userSessions.isEmpty()) {
                            Text(
                                text = if (lang == AppLanguage.AR) "جلسة محلية نشطة" else "Current Active Session",
                                style = MaterialTheme.typography.bodySmall,
                                color = OneVOneTheme.colors.textSecondary
                            )
                        } else {
                            userSessions.take(5).forEach { ses ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ses.deviceLabel} • ${ses.id}", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textPrimary)
                                        Text(if (ses.revoked) "REVOKED" else "ACTIVE", style = MaterialTheme.typography.labelSmall, color = if (ses.revoked) OneVOneTheme.colors.alert else OneVOneTheme.colors.win)
                                    }
                                    if (!ses.revoked) {
                                        TextButton(onClick = { onRevokeSession(ses.id) }) { Text(s.cancel) }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                onLogout()
                                onBack()
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("logout_account_btn")
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = null, tint = CrimsonAlert)
                            Spacer(Modifier.width(8.dp))
                            Text(v2.logoutAction, color = CrimsonAlert)
                        }
                    }
                }
            }
        }
    }
}
