package com.example

import com.example.data.local.PlayerEntity
import com.example.data.local.UserChatProfileEntity
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminRole
import com.example.domain.model.GameId
import com.example.domain.model.PlayerAccount
import com.example.domain.model.UserChatProfile
import com.example.domain.security.PasswordHasher
import com.example.domain.security.ReferralCodeGenerator

/**
 * Isolated test-only fixtures living strictly under src/test/ so src/main/ ships
 * cleanly with zero demo accounts, zero test admins, and zero fake balances.
 */
object TestFixtures {

    suspend fun ensureTestAdmins(container: AppContainer) {
        container.awaitInitialized()
        val db = container.database
        val now = System.currentTimeMillis()

        suspend fun insertAdminIfMissing(
            id: String,
            username: String,
            displayNameAr: String,
            displayNameEn: String,
            email: String,
            rawPassword: String,
            role: AdminRole,
            isPrimarySuper: Boolean
        ) {
            if (db.playerDao().getPlayerById(id) != null) return
            val salt = PasswordHasher.generateSaltHex()
            val hash = PasswordHasher.hashPassword(rawPassword, salt)
            val recHash = PasswordHasher.sha256Hex("1V1-TEST-REC-$id")
            val account = PlayerAccount(
                id = id,
                username = username,
                displayNameAr = displayNameAr,
                displayNameEn = displayNameEn,
                avatarTag = username.take(2).uppercase(),
                level = 50,
                xp = 15000,
                eloRating = 2200,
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
                email = email,
                phone = "",
                accountStatus = AccountStatus.ACTIVE,
                referralCode = ReferralCodeGenerator.generate(username),
                passwordHash = hash,
                passwordSalt = salt,
                recoveryKeyHash = recHash,
                createdAt = now,
                lastLoginAt = now,
                isPrimarySuperAdmin = isPrimarySuper
            )
            db.playerDao().upsert(PlayerEntity.fromDomain(account))
        }

        insertAdminIfMissing(
            id = "admin_super",
            username = "MasterOwner",
            displayNameAr = "المدير الأعلى للاختبار",
            displayNameEn = "Test Super Admin",
            email = "superadmin@1v1club.local",
            rawPassword = "1v1@SuperAdmin",
            role = AdminRole.SUPER_ADMIN,
            isPrimarySuper = true
        )
        insertAdminIfMissing(
            id = "admin_ops",
            username = "OpsModerator",
            displayNameAr = "مشرف العمليات للاختبار",
            displayNameEn = "Test Ops Admin",
            email = "admin@1v1club.local",
            rawPassword = "1v1@AdminOps",
            role = AdminRole.ADMIN,
            isPrimarySuper = false
        )
        insertAdminIfMissing(
            id = "admin_mgr",
            username = "ContentManager",
            displayNameAr = "مدير المحتوى للاختبار",
            displayNameEn = "Test Content Manager",
            email = "manager@1v1club.local",
            rawPassword = "1v1@ManagerCms",
            role = AdminRole.MANAGER,
            isPrimarySuper = false
        )
    }

    suspend fun ensureTestPlayer(
        container: AppContainer,
        username: String = "AlphaPro",
        email: String = "alpha.test@example.com"
    ): PlayerAccount {
        container.awaitInitialized()
        val db = container.database
        db.playerDao().getCurrentUserOnce()?.let { return it.toDomain() }
        val existingByEmail = db.playerDao().findByEmail(email)
        if (existingByEmail != null) {
            db.playerDao().clearCurrentUserFlags()
            db.playerDao().upsert(existingByEmail.copy(isCurrentUser = true))
            return existingByEmail.toDomain().copy(isCurrentUser = true)
        }
        return container.authRepository.registerPlayerAccount(
            username = username,
            email = email,
            phone = "",
            password = "TestPassword123",
            referralCodeInput = null
        ).getOrThrow().account
    }

    suspend fun ensurePeerPlayer(
        container: AppContainer,
        id: String = "peer_zaid",
        username: String = "ZaidTest",
        email: String = "zaid.peer@example.com"
    ): PlayerAccount {
        container.awaitInitialized()
        val db = container.database
        db.playerDao().getPlayerById(id)?.let { return it.toDomain() }
        val now = System.currentTimeMillis()
        val salt = PasswordHasher.generateSaltHex()
        val hash = PasswordHasher.hashPassword("PeerPassword123", salt)
        val account = PlayerAccount(
            id = id,
            username = username,
            displayNameAr = username,
            displayNameEn = username,
            avatarTag = username.take(2).uppercase(),
            level = 4,
            xp = 800,
            eloRating = 1350,
            wins = 3,
            losses = 1,
            winStreak = 2,
            lossStreak = 0,
            isCurrentUser = false,
            isDemoAccount = false,
            isBot = false,
            isSuspended = false,
            adminRole = AdminRole.NONE,
            badges = listOf("Contender"),
            favoriteGame = GameId.TANK_BATTLE,
            email = email,
            phone = "",
            accountStatus = AccountStatus.ACTIVE,
            referralCode = ReferralCodeGenerator.generate(username),
            passwordHash = hash,
            passwordSalt = salt,
            recoveryKeyHash = PasswordHasher.sha256Hex("1V1-PEER-$id"),
            createdAt = now,
            lastLoginAt = now
        )
        db.playerDao().upsert(PlayerEntity.fromDomain(account))
        db.messagingDao().upsertChatProfile(
            UserChatProfileEntity.fromDomain(UserChatProfile(userId = id, isOnline = true, lastSeenAt = now))
        )
        return account
    }
}
