package com.example.data.local

import com.example.domain.model.*
import com.example.domain.repository.*
import com.example.domain.security.*
import kotlinx.coroutines.flow.*
import java.util.UUID

class AdminAuthorizationGuard(private val db: OneVOneDatabase) {
    suspend fun requirePermission(adminToken: String, permission: AdminPermission): UserSession {
        if (adminToken.isBlank()) {
            logUnauthorized("unknown", "Missing admin session token for $permission")
            throw SecurityException("Admin session token required for ${permission.titleEn}")
        }
        val sessionEntity = db.sessionDao().findActiveByToken(adminToken)
        if (sessionEntity == null) {
            logUnauthorized("unknown", "Invalid or revoked admin token for $permission")
            throw SecurityException("Invalid or expired admin session")
        }
        val session = sessionEntity.toDomain()
        val now = System.currentTimeMillis()
        if (!session.isAdminSession || session.revoked || session.expiresAt < now) {
            logUnauthorized(session.userId, "Expired or non-admin session attempted $permission")
            throw SecurityException("Admin session unauthorized or expired")
        }
        val actor = db.playerDao().getPlayerById(session.userId)?.toDomain()
        if (actor == null || actor.accountStatus != AccountStatus.ACTIVE || actor.isSuspended || actor.adminRole != session.adminRole) {
            logUnauthorized(session.userId, "Account role mismatch or suspended during $permission")
            throw SecurityException("Operator account is suspended or lacks role ${session.adminRole}")
        }
        if (!AdminPermissionMatrix.hasEffectivePermission(actor, permission)) {
            logUnauthorized(actor.username, "Operator ${actor.username} (${session.adminRole}) lacks permission $permission")
            throw SecurityException("Permission denied: ${permission.titleEn}")
        }
        return session
    }

    suspend fun requirePrimarySuperAdmin(adminToken: String): Pair<UserSession, PlayerAccount> {
        val session = requirePermission(adminToken, AdminPermission.MANAGE_SECURITY)
        val actor = db.playerDao().getPlayerById(session.userId)?.toDomain()
            ?: throw SecurityException("Primary Super Admin account not found")
        if (!actor.isPrimarySuperAdmin || actor.adminRole != AdminRole.SUPER_ADMIN || session.adminRole != AdminRole.SUPER_ADMIN) {
            logUnauthorized(actor.username, "Non-primary operator attempted Super Admin exclusive operation")
            throw SecurityException("Action restricted exclusively to Primary Super Admin")
        }
        return session to actor
    }

    suspend fun logSecurityCritical(actorId: String, actorName: String, type: String, ar: String, en: String) {
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity.fromDomain(
                SecurityEvent(
                    id = "sec_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = actorId,
                    actorUsername = actorName,
                    eventType = type,
                    severity = "CRITICAL",
                    detailsAr = ar,
                    detailsEn = en,
                    timestamp = System.currentTimeMillis()
                )
            )
        )
    }

    private suspend fun logUnauthorized(actor: String, detail: String) {
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity.fromDomain(
                SecurityEvent(
                    id = "sec_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = actor,
                    actorUsername = actor,
                    eventType = "UNAUTHORIZED_ADMIN_ACCESS",
                    severity = "CRITICAL",
                    detailsAr = "رفض محاولة وصول إداري غير مصرح: $detail",
                    detailsEn = "Blocked unauthorized admin API call: $detail",
                    timestamp = System.currentTimeMillis()
                )
            )
        )
    }
}

class LocalAuthRepository(
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : AuthRepository {

    override val activeAdminSession: Flow<UserSession?> = db.sessionDao().observeActiveAdminSession().map {
        val s = it?.toDomain()
        if (s != null && !s.revoked && s.expiresAt > System.currentTimeMillis()) s else null
    }

    override val activeAdminRole: Flow<AdminRole> = activeAdminSession.map {
        it?.adminRole ?: AdminRole.NONE
    }

    override val currentUserSession: Flow<UserSession?> = db.sessionDao().observeActiveUserSession().map {
        val s = it?.toDomain()
        if (s != null && !s.revoked && s.expiresAt > System.currentTimeMillis()) s else null
    }

    override val allSessions: Flow<List<UserSession>> = db.sessionDao().observeAllSessions().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun registerPlayerAccount(
        username: String,
        email: String,
        phone: String,
        password: String,
        referralCodeInput: String?
    ): Result<RegistrationResult> {
        val cleanName = username.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone.trim().replace(" ", "")

        if (cleanName.length < 3) return Result.failure(IllegalArgumentException("Username must be at least 3 characters"))
        if (cleanEmail.isBlank() && cleanPhone.isBlank()) {
            return Result.failure(IllegalArgumentException("Email or phone number is required"))
        }
        if (cleanEmail.isNotBlank() && !InputValidators.isValidEmail(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Invalid email format"))
        }
        if (cleanPhone.isNotBlank() && !InputValidators.isValidPhone(cleanPhone)) {
            return Result.failure(IllegalArgumentException("Invalid phone number format"))
        }
        InputValidators.validatePassword(password).onFailure { return Result.failure(it) }

        if (db.playerDao().findByUsername(cleanName) != null) {
            return Result.failure(IllegalStateException("Username already exists"))
        }
        if (cleanEmail.isNotBlank() && db.playerDao().findByEmail(cleanEmail) != null) {
            return Result.failure(IllegalStateException("Email already registered"))
        }
        if (cleanPhone.isNotBlank() && db.playerDao().findByPhone(cleanPhone) != null) {
            return Result.failure(IllegalStateException("Phone already registered"))
        }

        val salt = PasswordHasher.generateSaltHex()
        val hash = PasswordHasher.hashPassword(password, salt)
        val recoveryKey = PasswordHasher.generateRecoveryKey()
        val recHash = PasswordHasher.sha256Hex(recoveryKey)
        val userId = "usr_${UUID.randomUUID().toString().take(8)}"
        val myRefCode = ReferralCodeGenerator.generate(cleanName)
        val now = System.currentTimeMillis()
        val tag = cleanName.take(2).uppercase()

        val account = PlayerAccount(
            id = userId,
            username = cleanName,
            displayNameAr = cleanName,
            displayNameEn = cleanName,
            avatarTag = tag,
            level = 1,
            xp = 0,
            eloRating = 1200,
            wins = 0,
            losses = 0,
            winStreak = 0,
            lossStreak = 0,
            isCurrentUser = true,
            isDemoAccount = false,
            isBot = false,
            isSuspended = false,
            adminRole = AdminRole.NONE,
            badges = listOf("New Contender"),
            favoriteGame = GameId.BRAIN_DUEL,
            email = cleanEmail,
            phone = cleanPhone,
            accountStatus = AccountStatus.ACTIVE,
            referralCode = myRefCode,
            referredByCode = referralCodeInput?.trim()?.uppercase().orEmpty(),
            passwordHash = hash,
            passwordSalt = salt,
            recoveryKeyHash = recHash,
            createdAt = now,
            lastLoginAt = now
        )

        db.playerDao().clearCurrentUserFlags()
        db.playerDao().upsert(PlayerEntity.fromDomain(account))
        db.walletDao().upsertWallet(
            WalletStateEntity(
                id = userId,
                userId = userId,
                currentPoints = 200,
                availablePoints = 200,
                reservedPoints = 0,
                totalEarned = 200,
                totalSpent = 0,
                platformCommissionPool = 0,
                purchasedPoints = 0,
                promoPoints = 200,
                competitionPoints = 0
            )
        )
        db.walletDao().insertTx(
            WalletTxEntity(
                id = UUID.randomUUID().toString(),
                txRef = "TX-REG-${UUID.randomUUID().toString().take(8).uppercase()}",
                typeName = TxType.DEMO_PACKAGE_GRANT.name,
                amount = 200,
                balanceAfter = 200,
                descriptionAr = "مكافأة ترحيبية لتسجيل الحساب الجديد",
                descriptionEn = "New account welcome promotional points",
                statusName = TxStatus.COMPLETED.name,
                paymentMethod = "WELCOME_PROMO",
                evidenceNote = "",
                timestamp = now,
                userId = userId,
                pointCategoryName = PointCategory.PROMO.name,
                balanceBefore = 0,
                feeAmount = 0,
                metadata = "registration"
            )
        )

        // Create chat profile & verified 1V1 CLUB SUPPORT thread for newly registered player
        if (db.playerDao().getPlayerById(OFFICIAL_SUPPORT_USER_ID) == null) {
            db.playerDao().upsert(PlayerEntity.fromDomain(SeedData.officialSupportPlayer()))
        }
        if (db.messagingDao().getChatProfile(OFFICIAL_SUPPORT_USER_ID) == null) {
            db.messagingDao().upsertChatProfile(UserChatProfileEntity.fromDomain(UserChatProfile(OFFICIAL_SUPPORT_USER_ID, isOnline = true, lastSeenAt = now)))
        }
        db.messagingDao().upsertChatProfile(UserChatProfileEntity.fromDomain(UserChatProfile(userId = userId, isOnline = true, lastSeenAt = now)))
        val supportConvId = ChatSecurityEngine.supportConversationId(userId)
        db.messagingDao().upsertConversation(
            ConversationEntity.fromDomain(
                Conversation(
                    id = supportConvId,
                    type = ConversationType.OFFICIAL_SUPPORT,
                    participantA = userId,
                    participantB = OFFICIAL_SUPPORT_USER_ID,
                    titleAr = OFFICIAL_SUPPORT_DISPLAY_NAME,
                    titleEn = OFFICIAL_SUPPORT_DISPLAY_NAME,
                    lastMessagePreview = "مرحباً بك في 1V1 CLUB SUPPORT الرسمي!",
                    lastMessageType = MessageType.OFFICIAL_BROADCAST,
                    lastMessageAt = now,
                    lastSenderId = OFFICIAL_SUPPORT_USER_ID,
                    unreadCountForA = 1,
                    unreadCountForB = 0,
                    pinnedByA = true,
                    isOfficialVerified = true
                )
            )
        )
        db.messagingDao().upsertMessage(
            ChatMessageEntity.fromDomain(
                ChatMessage(
                    id = "msg_sup_reg_${UUID.randomUUID().toString().take(8)}",
                    conversationId = supportConvId,
                    senderId = OFFICIAL_SUPPORT_USER_ID,
                    senderUsername = OFFICIAL_SUPPORT_DISPLAY_NAME,
                    type = MessageType.OFFICIAL_BROADCAST,
                    bodyText = "مرحباً $cleanName في 1V1 CLUB SUPPORT الرسمي! يمكنك التواصل معنا هنا أو استقبال الإعلانات الرسمية والعروض الحصرية. | Welcome $cleanName to verified 1V1 CLUB SUPPORT! Reach support or receive official updates here.",
                    deliveryStatus = MessageDeliveryStatus.DELIVERED,
                    createdAt = now
                )
            )
        )

        val session = createSession(userId, isAdmin = false, role = AdminRole.NONE)
        logSecurity(userId, cleanName, "ACCOUNT_REGISTERED", "INFO", "تسجيل حساب لاعب جديد", "Registered new player account")
        return Result.success(RegistrationResult(account, session, recoveryKey))
    }

    override suspend fun loginPlayerAccount(identifier: String, password: String): Result<UserSession> {
        val clean = identifier.trim()
        if (clean.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifier and password required"))
        }
        val entity = db.playerDao().findByEmail(clean)
            ?: db.playerDao().findByPhone(clean)
            ?: db.playerDao().findByUsername(clean)
            ?: return Result.failure(IllegalArgumentException("Account not found"))

        val account = entity.toDomain()
        if (account.accountStatus != AccountStatus.ACTIVE || account.isSuspended) {
            return Result.failure(IllegalStateException("Account is ${account.accountStatus.name}"))
        }
        if (!PasswordHasher.verifyPassword(password, account.passwordSalt, account.passwordHash)) {
            logSecurity(account.id, account.username, "LOGIN_FAILED", "WARN", "محاولة دخول بكلمة مرور خاطئة", "Failed login attempt with invalid password")
            return Result.failure(IllegalArgumentException("Invalid credentials"))
        }

        val loginTime = System.currentTimeMillis()
        db.playerDao().clearCurrentUserFlags()
        db.playerDao().upsert(entity.copy(isCurrentUser = true, lastLoginAt = loginTime))
        ensureWalletExists(account.id)
        val existingChatProfile = db.messagingDao().getChatProfile(account.id)?.toDomain() ?: UserChatProfile(account.id)
        db.messagingDao().upsertChatProfile(UserChatProfileEntity.fromDomain(existingChatProfile.copy(isOnline = true, lastSeenAt = loginTime)))

        val session = createSession(account.id, isAdmin = false, role = AdminRole.NONE)
        logSecurity(account.id, account.username, "LOGIN_SUCCESS", "INFO", "تسجيل دخول ناجح", "Player login succeeded")
        return Result.success(session)
    }

    override suspend fun logoutPlayerAccount() {
        val current = db.playerDao().getCurrentUserOnce()
        db.sessionDao().revokeAllPlayerSessions()
        db.playerDao().clearCurrentUserFlags()
        if (current != null) {
            val existingChatProfile = db.messagingDao().getChatProfile(current.id)?.toDomain() ?: UserChatProfile(current.id)
            db.messagingDao().upsertChatProfile(
                UserChatProfileEntity.fromDomain(existingChatProfile.copy(isOnline = false, lastSeenAt = System.currentTimeMillis()))
            )
            logSecurity(current.id, current.username, "LOGOUT", "INFO", "تسجيل خروج اللاعب", "Player logged out")
        }
    }

    override suspend fun recoverPasswordWithKey(identifier: String, recoveryKey: String, newPassword: String): Result<Unit> {
        InputValidators.validatePassword(newPassword).onFailure { return Result.failure(it) }
        val clean = identifier.trim()
        val entity = db.playerDao().findByEmail(clean)
            ?: db.playerDao().findByPhone(clean)
            ?: db.playerDao().findByUsername(clean)
            ?: return Result.failure(IllegalArgumentException("Account not found"))

        if (entity.adminRoleName != AdminRole.NONE.name && !entity.isPrimarySuperAdmin) {
            logSecurity(
                entity.id, entity.username, "ADMIN_SELF_RECOVERY_BLOCKED", "WARN",
                "منع إعادة تعيين كلمة مرور المشرف ذاتياً: المدير الأعلى فقط يملك الصلاحية",
                "Blocked admin self-recovery: only Primary Super Admin can reset admin passwords"
            )
            return Result.failure(SecurityException("Only the Super Admin can reset administrator passwords"))
        }

        val keyHash = PasswordHasher.sha256Hex(recoveryKey.trim().uppercase())
        if (keyHash != entity.recoveryKeyHash) {
            logSecurity(entity.id, entity.username, "PASSWORD_RECOVERY_FAILED", "WARN", "فشل استعادة كلمة المرور بمفتاح غير صالح", "Invalid recovery key during password reset")
            return Result.failure(IllegalArgumentException("Invalid recovery key"))
        }

        val newSalt = PasswordHasher.generateSaltHex()
        val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
        db.playerDao().upsert(entity.copy(passwordSalt = newSalt, passwordHash = newHash))
        logSecurity(entity.id, entity.username, "PASSWORD_RESET", "INFO", "تمت إعادة تعيين كلمة المرور بنجاح", "Password reset completed via recovery key")
        return Result.success(Unit)
    }

    override suspend fun changePassword(userId: String, currentPassword: String, newPassword: String): Result<Unit> {
        InputValidators.validatePassword(newPassword).onFailure { return Result.failure(it) }
        val entity = db.playerDao().getPlayerById(userId) ?: return Result.failure(IllegalArgumentException("User not found"))
        if (entity.adminRoleName != AdminRole.NONE.name && !entity.isPrimarySuperAdmin) {
            return Result.failure(SecurityException("Only the Super Admin can change administrator passwords"))
        }
        if (!PasswordHasher.verifyPassword(currentPassword, entity.passwordSalt, entity.passwordHash)) {
            return Result.failure(IllegalArgumentException("Current password is incorrect"))
        }
        val newSalt = PasswordHasher.generateSaltHex()
        val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
        db.playerDao().upsert(entity.copy(passwordSalt = newSalt, passwordHash = newHash))
        logSecurity(entity.id, entity.username, "PASSWORD_CHANGED", "INFO", "تغيير كلمة المرور", "User changed password")
        return Result.success(Unit)
    }

    override suspend fun regenerateRecoveryKey(userId: String): Result<String> {
        val entity = db.playerDao().getPlayerById(userId) ?: return Result.failure(IllegalArgumentException("User not found"))
        val newKey = PasswordHasher.generateRecoveryKey()
        db.playerDao().upsert(entity.copy(recoveryKeyHash = PasswordHasher.sha256Hex(newKey)))
        logSecurity(entity.id, entity.username, "RECOVERY_KEY_ROTATED", "INFO", "تجديد مفتاح الاسترداد", "Recovery key regenerated")
        return Result.success(newKey)
    }

    override suspend fun revokeSession(sessionId: String): Result<Unit> {
        db.sessionDao().revokeById(sessionId)
        return Result.success(Unit)
    }

    override suspend fun authenticateAdminPortal(identifier: String, password: String, requestedRole: AdminRole): Result<UserSession> {
        if (requestedRole == AdminRole.NONE) {
            return Result.failure(IllegalArgumentException("Select a valid administrative role"))
        }
        val clean = identifier.trim()
        val entity = db.playerDao().findByEmail(clean)
            ?: db.playerDao().findByUsername(clean)
        if (entity == null) {
            logSecurity("unknown", clean, "ADMIN_LOGIN_UNKNOWN", "CRITICAL", "محاولة دخول إداري لحساب غير موجود: $clean", "Unknown admin operator login attempt: $clean")
            return Result.failure(SecurityException("Invalid operator credentials"))
        }
        val operator = entity.toDomain()
        if (operator.adminRole == AdminRole.NONE) {
            logSecurity(operator.id, operator.username, "PLAYER_ESCALATION_BLOCKED", "CRITICAL", "منع حساب لاعب عادي من دخول لوحة الإدارة: ${operator.username}", "Blocked non-admin player ${operator.username} from admin portal")
            return Result.failure(SecurityException("Normal player accounts cannot access administrative portal"))
        }
        if (requestedRole == AdminRole.SUPER_ADMIN && !operator.isPrimarySuperAdmin) {
            logSecurity(operator.id, operator.username, "SUPER_ADMIN_IMPERSONATION_BLOCKED", "CRITICAL", "منع محاولة انتحال صلاحية المدير الأعلى: ${operator.username}", "Blocked Super Admin login by non-primary operator ${operator.username}")
            return Result.failure(SecurityException("Only the Primary Super Admin can open Super Admin sessions"))
        }
        val roleRank = mapOf(AdminRole.NONE to 0, AdminRole.MANAGER to 1, AdminRole.ADMIN to 2, AdminRole.SUPER_ADMIN to 3)
        if ((roleRank[operator.adminRole] ?: 0) < (roleRank[requestedRole] ?: 0)) {
            logSecurity(operator.id, operator.username, "ADMIN_ROLE_ESCALATION_BLOCKED", "CRITICAL", "دور المشرف غير كافٍ للدور المطلوب: ${operator.username}", "Operator role insufficient for $requestedRole")
            return Result.failure(SecurityException("Operator lacks clearance for $requestedRole"))
        }
        if (operator.accountStatus != AccountStatus.ACTIVE || operator.isSuspended) {
            logSecurity(operator.id, operator.username, "SUSPENDED_ADMIN_LOGIN_BLOCKED", "WARN", "رفض دخول حساب إداري معلق: ${operator.username}", "Suspended admin login blocked: ${operator.username}")
            return Result.failure(SecurityException("Operator account is suspended"))
        }
        if (!PasswordHasher.verifyPassword(password, operator.passwordSalt, operator.passwordHash)) {
            logSecurity(operator.id, operator.username, "ADMIN_LOGIN_BAD_PW", "CRITICAL", "كلمة مرور إدارية خاطئة للحساب ${operator.username}", "Invalid admin password for ${operator.username}")
            return Result.failure(SecurityException("Invalid operator credentials"))
        }

        db.sessionDao().revokeAllAdminSessions()
        val session = createSession(operator.id, isAdmin = true, role = requestedRole)
        logSecurity(operator.id, operator.username, "ADMIN_LOGIN_SUCCESS", "INFO", "دخول إداري مصرح بدور ${requestedRole.titleAr}", "Admin portal authenticated as ${requestedRole.titleEn}")
        return Result.success(session)
    }

    override suspend fun exitAdminRole() {
        db.sessionDao().revokeAllAdminSessions()
    }

    override suspend fun requireAdminPermission(adminToken: String, permission: AdminPermission): UserSession =
        guard.requirePermission(adminToken, permission)

    private suspend fun createSession(userId: String, isAdmin: Boolean, role: AdminRole): UserSession {
        val now = System.currentTimeMillis()
        val ttl = if (isAdmin) 4 * 3600_000L else 14 * 86_400_000L
        val session = UserSession(
            id = "ses_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            token = PasswordHasher.generateSessionToken(),
            isAdminSession = isAdmin,
            adminRole = role,
            deviceLabel = "Android Device",
            createdAt = now,
            expiresAt = now + ttl,
            revoked = false
        )
        db.sessionDao().upsert(UserSessionEntity.fromDomain(session))
        return session
    }

    private suspend fun ensureWalletExists(userId: String) {
        if (db.walletDao().getWalletByUserIdOnce(userId) == null) {
            db.walletDao().upsertWallet(
                WalletStateEntity(
                    id = userId, userId = userId, currentPoints = 0, availablePoints = 0,
                    reservedPoints = 0, totalEarned = 0, totalSpent = 0, platformCommissionPool = 0,
                    purchasedPoints = 0, promoPoints = 0, competitionPoints = 0
                )
            )
        }
    }

    private suspend fun logSecurity(userId: String, username: String, type: String, severity: String, ar: String, en: String) {
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity.fromDomain(
                SecurityEvent(UUID.randomUUID().toString(), userId, username, type, severity, ar, en, System.currentTimeMillis())
            )
        )
    }
}

class LocalUserRepository(
    private val db: OneVOneDatabase,
    private val guard: AdminAuthorizationGuard
) : UserRepository {
    override val currentUser: Flow<PlayerAccount?> = db.playerDao().observeCurrentUser().map { it?.toDomain() }
    override val allPlayers: Flow<List<PlayerAccount>> = db.playerDao().observeAllPlayers().map { list -> list.map { it.toDomain() } }
    override val aiBots: Flow<List<BotProfile>> = db.botDao().observeBots().map { list -> list.map { it.toDomain() } }

    override suspend fun addXpAndRecordMatch(won: Boolean, draw: Boolean, eloDelta: Int, xpGain: Int) {
        val current = db.playerDao().getCurrentUserOnce() ?: return
        val newXp = current.xp + xpGain
        val newLevel = 1 + (newXp / 250)
        db.playerDao().upsert(
            current.copy(
                xp = newXp,
                level = newLevel,
                eloRating = (current.eloRating + eloDelta).coerceAtLeast(100),
                wins = if (won) current.wins + 1 else current.wins,
                losses = if (!won && !draw) current.losses + 1 else current.losses,
                winStreak = when { won -> current.winStreak + 1; draw -> current.winStreak; else -> 0 },
                lossStreak = when { !won && !draw -> current.lossStreak + 1; won -> 0; else -> current.lossStreak }
            )
        )
    }

    override suspend fun updateProfile(
        userId: String,
        displayNameAr: String,
        displayNameEn: String,
        email: String,
        phone: String,
        favoriteGame: GameId,
        avatarMediaId: String,
        photoUrl: String?,
        photoStoragePath: String?
    ): Result<PlayerAccount> {
        val existing = db.playerDao().getPlayerById(userId) ?: return Result.failure(IllegalArgumentException("User not found"))
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone.trim().replace(" ", "")
        if (cleanEmail.isNotBlank() && !InputValidators.isValidEmail(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Invalid email format"))
        }
        if (cleanPhone.isNotBlank() && !InputValidators.isValidPhone(cleanPhone)) {
            return Result.failure(IllegalArgumentException("Invalid phone number"))
        }
        val emailOwner = if (cleanEmail.isNotBlank()) db.playerDao().findByEmail(cleanEmail) else null
        if (emailOwner != null && emailOwner.id != userId) {
            return Result.failure(IllegalStateException("Email already used by another account"))
        }
        val phoneOwner = if (cleanPhone.isNotBlank()) db.playerDao().findByPhone(cleanPhone) else null
        if (phoneOwner != null && phoneOwner.id != userId) {
            return Result.failure(IllegalStateException("Phone already used by another account"))
        }

        val updated = existing.copy(
            displayNameAr = displayNameAr.ifBlank { existing.displayNameAr },
            displayNameEn = displayNameEn.ifBlank { existing.displayNameEn },
            email = cleanEmail,
            phone = cleanPhone,
            favoriteGameCode = favoriteGame.code,
            avatarMediaId = avatarMediaId,
            photoUrl = photoUrl?.takeIf { it.isNotBlank() } ?: existing.photoUrl,
            photoStoragePath = photoStoragePath?.takeIf { it.isNotBlank() } ?: existing.photoStoragePath
        )
        db.playerDao().upsert(updated)
        return Result.success(updated.toDomain())
    }

    override suspend fun setPlayerSuspended(adminToken: String, playerId: String, suspended: Boolean): Result<Unit> =
        setPlayerAccountStatus(adminToken, playerId, if (suspended) AccountStatus.SUSPENDED else AccountStatus.ACTIVE)

    override suspend fun setPlayerAccountStatus(adminToken: String, playerId: String, status: AccountStatus): Result<Unit> = runCatching {
        val session = guard.requirePermission(adminToken, AdminPermission.MANAGE_USERS)
        val p = db.playerDao().getPlayerById(playerId) ?: throw IllegalArgumentException("Player not found")
        if (p.isPrimarySuperAdmin || p.adminRoleName == AdminRole.SUPER_ADMIN.name) {
            guard.logSecurityCritical(
                session.userId, p.username, "PRIMARY_SUPER_ADMIN_PROTECTED",
                "تم رفض محاولة تعديل حالة حساب المدير الأعلى المحمي",
                "Blocked status modification attempt against protected Primary Super Admin"
            )
            throw SecurityException("Primary Super Admin account is permanently protected from modification")
        }
        if (p.adminRoleName != AdminRole.NONE.name && session.adminRole != AdminRole.SUPER_ADMIN) {
            guard.logSecurityCritical(
                session.userId, p.username, "ADMIN_ACCOUNT_MOD_BLOCKED",
                "فقط المدير الأعلى يمكنه تعديل حالة حسابات المشرفين",
                "Only Primary Super Admin can suspend or activate administrator accounts"
            )
            throw SecurityException("Only Primary Super Admin can modify administrator status")
        }
        db.playerDao().upsert(p.copy(accountStatusName = status.name, isSuspended = status != AccountStatus.ACTIVE))
        if (status != AccountStatus.ACTIVE) {
            db.sessionDao().revokeSessionsForUser(playerId)
        }
    }

    override suspend fun assignAdminRole(adminToken: String, playerId: String, newRole: AdminRole): Result<Unit> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        if (newRole == AdminRole.SUPER_ADMIN) {
            guard.logSecurityCritical(
                actor.id, actor.username, "SUPER_ADMIN_CREATION_BLOCKED",
                "ممنوع إنشاء أو ترقية أي حساب إلى دور المدير الأعلى",
                "Prohibited: no administrator can promote or create another Super Admin"
            )
            throw SecurityException("Creating or promoting another Super Admin is prohibited")
        }
        val p = db.playerDao().getPlayerById(playerId) ?: throw IllegalArgumentException("User not found")
        if (p.isPrimarySuperAdmin) {
            guard.logSecurityCritical(
                actor.id, actor.username, "PRIMARY_SUPER_ADMIN_PROTECTED",
                "الحساب الرئيسي للمدير الأعلى محمي دائماً من التعديل",
                "Primary Super Admin account cannot be demoted or modified"
            )
            throw SecurityException("Primary Super Admin account cannot be modified")
        }
        val defaultPerms = AdminPermissionMatrix.permissionsFor(newRole) - AdminPermissionMatrix.superAdminExclusivePermissions
        db.playerDao().upsert(
            p.copy(
                adminRoleName = newRole.name,
                customPermissionsCsv = if (newRole == AdminRole.NONE) null else AdminPermissionMatrix.serializePermissions(defaultPerms)
            )
        )
        if (newRole == AdminRole.NONE) {
            db.sessionDao().revokeSessionsForUser(playerId)
        }
        logAuditAndSecurity(
            actor = actor,
            targetId = p.id,
            actionAr = "تغيير دور ${p.username} إلى ${newRole.titleAr}",
            actionEn = "Updated ${p.username} role to ${newRole.titleEn}",
            eventType = "ADMIN_ROLE_UPDATED",
            beforeSummary = p.adminRoleName,
            afterSummary = newRole.name
        )
    }

    override suspend fun createAdminAccount(
        adminToken: String,
        username: String,
        email: String,
        phone: String,
        initialPassword: String,
        role: AdminRole,
        permissions: Set<AdminPermission>
    ): Result<PlayerAccount> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        if (role == AdminRole.SUPER_ADMIN || role == AdminRole.NONE) {
            guard.logSecurityCritical(
                actor.id, actor.username, "SUPER_ADMIN_CREATION_BLOCKED",
                "رفض إنشاء حساب بدور غير مسموح: ${role.name}",
                "Blocked admin account creation with disallowed role ${role.name}"
            )
            throw SecurityException("Super Admin can only create ADMIN or MANAGER accounts")
        }
        val cleanName = username.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone.trim().replace(" ", "")
        if (cleanName.length < 3) throw IllegalArgumentException("Username must be at least 3 characters")
        if (cleanEmail.isNotBlank() && !InputValidators.isValidEmail(cleanEmail)) {
            throw IllegalArgumentException("Invalid email format")
        }
        if (cleanPhone.isNotBlank() && !InputValidators.isValidPhone(cleanPhone)) {
            throw IllegalArgumentException("Invalid phone number format")
        }
        InputValidators.validatePassword(initialPassword).getOrThrow()
        if (db.playerDao().findByUsername(cleanName) != null) {
            throw IllegalStateException("Username already exists")
        }
        if (cleanEmail.isNotBlank() && db.playerDao().findByEmail(cleanEmail) != null) {
            throw IllegalStateException("Email already registered")
        }
        if (cleanPhone.isNotBlank() && db.playerDao().findByPhone(cleanPhone) != null) {
            throw IllegalStateException("Phone already registered")
        }

        val salt = PasswordHasher.generateSaltHex()
        val hash = PasswordHasher.hashPassword(initialPassword, salt)
        val recHash = PasswordHasher.sha256Hex(PasswordHasher.generateRecoveryKey())
        val sanitizedPerms = permissions - AdminPermissionMatrix.superAdminExclusivePermissions
        val now = System.currentTimeMillis()
        val newAdmin = PlayerAccount(
            id = "adm_${UUID.randomUUID().toString().take(8)}",
            username = cleanName,
            displayNameAr = cleanName,
            displayNameEn = cleanName,
            avatarTag = cleanName.take(2).uppercase(),
            level = 30,
            xp = 8000,
            eloRating = 1800,
            wins = 0,
            losses = 0,
            winStreak = 0,
            lossStreak = 0,
            isCurrentUser = false,
            isDemoAccount = false,
            isBot = false,
            isSuspended = false,
            adminRole = role,
            badges = listOf(role.titleEn),
            favoriteGame = GameId.BRAIN_DUEL,
            email = cleanEmail,
            phone = cleanPhone,
            accountStatus = AccountStatus.ACTIVE,
            referralCode = ReferralCodeGenerator.generate(cleanName),
            passwordHash = hash,
            passwordSalt = salt,
            recoveryKeyHash = recHash,
            createdAt = now,
            lastLoginAt = 0L,
            isPrimarySuperAdmin = false,
            customPermissions = sanitizedPerms
        )
        db.playerDao().upsert(PlayerEntity.fromDomain(newAdmin))
        logAuditAndSecurity(
            actor = actor,
            targetId = newAdmin.id,
            actionAr = "إنشاء حساب مشرف جديد: $cleanName (${role.titleAr})",
            actionEn = "Created administrator account: $cleanName (${role.titleEn})",
            eventType = "ADMIN_ACCOUNT_CREATED",
            beforeSummary = "NONE",
            afterSummary = "${role.name} [${sanitizedPerms.size} perms]"
        )
        newAdmin
    }

    override suspend fun resetAdminPassword(adminToken: String, targetAdminId: String, newPassword: String): Result<Unit> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        InputValidators.validatePassword(newPassword).getOrThrow()
        val target = db.playerDao().getPlayerById(targetAdminId)
            ?: throw IllegalArgumentException("Administrator account not found")
        if (target.adminRoleName == AdminRole.NONE.name) {
            throw IllegalArgumentException("Target account is not an administrator")
        }
        if (target.isPrimarySuperAdmin && target.id != actor.id) {
            guard.logSecurityCritical(
                actor.id, actor.username, "PRIMARY_SUPER_ADMIN_PROTECTED",
                "منع تغيير كلمة مرور المدير الأعلى الرئيسي من حساب آخر",
                "Blocked password reset attempt on Primary Super Admin"
            )
            throw SecurityException("Primary Super Admin password is protected")
        }
        val newSalt = PasswordHasher.generateSaltHex()
        val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
        db.playerDao().upsert(target.copy(passwordSalt = newSalt, passwordHash = newHash))
        if (!target.isPrimarySuperAdmin) {
            db.sessionDao().revokeSessionsForUser(target.id)
        }
        logAuditAndSecurity(
            actor = actor,
            targetId = target.id,
            actionAr = "إعادة تعيين كلمة مرور المشرف ${target.username} (مشفرة)",
            actionEn = "Reset password for administrator ${target.username} (hashed)",
            eventType = "ADMIN_PASSWORD_RESET",
            beforeSummary = "redacted",
            afterSummary = "salted_pbkdf2_rotated"
        )
    }

    override suspend fun changeMasterAdminPassword(
        adminToken: String,
        currentPassword: String,
        newPassword: String
    ): Result<Unit> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        if (currentPassword.isBlank()) {
            throw IllegalArgumentException("Current Master password is required")
        }
        val actorEntity = db.playerDao().getPlayerById(actor.id)
            ?: throw IllegalStateException("Primary Super Admin account not found")
        if (!PasswordHasher.verifyPassword(currentPassword, actorEntity.passwordSalt, actorEntity.passwordHash)) {
            guard.logSecurityCritical(
                actor.id, actor.username, "MASTER_PASSWORD_CHANGE_BAD_CURRENT",
                "فشل تغيير كلمة مرور المدير الأعلى: كلمة المرور الحالية غير صحيحة",
                "Failed Master Admin password change: incorrect current password"
            )
            throw SecurityException("Current Master password is incorrect")
        }
        InputValidators.validatePassword(newPassword).getOrThrow()
        val newSalt = PasswordHasher.generateSaltHex()
        val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
        db.playerDao().upsert(actorEntity.copy(passwordSalt = newSalt, passwordHash = newHash))
        logAuditAndSecurity(
            actor = actor,
            targetId = actor.id,
            actionAr = "تحديث كلمة مرور المدير الأعلى الرئيسي (تشفير PBKDF2)",
            actionEn = "Updated Primary Master Admin password (salted PBKDF2 rotated)",
            eventType = "MASTER_ADMIN_PASSWORD_CHANGED",
            beforeSummary = "redacted",
            afterSummary = "salted_pbkdf2_rotated"
        )
    }

    override suspend fun updateAdminPermissions(
        adminToken: String,
        targetAdminId: String,
        role: AdminRole,
        permissions: Set<AdminPermission>
    ): Result<Unit> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        if (role == AdminRole.SUPER_ADMIN) {
            guard.logSecurityCritical(
                actor.id, actor.username, "SUPER_ADMIN_PROMOTION_BLOCKED",
                "ممنوع الترقية إلى دور المدير الأعلى",
                "Blocked privilege escalation to SUPER_ADMIN"
            )
            throw SecurityException("No administrator can be promoted to Super Admin")
        }
        val target = db.playerDao().getPlayerById(targetAdminId)
            ?: throw IllegalArgumentException("Administrator account not found")
        if (target.isPrimarySuperAdmin) {
            guard.logSecurityCritical(
                actor.id, actor.username, "PRIMARY_SUPER_ADMIN_PROTECTED",
                "منع تعديل صلاحيات المدير الأعلى الرئيسي",
                "Blocked permission alteration on Primary Super Admin"
            )
            throw SecurityException("Primary Super Admin permissions are permanently protected")
        }
        val sanitized = if (role == AdminRole.NONE) emptySet() else (permissions - AdminPermissionMatrix.superAdminExclusivePermissions)
        val beforePerms = target.customPermissionsCsv ?: "ROLE_DEFAULT(${target.adminRoleName})"
        val afterCsv = if (role == AdminRole.NONE) null else AdminPermissionMatrix.serializePermissions(sanitized)
        db.playerDao().upsert(
            target.copy(
                adminRoleName = role.name,
                customPermissionsCsv = afterCsv
            )
        )
        if (role == AdminRole.NONE) {
            db.sessionDao().revokeSessionsForUser(target.id)
        }
        logAuditAndSecurity(
            actor = actor,
            targetId = target.id,
            actionAr = "تحديث صلاحيات المشرف ${target.username} (${sanitized.size} صلاحية)",
            actionEn = "Updated permissions for ${target.username} (${role.name}: ${sanitized.size} sections)",
            eventType = "ADMIN_PERMISSIONS_UPDATED",
            beforeSummary = beforePerms,
            afterSummary = "${role.name}:${afterCsv.orEmpty()}"
        )
    }

    override suspend fun setAdminAccountActive(adminToken: String, targetAdminId: String, active: Boolean): Result<Unit> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        val target = db.playerDao().getPlayerById(targetAdminId)
            ?: throw IllegalArgumentException("Administrator account not found")
        if (target.isPrimarySuperAdmin) {
            guard.logSecurityCritical(
                actor.id, actor.username, "PRIMARY_SUPER_ADMIN_PROTECTED",
                "منع تعطيل حساب المدير الأعلى الرئيسي",
                "Blocked deactivation attempt on Primary Super Admin"
            )
            throw SecurityException("Primary Super Admin cannot be deactivated")
        }
        val nextStatus = if (active) AccountStatus.ACTIVE else AccountStatus.SUSPENDED
        db.playerDao().upsert(target.copy(accountStatusName = nextStatus.name, isSuspended = !active))
        if (!active) {
            db.sessionDao().revokeSessionsForUser(target.id)
        }
        logAuditAndSecurity(
            actor = actor,
            targetId = target.id,
            actionAr = if (active) "تفعيل حساب المشرف ${target.username}" else "تعطيل حساب المشرف ${target.username}",
            actionEn = if (active) "Activated administrator ${target.username}" else "Deactivated administrator ${target.username}",
            eventType = if (active) "ADMIN_ACTIVATED" else "ADMIN_DEACTIVATED",
            beforeSummary = target.accountStatusName,
            afterSummary = nextStatus.name
        )
    }

    override suspend fun deleteAdminAccount(adminToken: String, targetAdminId: String): Result<Unit> = runCatching {
        val (_, actor) = guard.requirePrimarySuperAdmin(adminToken)
        val target = db.playerDao().getPlayerById(targetAdminId)
            ?: throw IllegalArgumentException("Administrator account not found")
        if (target.isPrimarySuperAdmin || target.id == actor.id) {
            guard.logSecurityCritical(
                actor.id, actor.username, "PRIMARY_SUPER_ADMIN_PROTECTED",
                "منع حذف حساب المدير الأعلى الرئيسي",
                "Blocked deletion attempt on Primary Super Admin"
            )
            throw SecurityException("Primary Super Admin cannot be deleted")
        }
        if (target.adminRoleName == AdminRole.NONE.name) {
            throw IllegalArgumentException("Target account is not an administrator")
        }
        db.sessionDao().revokeSessionsForUser(target.id)
        db.playerDao().deleteById(target.id)
        logAuditAndSecurity(
            actor = actor,
            targetId = target.id,
            actionAr = "حذف حساب المشرف ${target.username}",
            actionEn = "Deleted administrator account ${target.username}",
            eventType = "ADMIN_ACCOUNT_DELETED",
            beforeSummary = "${target.username} (${target.adminRoleName})",
            afterSummary = "DELETED"
        )
    }

    private suspend fun logAuditAndSecurity(
        actor: PlayerAccount,
        targetId: String,
        actionAr: String,
        actionEn: String,
        eventType: String,
        beforeSummary: String,
        afterSummary: String
    ) {
        val now = System.currentTimeMillis()
        db.adminDao().insertAuditLog(
            AuditLogEntity.fromDomain(
                AuditLogEntry(
                    id = "aud_${UUID.randomUUID().toString().take(8)}",
                    actorName = actor.username,
                    actorRole = actor.adminRole,
                    actionAr = actionAr,
                    actionEn = actionEn,
                    targetId = targetId,
                    timestamp = now,
                    beforeSummary = beforeSummary,
                    afterSummary = afterSummary
                )
            )
        )
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity.fromDomain(
                SecurityEvent(
                    id = "sec_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = actor.id,
                    actorUsername = actor.username,
                    eventType = eventType,
                    severity = "INFO",
                    detailsAr = actionAr,
                    detailsEn = actionEn,
                    timestamp = now
                )
            )
        )
    }

    override suspend fun upsertBotProfile(adminToken: String, bot: BotProfile): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAME_DEEP_SETTINGS)
        db.botDao().upsert(BotProfileEntity.fromDomain(bot))
    }

    override suspend fun deleteBotProfile(adminToken: String, botId: String): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_GAME_DEEP_SETTINGS)
        db.botDao().deleteById(botId)
    }
}

class LocalReferralRepository(
    private val db: OneVOneDatabase,
    private val walletRepo: WalletRepository,
    private val guard: AdminAuthorizationGuard
) : ReferralRepository {
    override val referralConfig: Flow<ReferralConfig> = db.referralDao().observeConfig().map {
        it?.toDomain() ?: SeedDataV2.initialReferralConfig()
    }

    override val referralRecords: Flow<List<ReferralRecord>> = db.referralDao().observeRecords().map { list ->
        list.map { it.toDomain() }
    }

    override suspend fun redeemReferralCode(userId: String, rawCode: String): Result<ReferralRecord> {
        val config = db.referralDao().getConfigOnce()?.toDomain() ?: SeedDataV2.initialReferralConfig()
        if (!config.enabled) return Result.failure(IllegalStateException("Referral system is currently disabled"))

        val code = ReferralCodeGenerator.normalize(rawCode)
        if (code.isBlank()) return Result.failure(IllegalArgumentException("Referral code cannot be blank"))

        val referred = db.playerDao().getPlayerById(userId)?.toDomain()
            ?: return Result.failure(IllegalArgumentException("Player not found"))

        // Prevent duplicate redemption by the same user
        if (db.referralDao().findCompletedForReferredUser(userId) != null) {
            logAbuse(referred, code, "Duplicate referral redemption blocked")
            return Result.failure(IllegalStateException("You have already redeemed a referral code"))
        }

        val referrer = db.playerDao().findByReferralCode(code)?.toDomain()
            ?: return Result.failure(IllegalArgumentException("Referral code not found"))

        // Prevent self-referral and identical email/phone abuse
        if (referrer.id == referred.id ||
            (referrer.email.isNotBlank() && referrer.email.equals(referred.email, ignoreCase = true)) ||
            (referrer.phone.isNotBlank() && referrer.phone == referred.phone)
        ) {
            logAbuse(referred, code, "Self-referral blocked")
            return Result.failure(IllegalStateException("Self-referral is prohibited"))
        }

        val count = db.referralDao().countCompletedForReferrer(referrer.id)
        if (count >= config.maxReferralsPerUser) {
            return Result.failure(IllegalStateException("Referrer has reached the maximum referral limit"))
        }

        val now = System.currentTimeMillis()
        if (config.referrerRewardPoints > 0) {
            walletRepo.recordRewardPayout(
                txRef = "TX-REF-R-${referred.id.takeLast(6)}",
                type = TxType.REFERRAL_REWARD_REFERRER,
                points = config.referrerRewardPoints,
                descAr = "مكافأة إحالة اللاعب ${referred.username}",
                descEn = "Referral reward for inviting ${referred.username}",
                category = config.rewardCategory,
                targetUserId = referrer.id
            )
        }
        if (config.inviteeWelcomePoints > 0) {
            walletRepo.recordRewardPayout(
                txRef = "TX-REF-W-${referred.id.takeLast(6)}",
                type = TxType.REFERRAL_WELCOME_BONUS,
                points = config.inviteeWelcomePoints,
                descAr = "مكافأة ترحيب لاستخدام رمز الإحالة $code",
                descEn = "Welcome referral bonus for code $code",
                category = config.rewardCategory,
                targetUserId = referred.id
            )
        }

        val entity = db.playerDao().getPlayerById(userId)!!
        db.playerDao().upsert(entity.copy(referredByCode = code))

        val record = ReferralRecord(
            id = "ref_${UUID.randomUUID().toString().take(8)}",
            referrerUserId = referrer.id,
            referrerUsername = referrer.username,
            referredUserId = referred.id,
            referredUsername = referred.username,
            codeUsed = code,
            referrerReward = config.referrerRewardPoints,
            inviteeReward = config.inviteeWelcomePoints,
            status = ReferralStatus.COMPLETED,
            timestamp = now
        )
        db.referralDao().insertRecord(ReferralRecordEntity.fromDomain(record))
        return Result.success(record)
    }

    override suspend fun updateReferralConfig(adminToken: String, config: ReferralConfig): Result<Unit> = runCatching {
        guard.requirePermission(adminToken, AdminPermission.MANAGE_REFERRALS)
        db.referralDao().upsertConfig(ReferralConfigEntity.fromDomain(config))
    }

    private suspend fun logAbuse(player: PlayerAccount, code: String, reason: String) {
        db.referralDao().insertRecord(
            ReferralRecordEntity.fromDomain(
                ReferralRecord(
                    id = "ref_blk_${UUID.randomUUID().toString().take(6)}",
                    referrerUserId = player.id,
                    referrerUsername = player.username,
                    referredUserId = player.id,
                    referredUsername = player.username,
                    codeUsed = code,
                    referrerReward = 0,
                    inviteeReward = 0,
                    status = ReferralStatus.BLOCKED_ABUSE,
                    timestamp = System.currentTimeMillis()
                )
            )
        )
        db.adminDao().insertSecurityEvent(
            SecurityEventEntity.fromDomain(
                SecurityEvent(
                    UUID.randomUUID().toString(), player.id, player.username,
                    "REFERRAL_ABUSE_BLOCKED", "WARN",
                    "تم منع محاولة إحالة مخالفة: $reason ($code)",
                    "Blocked invalid referral attempt: $reason ($code)",
                    System.currentTimeMillis()
                )
            )
        )
    }
}
