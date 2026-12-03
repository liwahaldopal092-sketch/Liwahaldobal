package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminRole
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.i18n.v2Strings
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AuthScreen(
    state: ClubUiState,
    onToggleLanguage: () -> Unit,
    onLogin: (identifier: String, password: String, onDone: () -> Unit) -> Unit,
    onRegister: (username: String, email: String, phone: String, password: String, refCode: String?, onDone: () -> Unit) -> Unit,
    onRecoverPassword: (identifier: String, recoveryKey: String, newPassword: String, onDone: () -> Unit) -> Unit,
    onDismissRecoveryKey: () -> Unit,
    onOpenSeparatedAdminPortal: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val v2 = v2Strings(state.language)
    var mode by remember { mutableIntStateOf(0) } // 0=Login, 1=Register, 2=Recover
    var secretTapCount by remember { mutableIntStateOf(0) }

    var identifier by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var referralInput by remember { mutableStateOf("") }
    var recoveryKeyInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("auth_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = s.close, tint = OneVOneTheme.colors.textPrimary)
                    }
                } else {
                    Text(s.brandName, style = MaterialTheme.typography.headlineMedium, color = OneVOneTheme.colors.cyan, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(if (state.language == AppLanguage.AR) "EN" else "AR")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = mode == 0, onClick = { mode = 0; localError = null }, label = { Text(v2.loginAction) }, modifier = Modifier.weight(1f).testTag("auth_tab_login"))
                FilterChip(selected = mode == 1, onClick = { mode = 1; localError = null }, label = { Text(v2.registerAction) }, modifier = Modifier.weight(1f).testTag("auth_tab_register"))
                FilterChip(selected = mode == 2, onClick = { mode = 2; localError = null }, label = { Text(v2.resetPasswordAction.take(10)) }, modifier = Modifier.weight(1f).testTag("auth_tab_recover"))
            }

            GlassCard(accentColor = OneVOneTheme.colors.purple) {
                Text(
                    text = when (mode) {
                        0 -> v2.loginTitle
                        1 -> v2.registerTitle
                        else -> v2.recoverPasswordTitle
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = OneVOneTheme.colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))

                when (mode) {
                    0 -> {
                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { identifier = it; localError = null },
                            label = { Text(v2.emailOrPhoneOrUser) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("login_identifier_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; localError = null },
                            label = { Text(v2.passwordLabel) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                        )
                        Spacer(Modifier.height(12.dp))
                        NeonGradientButton(
                            text = v2.loginAction,
                            icon = Icons.Default.Login,
                            onClick = {
                                onLogin(identifier, password) {
                                    password = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "login_submit_btn"
                        )
                        TextButton(onClick = { mode = 2 }, modifier = Modifier.align(Alignment.End).defaultMinSize(minHeight = 48.dp)) {
                            Text(v2.forgotPasswordAction, color = ElectricCyan)
                        }
                    }
                    1 -> {
                        OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text(v2.usernameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("reg_username_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(v2.emailLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("reg_email_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(v2.phoneLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("reg_phone_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(v2.passwordLabel) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("reg_password_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, label = { Text(v2.confirmPasswordLabel) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("reg_confirm_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = referralInput, onValueChange = { referralInput = it }, label = { Text(v2.optionalReferralLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("reg_referral_input"))
                        Spacer(Modifier.height(12.dp))
                        NeonGradientButton(
                            text = v2.registerAction,
                            icon = Icons.Default.PersonAdd,
                            onClick = {
                                if (password != confirmPassword) {
                                    localError = if (state.language == AppLanguage.AR) "كلمتا المرور غير متطابقتين" else "Passwords do not match"
                                } else {
                                    onRegister(username, email, phone, password, referralInput.ifBlank { null }) {
                                        password = ""; confirmPassword = ""
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "register_submit_btn"
                        )
                    }
                    else -> {
                        OutlinedTextField(value = identifier, onValueChange = { identifier = it }, label = { Text(v2.emailOrPhoneOrUser) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("rec_identifier_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = recoveryKeyInput, onValueChange = { recoveryKeyInput = it }, label = { Text(v2.recoveryKeyLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("rec_key_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(v2.newPasswordLabel) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("rec_new_pw_input"))
                        Spacer(Modifier.height(12.dp))
                        NeonGradientButton(
                            text = v2.resetPasswordAction,
                            icon = Icons.Default.LockReset,
                            onClick = {
                                onRecoverPassword(identifier, recoveryKeyInput, password) {
                                    password = ""; mode = 0
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "recover_submit_btn"
                        )
                    }
                }

                if (!localError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(localError!!, color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
                }
            }

            // Neutral version footer (supports 7-tap protected operator entry or deep link 1v1club://admin-portal)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            secretTapCount++
                            if (secretTapCount >= 7) {
                                secretTapCount = 0
                                onOpenSeparatedAdminPortal()
                            }
                        })
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "1V1 CLUB • Build v2.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = OneVOneTheme.colors.mutedText.copy(alpha = 0.75f)
                )
            }
        }
    }

    val genKey = state.lastRecoveryKeyGenerated
    if (!genKey.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = onDismissRecoveryKey,
            title = { Text(v2.recoveryKeyLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (state.language == AppLanguage.AR)
                            "احتفظ بمفتاح الاسترداد التالي لاستعادة كلمة المرور عند نسيانها:"
                        else "Save this recovery key securely to reset your password if needed:"
                    )
                    Text(genKey, color = OneVOneTheme.colors.gold, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(onClick = onDismissRecoveryKey) { Text(s.confirm) }
            }
        )
    }
}

/**
 * Isolated Operator Authentication Gate — completely separate from player UI/Profile.
 */
@Composable
fun AdminAuthPortalScreen(
    state: ClubUiState,
    onAuthenticate: (identifier: String, password: String, role: AdminRole, onDone: () -> Unit) -> Unit,
    onAuthenticatedNavigate: () -> Unit,
    onBack: () -> Unit,
    onCloudAdminReenter: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val v2 = v2Strings(state.language)
    val isAr = state.language == AppLanguage.AR
    var selectedRole by remember { mutableStateOf(AdminRole.SUPER_ADMIN) }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val hasActiveCloudAdmin = remember(state.cloudAuthUid, state.remoteAdminOperator, state.platformInit, state.currentUser) {
        val uid = state.cloudAuthUid
        !uid.isNullOrBlank() && (
            state.remoteAdminOperator?.active == true ||
                (state.remoteAdminOperator == null && (
                    state.platformInit?.superAdminUid == uid ||
                        state.currentUser?.let {
                            it.id == uid &&
                                it.adminRole != AdminRole.NONE &&
                                it.accountStatus == AccountStatus.ACTIVE
                        } == true
                    ))
            )
    }

    var didNavigate by remember { mutableStateOf(false) }

    LaunchedEffect(state.activeAdminSession, state.activeAdminRole) {
        if (state.activeAdminSession != null && state.activeAdminRole != AdminRole.NONE && !didNavigate) {
            didNavigate = true
            onAuthenticatedNavigate()
        } else if (state.activeAdminSession == null || state.activeAdminRole == AdminRole.NONE) {
            didNavigate = false
        }
    }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("admin_auth_portal_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SubScreenTopBar(title = v2.adminPortalSeparatedTitle, onBack = onBack)

            GlassCard(accentColor = OneVOneTheme.colors.alert) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = OneVOneTheme.colors.alert)
                    Text(v2.adminPortalSeparatedTitle, style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(v2.adminPortalWarning, style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.textSecondary)
            }

            if (onCloudAdminReenter != null && hasActiveCloudAdmin) {
                GlassCard(accentColor = AmberGold) {
                    Text(
                        text = if (isAr) "جلسة Google الموثقة للمشرف" else "Verified Google Operator Account",
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr)
                            "الحساب المتصل حالياً يملك صلاحية إدارية نشطة وموثقة عبر السحابة. يمكنك فتح لوحة الإدارة مباشرة."
                        else
                            "Your signed-in Google account holds an active cloud operator role. Resume your verified admin session directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OneVOneTheme.colors.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    NeonGradientButton(
                        text = if (isAr) "دخول كمشغل Google الموثق" else "Continue as Verified Google Operator",
                        icon = Icons.Default.VerifiedUser,
                        onClick = onCloudAdminReenter,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "cloud_admin_reenter_btn"
                    )
                }
            }

            GlassCard(accentColor = ElectricCyan) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(AdminRole.SUPER_ADMIN, AdminRole.ADMIN, AdminRole.MANAGER).forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.name.replace("_", " "), maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_role_chip_${role.name}")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = identifier,
                    onValueChange = { identifier = it },
                    label = { Text(v2.adminEmailOrUser) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_identifier_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(v2.adminPasswordLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_password_input")
                )
                Spacer(Modifier.height(14.dp))
                NeonGradientButton(
                    text = v2.authenticateOperator,
                    icon = Icons.Default.AdminPanelSettings,
                    onClick = {
                        onAuthenticate(identifier, password, selectedRole) {
                            password = ""
                            if (!didNavigate) {
                                didNavigate = true
                                onAuthenticatedNavigate()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "admin_auth_submit_btn"
                )
            }
        }
    }
}
