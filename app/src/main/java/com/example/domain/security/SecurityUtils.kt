package com.example.domain.security

import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminRole
import com.example.domain.model.LuckPrizeTier
import com.example.domain.model.PlayerAccount
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class AdminPermission(val titleAr: String, val titleEn: String) {
    VIEW_OVERVIEW("عرض الملخص التنفيذي", "View Overview"),
    MANAGE_USERS("إدارة اللاعبين والحسابات", "Manage Users & Accounts"),
    MANAGE_GAMES("إدارة الألعاب والإنشاء", "Manage Games & Creation"),
    MANAGE_GAME_DEEP_SETTINGS("إعدادات الألعاب المستقلة", "Individual Game Settings"),
    MANAGE_LUCK("إدارة أنشطة الحظ والاحتمالات", "Manage Luck & Probabilities"),
    MANAGE_WALLET_ECONOMY("إدارة المحفظة والاقتصاد", "Manage Wallet & Economy"),
    MANAGE_PACKAGES("إدارة باقات النقاط", "Manage Points Packages"),
    MANAGE_REFERRALS("إدارة نظام الإحالة", "Manage Referral System"),
    MANAGE_REWARDS("إدارة المكافآت والمهام", "Manage Rewards & Missions"),
    MANAGE_PROMOS("إدارة الحملات الترويجية", "Manage Promotions & Campaigns"),
    MANAGE_MEDIA("إدارة مكتبة الوسائط", "Manage Media Library"),
    MANAGE_CMS("إدارة محتوى الواجهة والصفحة الرئيسية", "Manage Homepage & Interface CMS"),
    VIEW_TRANSACTIONS("عرض سجل المعاملات", "View Transaction History"),
    VIEW_REPORTS("عرض الإحصائيات والتقارير", "View Statistics & Reports"),
    MANAGE_SECURITY("إدارة الأمان والصلاحيات", "Manage Security & Permissions"),
    VIEW_AUDIT_LOGS("عرض سجل التدقيق الإداري", "View Audit Logs"),
    MANAGE_CHAT("إدارة الدردشة والدعم الرسمي", "Manage Chat & Support")
}

object AdminPermissionMatrix {
    private val superAdminPerms = AdminPermission.entries.toSet()

    /** Permissions reserved strictly for the primary owner Super Admin account. */
    val superAdminExclusivePermissions: Set<AdminPermission> = setOf(
        AdminPermission.MANAGE_SECURITY
    )

    /** Permissions that Super Admin may grant or revoke per ADMIN / MANAGER account. */
    val delegatablePermissions: Set<AdminPermission> =
        superAdminPerms - superAdminExclusivePermissions

    private val adminPerms = setOf(
        AdminPermission.VIEW_OVERVIEW,
        AdminPermission.MANAGE_USERS,
        AdminPermission.MANAGE_GAMES,
        AdminPermission.MANAGE_GAME_DEEP_SETTINGS,
        AdminPermission.MANAGE_LUCK,
        AdminPermission.MANAGE_REFERRALS,
        AdminPermission.MANAGE_REWARDS,
        AdminPermission.MANAGE_PROMOS,
        AdminPermission.MANAGE_MEDIA,
        AdminPermission.MANAGE_CMS,
        AdminPermission.VIEW_TRANSACTIONS,
        AdminPermission.VIEW_REPORTS,
        AdminPermission.VIEW_AUDIT_LOGS,
        AdminPermission.MANAGE_CHAT
    )

    private val managerPerms = setOf(
        AdminPermission.VIEW_OVERVIEW,
        AdminPermission.MANAGE_REWARDS,
        AdminPermission.MANAGE_PROMOS,
        AdminPermission.MANAGE_MEDIA,
        AdminPermission.MANAGE_CMS,
        AdminPermission.VIEW_TRANSACTIONS,
        AdminPermission.VIEW_REPORTS
    )

    private val supportPerms = setOf(
        AdminPermission.VIEW_OVERVIEW,
        AdminPermission.MANAGE_CHAT,
        AdminPermission.VIEW_REPORTS
    )

    fun permissionsFor(role: AdminRole): Set<AdminPermission> = when (role) {
        AdminRole.SUPER_ADMIN -> superAdminPerms
        AdminRole.ADMIN -> adminPerms
        AdminRole.MANAGER -> managerPerms
        AdminRole.SUPPORT -> supportPerms
        AdminRole.NONE -> emptySet()
    }

    fun hasPermission(role: AdminRole, permission: AdminPermission): Boolean =
        permission in permissionsFor(role)

    fun effectivePermissions(account: PlayerAccount): Set<AdminPermission> {
        if (account.accountStatus != AccountStatus.ACTIVE || account.isSuspended) return emptySet()
        if (account.adminRole == AdminRole.SUPER_ADMIN && account.isPrimarySuperAdmin) {
            return superAdminPerms
        }
        if (account.adminRole == AdminRole.NONE) return emptySet()
        val base = account.customPermissions ?: permissionsFor(account.adminRole)
        return base - superAdminExclusivePermissions
    }

    fun hasEffectivePermission(account: PlayerAccount, permission: AdminPermission): Boolean =
        permission in effectivePermissions(account)

    fun serializePermissions(perms: Set<AdminPermission>?): String? {
        if (perms == null) return null
        return (perms - superAdminExclusivePermissions).joinToString(",") { it.name }
    }

    fun deserializePermissions(csv: String?): Set<AdminPermission>? {
        if (csv == null) return null
        if (csv.isBlank()) return emptySet()
        return csv.split(",")
            .mapNotNull { token -> AdminPermission.entries.firstOrNull { it.name == token.trim() } }
            .toSet() - superAdminExclusivePermissions
    }
}

object PasswordHasher {
    private val secureRandom = SecureRandom()
    private const val ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256

    fun generateSaltHex(bytes: Int = 16): String {
        val buf = ByteArray(bytes)
        secureRandom.nextBytes(buf)
        return buf.toHex()
    }

    fun hashPassword(password: String, saltHex: String): String {
        val salt = saltHex.hexToBytes()
        val hashBytes = try {
            val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (_: Exception) {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            digest.digest(password.toByteArray(Charsets.UTF_8))
        }
        return hashBytes.toHex()
    }

    fun verifyPassword(password: String, saltHex: String, expectedHashHex: String): Boolean {
        if (saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actual = hashPassword(password, saltHex)
        return constantTimeEquals(actual, expectedHashHex)
    }

    fun generateSessionToken(): String {
        val buf = ByteArray(24)
        secureRandom.nextBytes(buf)
        return "sess_${buf.toHex()}"
    }

    fun generateRecoveryKey(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun block(len: Int) = buildString {
            repeat(len) { append(chars[secureRandom.nextInt(chars.length)]) }
        }
        return "1V1-${block(4)}-${block(4)}"
    }

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.toHex()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray {
        val clean = trim()
        if (clean.length % 2 != 0) return clean.toByteArray(Charsets.UTF_8)
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}

object ReferralCodeGenerator {
    private val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generate(prefixSeed: String): String {
        val cleanPrefix = prefixSeed
            .uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(3)
            .padEnd(3, 'X')
        val suffix = buildString {
            repeat(4) { append(chars[random.nextInt(chars.length)]) }
        }
        return "1V1-$cleanPrefix$suffix"
    }

    fun normalize(code: String): String = code.trim().uppercase()
}

object InputValidators {
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val phoneRegex = Regex("^\\+?[0-9]{7,15}$")

    fun isValidEmail(email: String): Boolean = emailRegex.matches(email.trim())
    fun isValidPhone(phone: String): Boolean = phoneRegex.matches(phone.trim().replace(" ", "").replace("-", ""))
    fun isValidIdentifier(identifier: String): Boolean {
        val trimmed = identifier.trim()
        return isValidEmail(trimmed) || isValidPhone(trimmed) || trimmed.length >= 3
    }

    fun validatePassword(password: String): Result<Unit> {
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
        }
        return Result.success(Unit)
    }
}

data class LuckDrawOutcome(
    val winningTier: LuckPrizeTier,
    val verificationDigest: String
)

object LuckProbabilityEngine {
    fun validateProbabilities(tiers: List<LuckPrizeTier>): Result<Unit> {
        val activeTiers = tiers.filter { it.active }
        if (activeTiers.isEmpty()) {
            return Result.failure(IllegalArgumentException("At least one active prize tier is required"))
        }
        if (activeTiers.any { it.probabilityPercent <= 0 || it.probabilityPercent > 100 }) {
            return Result.failure(IllegalArgumentException("Each active prize probability must be between 1% and 100%"))
        }
        val totalWeight = activeTiers.sumOf { it.probabilityPercent }
        if (totalWeight != 100) {
            return Result.failure(
                IllegalArgumentException("Published probabilities must sum to exactly 100% (currently $totalWeight%)")
            )
        }
        return Result.success(Unit)
    }

    fun drawPrize(
        tiers: List<LuckPrizeTier>,
        nonce: String,
        random: SecureRandom = SecureRandom()
    ): Result<LuckDrawOutcome> {
        val validation = validateProbabilities(tiers)
        if (validation.isFailure) return Result.failure(validation.exceptionOrNull()!!)

        val activeTiers = tiers.filter { it.active }
        val eligibleTiers = activeTiers.filter { it.totalQuantity < 0 || it.remainingQuantity > 0 }
        val pool = eligibleTiers.ifEmpty { activeTiers }
        val totalWeight = pool.sumOf { it.probabilityPercent }.coerceAtLeast(1)

        val roll = random.nextInt(totalWeight)
        var cumulative = 0
        var chosen = pool.last()
        for (tier in pool) {
            cumulative += tier.probabilityPercent
            if (roll < cumulative) {
                chosen = tier
                break
            }
        }
        val digest = PasswordHasher.sha256Hex("${chosen.id}:${chosen.prizePoints}:$roll:$totalWeight:$nonce")
        return Result.success(LuckDrawOutcome(winningTier = chosen, verificationDigest = digest.take(16).uppercase()))
    }
}
