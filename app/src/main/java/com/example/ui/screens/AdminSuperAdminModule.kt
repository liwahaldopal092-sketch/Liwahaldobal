package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminRole
import com.example.domain.model.PlayerAccount
import com.example.domain.security.AdminPermission
import com.example.domain.security.AdminPermissionMatrix
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun SuperAdminMasterSection(
    state: ClubUiState,
    currentOperator: PlayerAccount?,
    actions: V2ViewModelActions
) {
    val isAr = state.language == AppLanguage.AR
    // Strictly exclusive to the verified Primary Owner Super Admin
    if (currentOperator == null || !currentOperator.isPrimarySuperAdmin || state.activeAdminRole != AdminRole.SUPER_ADMIN) {
        return
    }

    val adminOperators = remember(state.allPlayers) {
        state.allPlayers
            .filter { it.adminRole != AdminRole.NONE }
            .sortedWith(compareByDescending<PlayerAccount> { it.isPrimarySuperAdmin }.thenBy { it.username })
    }

    var showCreateForm by remember { mutableStateOf(false) }
    var newUsername by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf(AdminRole.ADMIN) }
    var newPermissions by remember {
        mutableStateOf(
            AdminPermissionMatrix.permissionsFor(AdminRole.ADMIN) - AdminPermissionMatrix.superAdminExclusivePermissions
        )
    }

    var editingPermsTarget by remember { mutableStateOf<PlayerAccount?>(null) }
    var resettingPwTarget by remember { mutableStateOf<PlayerAccount?>(null) }
    var deletingTarget by remember { mutableStateOf<PlayerAccount?>(null) }
    var showChangeMasterPwDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        // Primary Super Admin Immutable Shield
        GlassCard(accentColor = AmberGold, modifier = Modifier.testTag("super_admin_protection_banner")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AmberGold)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAr) "سلطة المدير الأعلى الحصرية (Master Super Admin)" else "Master Super Admin Exclusive Control",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isAr)
                            "الحساب الرئيسي (${currentOperator.username}) محمي نهائياً ضد الحذف أو التعطيل أو سحب الصلاحيات. جميع كلمات مرور المشرفين مشفرة ولا يمكن عرضها."
                        else
                            "Primary owner (${currentOperator.username}) is permanently protected from deletion, suspension, or demotion. All admin passwords use salted PBKDF2 hashing and are never readable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OneVOneTheme.colors.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            NeonGradientButton(
                text = if (showCreateForm) {
                    if (isAr) "إخفاء نموذج إنشاء مشرف" else "Hide Create Admin Form"
                } else {
                    if (isAr) "إنشاء حساب مشرف جديد" else "Create Administrator Account"
                },
                icon = Icons.Default.PersonAdd,
                onClick = { showCreateForm = !showCreateForm },
                modifier = Modifier.fillMaxWidth(),
                testTag = "toggle_create_admin_btn"
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showChangeMasterPwDialog = true },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("change_master_pw_btn")
            ) {
                Icon(Icons.Default.VpnKey, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isAr) "تغيير كلمة مرور المدير الأعلى" else "Change Master Password",
                    color = AmberGold,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Create New Administrator Form
        if (showCreateForm) {
            GlassCard(accentColor = ElectricPurple, modifier = Modifier.testTag("create_admin_form_card")) {
                Text(
                    text = if (isAr) "إنشاء مشرف وتعيين صلاحياته" else "Create Admin Operator & Assign Sections",
                    style = MaterialTheme.typography.titleMedium,
                    color = OneVOneTheme.colors.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newUsername,
                    onValueChange = { newUsername = it },
                    label = { Text(if (isAr) "اسم المستخدم للمشرف" else "Admin Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_admin_username")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it },
                    label = { Text(if (isAr) "البريد الإلكتروني (اختياري)" else "Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_admin_email")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = newPhone,
                    onValueChange = { newPhone = it },
                    label = { Text(if (isAr) "رقم الهاتف (اختياري)" else "Phone (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_admin_phone")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text(if (isAr) "كلمة المرور الأولية (تُحفظ مشفرة فقط)" else "Initial Password (hashed immediately)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_admin_password")
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isAr) "الدور الإداري (ممنوع إنشاء مدير أعلى آخر):" else "Operator Role (Super Admin creation locked):",
                    style = MaterialTheme.typography.labelMedium,
                    color = OneVOneTheme.colors.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(AdminRole.ADMIN, AdminRole.MANAGER, AdminRole.SUPPORT).forEach { r ->
                        FilterChip(
                            selected = newRole == r,
                            onClick = {
                                newRole = r
                                newPermissions = AdminPermissionMatrix.permissionsFor(r) - AdminPermissionMatrix.superAdminExclusivePermissions
                            },
                            label = { Text(if (isAr) r.titleAr else r.titleEn, maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("create_admin_role_${r.name}")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isAr) "الأقسام المسموح للمشرف بالوصول إليها (${newPermissions.size}):" else "Permitted Admin Sections (${newPermissions.size}):",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Spacer(Modifier.height(4.dp))
                PermissionToggleGrid(
                    selected = newPermissions,
                    isAr = isAr,
                    tagPrefix = "create_admin_perm",
                    onToggle = { perm ->
                        newPermissions = if (perm in newPermissions) newPermissions - perm else newPermissions + perm
                    }
                )
                Spacer(Modifier.height(10.dp))
                NeonGradientButton(
                    text = if (isAr) "إنشاء المشرف وحفظ الصلاحيات" else "Create Operator Account",
                    icon = Icons.Default.Check,
                    enabled = newUsername.trim().length >= 3 && newPassword.length >= 6,
                    onClick = {
                        actions.createAdminOperator(
                            username = newUsername,
                            email = newEmail,
                            phone = newPhone,
                            password = newPassword,
                            role = newRole,
                            permissions = newPermissions
                        ) {
                            newUsername = ""
                            newEmail = ""
                            newPhone = ""
                            newPassword = ""
                            showCreateForm = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "create_admin_submit_btn"
                )
            }
        }

        // Administrator Accounts Directory
        Text(
            text = if (isAr) "حسابات الإدارة والصلاحيات (${adminOperators.size})" else "Administrator Accounts & Access Control (${adminOperators.size})",
            style = MaterialTheme.typography.titleMedium,
            color = OneVOneTheme.colors.textPrimary
        )

        adminOperators.forEach { op ->
            val effective = AdminPermissionMatrix.effectivePermissions(op)
            val isActive = op.accountStatus == AccountStatus.ACTIVE && !op.isSuspended
            GlassCard(
                accentColor = when {
                    op.isPrimarySuperAdmin -> AmberGold
                    !isActive -> CrimsonAlert
                    else -> ElectricCyan
                },
                modifier = Modifier.testTag("admin_operator_card_${op.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(op.username, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusBadge(if (isAr) op.adminRole.titleAr else op.adminRole.titleEn, if (op.isPrimarySuperAdmin) AmberGold else ElectricBlue)
                        }
                        Text(
                            text = op.email.ifBlank { op.phone.ifBlank { op.id } },
                            color = OneVOneTheme.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = if (op.isPrimarySuperAdmin) {
                                if (isAr) "الحساب المؤسس الرئيسي • صلاحيات كاملة • محمي دائماً" else "Primary Owner Account • Full Access • Immutable"
                            } else {
                                if (isAr) "الحالة: ${if (isActive) "نشط" else "معطّل"} • الصلاحيات: ${effective.size} قسم • كلمة المرور: مشفرة"
                                else "Status: ${if (isActive) "ACTIVE" else "SUSPENDED"} • ${effective.size} sections • Password: PBKDF2-Hashed"
                            },
                            color = if (op.isPrimarySuperAdmin) AmberGold else if (isActive) EmeraldWin else CrimsonAlert,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (op.isPrimarySuperAdmin) {
                        StatusBadge(
                            text = if (isAr) "محمي" else "LOCKED",
                            color = AmberGold
                        )
                    }
                }

                if (!op.isPrimarySuperAdmin) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { editingPermsTarget = op },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp).testTag("edit_admin_perms_${op.id}")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "الصلاحيات" else "Perms", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { resettingPwTarget = op },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp).testTag("reset_admin_pw_${op.id}")
                        ) {
                            Icon(Icons.Default.Password, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "كلمة المرور" else "Password", maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { actions.toggleOperatorActive(op.id, op.username, !isActive) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp).testTag("toggle_admin_active_${op.id}")
                        ) {
                            Text(
                                text = if (isActive) (if (isAr) "تعطيل الحساب" else "Deactivate") else (if (isAr) "تفعيل الحساب" else "Activate"),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { deletingTarget = op },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp).testTag("delete_admin_${op.id}")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "حذف" else "Delete", color = CrimsonAlert, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // Dialog: Edit Granular Permissions
    editingPermsTarget?.let { target ->
        EditAdminPermissionsDialog(
            target = target,
            isAr = isAr,
            onSave = { role, perms ->
                actions.updateOperatorPermissions(target.id, target.username, role, perms) {
                    editingPermsTarget = null
                }
            },
            onDismiss = { editingPermsTarget = null }
        )
    }

    // Dialog: Reset Admin Password (no old password displayed or required)
    resettingPwTarget?.let { target ->
        ResetAdminPasswordDialog(
            target = target,
            isAr = isAr,
            onConfirmReset = { newPw ->
                actions.resetOperatorPassword(target.id, target.username, newPw) {
                    resettingPwTarget = null
                }
            },
            onDismiss = { resettingPwTarget = null }
        )
    }

    // Dialog: Confirm Admin Deletion
    deletingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingTarget = null },
            title = { Text(if (isAr) "حذف حساب المشرف" else "Delete Administrator Account") },
            text = {
                Text(
                    if (isAr)
                        "هل أنت متأكد من حذف حساب المشرف ${target.username} نهائياً؟ سيتم إنهاء جلساته فوراً."
                    else
                        "Permanently delete administrator ${target.username}? All active sessions will be revoked immediately."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        actions.deleteAdminOperator(target.id, target.username)
                        deletingTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_admin_btn")
                ) { Text(if (isAr) "حذف نهائي" else "Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingTarget = null }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }

    if (showChangeMasterPwDialog) {
        ChangeMasterPasswordDialog(
            operatorUsername = currentOperator.username,
            isAr = isAr,
            onConfirmChange = { currentPw, newPw ->
                actions.changeMasterPassword(currentPw, newPw) {
                    showChangeMasterPwDialog = false
                }
            },
            onDismiss = { showChangeMasterPwDialog = false }
        )
    }
}

@Composable
private fun PermissionToggleGrid(
    selected: Set<AdminPermission>,
    isAr: Boolean,
    tagPrefix: String,
    onToggle: (AdminPermission) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AdminPermissionMatrix.delegatablePermissions.forEach { perm ->
            val checked = perm in selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isAr) perm.titleAr else perm.titleEn,
                    color = if (checked) OneVOneTheme.colors.textPrimary else OneVOneTheme.colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggle(perm) },
                    modifier = Modifier.testTag("${tagPrefix}_${perm.name}")
                )
            }
        }
    }
}

@Composable
private fun EditAdminPermissionsDialog(
    target: PlayerAccount,
    isAr: Boolean,
    onSave: (AdminRole, Set<AdminPermission>) -> Unit,
    onDismiss: () -> Unit
) {
    var role by remember(target.id) {
        mutableStateOf(
            when (target.adminRole) {
                AdminRole.MANAGER, AdminRole.SUPPORT -> target.adminRole
                else -> AdminRole.ADMIN
            }
        )
    }
    var perms by remember(target.id) { mutableStateOf(AdminPermissionMatrix.effectivePermissions(target)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
        title = { Text(if (isAr) "صلاحيات ${target.username}" else "Permissions: ${target.username}") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(AdminRole.ADMIN, AdminRole.MANAGER, AdminRole.SUPPORT).forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(if (isAr) r.titleAr else r.titleEn, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                PermissionToggleGrid(
                    selected = perms,
                    isAr = isAr,
                    tagPrefix = "edit_perm",
                    onToggle = { p -> perms = if (p in perms) perms - p else perms + p }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(role, perms) },
                modifier = Modifier.testTag("save_admin_perms_btn")
            ) { Text(if (isAr) "حفظ" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") }
        }
    )
}

@Composable
private fun ResetAdminPasswordDialog(
    target: PlayerAccount,
    isAr: Boolean,
    onConfirmReset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            newPw = ""; confirmPw = ""
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
        title = { Text(if (isAr) "تعيين كلمة مرور جديدة: ${target.username}" else "Set New Password: ${target.username}") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isAr)
                        "لا يتم عرض كلمة المرور السابقة أبداً. أدخل كلمة المرور الجديدة وسيتم تشفيرها فوراً وإنهاء الجلسات النشطة لهذا المشرف."
                    else
                        "Previous passwords are never stored or shown in plain text. Enter a new password to immediately replace the salted hash and revoke old sessions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
                OutlinedTextField(
                    value = newPw,
                    onValueChange = { newPw = it; err = null },
                    label = { Text(if (isAr) "كلمة المرور الجديدة" else "New Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reset_admin_new_pw_input")
                )
                OutlinedTextField(
                    value = confirmPw,
                    onValueChange = { confirmPw = it; err = null },
                    label = { Text(if (isAr) "تأكيد كلمة المرور" else "Confirm Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reset_admin_confirm_pw_input")
                )
                if (!err.isNullOrBlank()) {
                    Text(err!!, color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        newPw.length < 6 -> err = if (isAr) "يجب أن تكون 6 أحرف على الأقل" else "Minimum 6 characters required"
                        newPw != confirmPw -> err = if (isAr) "كلمتا المرور غير متطابقتين" else "Passwords do not match"
                        else -> {
                            val submitted = newPw
                            newPw = ""; confirmPw = ""
                            onConfirmReset(submitted)
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_reset_admin_pw_btn")
            ) { Text(if (isAr) "تحديث كلمة المرور" else "Update Password") }
        },
        dismissButton = {
            TextButton(onClick = {
                newPw = ""; confirmPw = ""
                onDismiss()
            }) { Text(if (isAr) "إلغاء" else "Cancel") }
        }
    )
}

@Composable
private fun ChangeMasterPasswordDialog(
    operatorUsername: String,
    isAr: Boolean,
    onConfirmChange: (currentPw: String, newPw: String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            currentPw = ""; newPw = ""; confirmPw = ""
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
        title = {
            Text(
                if (isAr) "تغيير كلمة مرور المدير الأعلى ($operatorUsername)"
                else "Change Master Password ($operatorUsername)"
            )
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isAr)
                        "حصري لحساب المدير الأعلى الرئيسي. أدخل كلمة المرور الحالية ثم الجديدة وسيتم حفظها مشفرة فقط."
                    else
                        "Exclusive to Primary Super Admin. Verify your current password to rotate the salted PBKDF2 master hash.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OneVOneTheme.colors.textSecondary
                )
                OutlinedTextField(
                    value = currentPw,
                    onValueChange = { currentPw = it; err = null },
                    label = { Text(if (isAr) "كلمة المرور الحالية" else "Current Master Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("change_master_current_pw_input")
                )
                OutlinedTextField(
                    value = newPw,
                    onValueChange = { newPw = it; err = null },
                    label = { Text(if (isAr) "كلمة المرور الجديدة" else "New Master Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("change_master_new_pw_input")
                )
                OutlinedTextField(
                    value = confirmPw,
                    onValueChange = { confirmPw = it; err = null },
                    label = { Text(if (isAr) "تأكيد كلمة المرور الجديدة" else "Confirm New Master Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("change_master_confirm_pw_input")
                )
                if (!err.isNullOrBlank()) {
                    Text(err!!, color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        currentPw.isBlank() -> err = if (isAr) "أدخل كلمة المرور الحالية" else "Current password is required"
                        newPw.length < 6 -> err = if (isAr) "يجب أن تكون 6 أحرف على الأقل" else "Minimum 6 characters required"
                        newPw != confirmPw -> err = if (isAr) "كلمتا المرور غير متطابقتين" else "Passwords do not match"
                        else -> {
                            val cur = currentPw
                            val nw = newPw
                            currentPw = ""; newPw = ""; confirmPw = ""
                            onConfirmChange(cur, nw)
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_change_master_pw_btn")
            ) { Text(if (isAr) "تحديث كلمة المرور" else "Update Password") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    currentPw = ""; newPw = ""; confirmPw = ""
                    onDismiss()
                },
                modifier = Modifier.testTag("cancel_change_master_pw_btn")
            ) { Text(if (isAr) "إلغاء" else "Cancel") }
        }
    )
}
