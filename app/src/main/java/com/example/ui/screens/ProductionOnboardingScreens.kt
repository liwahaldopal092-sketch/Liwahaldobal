package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.R
import com.example.data.remote.JoinQueueOutcome
import com.example.data.remote.MatchSessionDoc
import com.example.data.remote.MatchmakingTicketDoc
import com.example.data.remote.ProductionAuthManager
import com.example.domain.economy.CompetitionEconomy
import com.example.domain.economy.SypCurrencyFormatter
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.ClubUiState
import com.example.ui.MatchSetup
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

@Composable
fun ProductionAuthGateScreen(
    language: AppLanguage,
    cloudError: String?,
    onToggleLanguage: () -> Unit,
    onSignedIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAr = language == AppLanguage.AR
    val colors = OneVOneTheme.colors

    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember(cloudError) { mutableStateOf(cloudError) }

    LoginArenaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("production_auth_gate_screen"),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    text = if (BuildConfig.DEBUG) {
                        if (isAr) "نسخة التطوير DEBUG • v${BuildConfig.VERSION_NAME}" else "DEBUG BUILD • v${BuildConfig.VERSION_NAME}"
                    } else {
                        if (isAr) "الإصدار الرسمي 1V1 • v${BuildConfig.VERSION_NAME}" else "PRODUCTION LAUNCH • v${BuildConfig.VERSION_NAME}"
                    },
                    color = if (BuildConfig.DEBUG) colors.gold else colors.win
                )
                OutlinedButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (isAr) "EN" else "AR")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(ElectricPurple, ElectricBlue)))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_esports_hero),
                    contentDescription = "1V1 CLUB Arena",
                    contentScale = ContentScale.Crop,
                    alpha = 0.42f,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "1V1 CLUB",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PureWhite,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr)
                            "منصة المنافسات المباشرة والألعاب الجماعية المعتمدة"
                        else
                            "Official Real-Time 1V1 Competitive Arena",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            GlassCard(accentColor = colors.purple, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isAr) "تسجيل الدخول الآمن عبر Google" else "Secure Google Sign-In",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isAr)
                        "سجّل الدخول بحساب Google الموثق للوصول إلى ملفك الشخصي، محفظتك بالليرة السورية، والمباريات الحقيقية عبر الإنترنت."
                    else
                        "Sign in with your verified Google account to sync your profile, SYP wallet ledger, and live online 1v1 matches.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = CrimsonAlert.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.alert,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                if (busy) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (isAr) "جارٍ التحقق عبر Google..." else "Signing in with Google...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    NeonGradientButton(
                        text = if (isAr) "المتابعة باستخدام Google" else "Continue with Google",
                        icon = Icons.Default.VerifiedUser,
                        onClick = {
                            busy = true
                            statusMessage = null
                            ProductionAuthManager.onGoogleSignInClicked(
                                context = context,
                                scope = scope,
                                language = language,
                                onAuthSuccess = {
                                    busy = false
                                    onSignedIn()
                                },
                                onAuthCancelled = {
                                    busy = false
                                    statusMessage = if (isAr)
                                        "تم إلغاء عملية تسجيل الدخول. اضغط للمحاولة مرة أخرى."
                                    else
                                        "Sign-in cancelled. Tap to try again."
                                },
                                onAuthError = { err ->
                                    busy = false
                                    statusMessage = err
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "google_signin_btn"
                    )
                }
            }

            GlassCard(accentColor = colors.blue, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = colors.cyan)
                    Text(
                        text = if (isAr)
                            "بيئة إنتاجية خالية من الحسابات التجريبية أو اللاعبين الوهميين — جميع المواجهات والأرصدة موثقة سحابياً."
                        else
                            "Clean production ledger — zero mock players, zero demo balances, verified cloud matchmaking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun FirstAdminSetupScreen(
    verifiedEmail: String,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onClaimSuperAdmin: (displayName: String, username: String, vaultPassphrase: String, (Result<Unit>) -> Unit) -> Unit,
    onSwitchGoogleAccount: () -> Unit
) {
    val isAr = language == AppLanguage.AR
    val colors = OneVOneTheme.colors

    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var vaultPassphrase by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("first_admin_setup_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    text = if (isAr) "إعداد المدير العام الأول" else "INITIAL SUPER ADMIN SETUP",
                    color = colors.gold
                )
                OutlinedButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (isAr) "EN" else "AR")
                }
            }

            GlassCard(accentColor = colors.gold, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = colors.gold, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAr) "تهيئة النظام الرسمي لمرة واحدة" else "One-Time Platform Initialization",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = verifiedEmail,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.cyan
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isAr)
                        "لم يتم تعيين مدير عام للمنصة بعد. بتأكيد هذه الخطوة سيُقفل التأسيس الأول ويُمنح هذا الحساب صلاحية Super Admin الكاملة."
                    else
                        "No Super Admin has been configured yet. Claiming this locks /config/platform_init permanently to this verified Google account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; errorMsg = null },
                    label = { Text(if (isAr) "الاسم المعروض للمدير" else "Admin Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("init_admin_display_name")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; errorMsg = null },
                    label = { Text(if (isAr) "اسم المستخدم الإداري (3+ أحرف)" else "Admin Username (3+ chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("init_admin_username")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = vaultPassphrase,
                    onValueChange = { vaultPassphrase = it; errorMsg = null },
                    label = { Text(if (isAr) "رمز حماية خزنة الإدارة (اختياري)" else "Admin Vault Passphrase (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("init_admin_vault_pw")
                )

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMsg!!, color = colors.alert, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(14.dp))
                NeonGradientButton(
                    text = if (busy) (if (isAr) "جارٍ التفعيل..." else "Initializing...")
                    else (if (isAr) "تعيين كمدير أعلى رسمي" else "Initialize Official Super Admin"),
                    icon = Icons.Default.Verified,
                    enabled = !busy,
                    onClick = {
                        val cleanUser = username.trim().replace(" ", "_")
                        if (cleanUser.length < 3) {
                            errorMsg = if (isAr) "اسم المستخدم يجب أن يكون 3 أحرف على الأقل" else "Username must be at least 3 characters"
                            return@NeonGradientButton
                        }
                        busy = true
                        errorMsg = null
                        onClaimSuperAdmin(displayName.trim().ifBlank { cleanUser }, cleanUser, vaultPassphrase.trim()) { res ->
                            busy = false
                            res.onFailure { errorMsg = it.localizedMessage ?: "Initialization failed" }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "claim_super_admin_btn"
                )
            }

            OutlinedButton(
                onClick = onSwitchGoogleAccount,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isAr) "تبديل حساب Google" else "Switch Google Account")
            }
        }
    }
}

@Composable
fun PlayerOnboardingScreen(
    verifiedEmail: String,
    games: List<GameCatalogItem>,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onRegisterPlayer: (
        username: String,
        displayName: String,
        phone: String,
        favoriteGame: GameId,
        referralCode: String?,
        pickedAvatarUri: Uri?,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    registrationDiagnostic: RegistrationDiagnostic = RegistrationDiagnostic()
) {
    val isAr = language == AppLanguage.AR
    val colors = OneVOneTheme.colors

    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var favoriteGame by remember { mutableStateOf(GameId.BRAIN_DUEL) }
    var referralCode by remember { mutableStateOf("") }
    var pickedAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pickedAvatarUri = uri
    }

    val skillGames = remember(games) {
        games.filter { !it.isChanceDemoOnly }.ifEmpty {
            listOf(GameId.BRAIN_DUEL, GameId.TANK_BATTLE, GameId.ARENA_FIGHT, GameId.ROCKET_DUEL, GameId.BILLIARDS, GameId.COLOR_CLASH)
                .map { id ->
                    GameCatalogItem(
                        id = id, titleAr = id.name, titleEn = id.name, subtitleAr = "", subtitleEn = "",
                        descAr = "", descEn = "", category = GameCategory.SKILL_DUEL
                    )
                }
        }
    }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("player_onboarding_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    text = if (isAr) "إعداد ملف اللاعب" else "CREATE PLAYER PROFILE",
                    color = colors.cyan
                )
                OutlinedButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (isAr) "EN" else "AR")
                }
            }

            GlassCard(accentColor = colors.purple, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isAr) "أهلاً بك في 1V1 CLUB" else "Welcome to 1V1 CLUB",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = verifiedEmail,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.blue
                )
                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (pickedAvatarUri != null)
                            (if (isAr) "تم اختيار صورة شخصية ✓" else "Avatar Photo Selected ✓")
                        else
                            (if (isAr) "اختيار صورة شخصية (اختياري)" else "Pick Avatar Photo (Optional)")
                    )
                }
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; errorMsg = null },
                    label = { Text(if (isAr) "اسم المستخدم الفريد (3–30 حرفاً)" else "Unique Username (3–30 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_username_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; errorMsg = null },
                    label = { Text(if (isAr) "الاسم المعروض" else "Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_display_name_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; errorMsg = null },
                    label = { Text(if (isAr) "رقم الهاتف (اختياري)" else "Phone Number (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_phone_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = referralCode,
                    onValueChange = { referralCode = it; errorMsg = null },
                    label = { Text(if (isAr) "رمز الإحالة (اختياري)" else "Referral Code (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isAr) "لعبتك المفضلة" else "Favorite Game",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(skillGames, key = { it.id.code }) { g ->
                        FilterChip(
                            selected = favoriteGame == g.id,
                            onClick = { favoriteGame = g.id },
                            label = { Text(if (isAr) g.titleAr else g.titleEn) }
                        )
                    }
                }

                if (busy || registrationDiagnostic.stage != RegistrationStage.IDLE) {
                    if (busy) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_diagnostic_progress")
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = if (isAr) registrationDiagnostic.stage.titleAr else registrationDiagnostic.stage.titleEn,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.cyan
                            )
                        }
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    val stageHint = if (registrationDiagnostic.stage == RegistrationStage.FAILED && registrationDiagnostic.message.isNotBlank()) {
                        " (${registrationDiagnostic.message})"
                    } else if (registrationDiagnostic.stage != RegistrationStage.IDLE) {
                        " [${if (isAr) registrationDiagnostic.stage.titleAr else registrationDiagnostic.stage.titleEn}]"
                    } else ""
                    Text("${errorMsg!!}$stageHint", color = colors.alert, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(14.dp))
                NeonGradientButton(
                    text = if (busy) (if (isAr) "جارٍ إنشاء الملف..." else "Creating Profile...")
                    else (if (isAr) "إنشاء الحساب الرسمي" else "Create Official Profile"),
                    icon = Icons.Default.CheckCircle,
                    enabled = !busy,
                    onClick = {
                        val cleanUser = username.trim().replace(" ", "_")
                        if (cleanUser.length < 3 || cleanUser.length > 30) {
                            errorMsg = if (isAr) "اسم المستخدم يجب أن يكون بين 3 و 30 حرفاً" else "Username must be 3–30 characters"
                            return@NeonGradientButton
                        }
                        busy = true
                        errorMsg = null
                        onRegisterPlayer(
                            cleanUser,
                            displayName.trim().ifBlank { cleanUser },
                            phone.trim(),
                            favoriteGame,
                            referralCode.trim().takeIf { it.isNotBlank() },
                            pickedAvatarUri
                        ) { res ->
                            busy = false
                            res.onFailure { errorMsg = it.localizedMessage ?: "Registration failed" }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "complete_onboarding_btn"
                )
            }

            OutlinedButton(
                onClick = onSwitchGoogleAccount,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isAr) "تسجيل الخروج" else "Sign Out")
            }
        }
    }
}

private enum class OnlineMatchmakingPhase {
    IDLE,
    SEARCHING,
    TIMED_OUT,
    PREPARING
}

@Composable
fun RealMatchmakingScreen(
    game: GameCatalogItem,
    state: ClubUiState,
    onJoinQueue: (GameCatalogItem, GameMode, PlayStyle, (Result<JoinQueueOutcome>) -> Unit) -> Unit,
    onCancelQueue: (GameId, isTimeout: Boolean) -> Unit,
    observeQueueTicket: (GameId, String) -> Flow<MatchmakingTicketDoc?>,
    observeActiveMatch: (String) -> Flow<MatchSessionDoc?>,
    onSetMatchReady: (String, isHost: Boolean) -> Unit,
    onCancelPreparingMatch: (String) -> Unit,
    onDismiss: () -> Unit,
    onStartMatch: (MatchSetup) -> Unit
) {
    val s = LocalStrings.current
    val lang = state.language
    val isAr = lang == AppLanguage.AR
    val colors = OneVOneTheme.colors
    val myUid = state.cloudAuthUid ?: state.currentUser?.id.orEmpty()
    val myUsername = state.remotePublicProfile?.username ?: state.currentUser?.username.orEmpty()
    val myLevel = (state.remotePublicProfile?.level?.toInt() ?: state.currentUser?.level ?: 1)
    val myAvailableSyp = (state.remoteWallet?.effectiveAvailablePoints()?.toInt() ?: state.wallet.availablePoints)

    var selectedKind by remember {
        mutableStateOf(if (game.supportsRanked) MatchmakingKind.RANKED_MATCH else MatchmakingKind.PRACTICE_MATCH)
    }
    var selectedMode by remember {
        mutableStateOf(if (game.supportsRanked) GameMode.RANKED else GameMode.PRACTICE)
    }
    var selectedStyle by remember {
        mutableStateOf(if (game.supportsRealTime) PlayStyle.REAL_TIME else PlayStyle.TURN_BASED)
    }
    var equalEquipmentMode by remember(game.id) {
        mutableStateOf(game.equalEquipmentMode || state.economyConfig.competitiveEqualModeDefault)
    }

    var phase by remember { mutableStateOf(OnlineMatchmakingPhase.IDLE) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var activeMatchId by remember { mutableStateOf<String?>(null) }
    var isHost by remember { mutableStateOf(true) }
    var opponentUid by remember { mutableStateOf<String?>(null) }
    var opponentName by remember { mutableStateOf<String?>(null) }
    var opponentRating by remember { mutableIntStateOf(1200) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    val queueTicket by remember(game.id, myUid, phase) {
        observeQueueTicket(game.id, myUid)
    }.collectAsState(initial = null)

    val activeSession by remember(activeMatchId) {
        observeActiveMatch(activeMatchId.orEmpty())
    }.collectAsState(initial = null)

    val effectiveEntryFee = if (selectedKind == MatchmakingKind.PRACTICE_MATCH || selectedMode == GameMode.PRACTICE) {
        0
    } else {
        game.entryFeeDemo.coerceAtLeast(0)
    }
    val payoutPreview = remember(effectiveEntryFee, state.economyConfig) {
        CompetitionEconomy.calculateMatchPayout(effectiveEntryFee, state.economyConfig)
    }

    // Detect when another real player matches with our SEARCHING queue ticket
    LaunchedEffect(queueTicket?.status, queueTicket?.matchSessionId, phase) {
        val t = queueTicket
        if (phase == OnlineMatchmakingPhase.SEARCHING && t != null && t.status == "MATCHED" && !t.matchSessionId.isNullOrBlank()) {
            activeMatchId = t.matchSessionId
            isHost = true
            opponentUid = t.opponentUid
            val matchedOpp = state.allPlayers.firstOrNull { it.id == t.opponentUid }
            if (matchedOpp != null) {
                opponentRating = matchedOpp.eloRating
                if (opponentName.isNullOrBlank()) opponentName = matchedOpp.username
            }
            phase = OnlineMatchmakingPhase.PREPARING
        }
    }

    // 30-second real online timeout (zero fake bots!)
    LaunchedEffect(phase) {
        if (phase == OnlineMatchmakingPhase.SEARCHING) {
            elapsedSec = 0
            while (phase == OnlineMatchmakingPhase.SEARCHING && elapsedSec < 30) {
                delay(1000)
                elapsedSec++
            }
            if (phase == OnlineMatchmakingPhase.SEARCHING) {
                onCancelQueue(game.id, true)
                phase = OnlineMatchmakingPhase.TIMED_OUT
            }
        }
    }

    // Observe match_sessions/{matchId} readiness and auto-launch once both players confirm Ready -> ACTIVE
    LaunchedEffect(activeSession?.status, activeSession?.hostUsername, activeSession?.guestUsername, phase) {
        val sess = activeSession ?: return@LaunchedEffect
        val oppLabel = if (isHost) sess.guestUsername else sess.hostUsername
        if (oppLabel.isNotBlank()) opponentName = oppLabel
        val oppId = if (isHost) sess.guestUid else sess.hostUid
        if (oppId.isNotBlank()) {
            opponentUid = oppId
            state.allPlayers.firstOrNull { it.id == oppId }?.let { oppPlayer ->
                opponentRating = oppPlayer.eloRating
            }
        }

        if (phase == OnlineMatchmakingPhase.PREPARING) {
            when (sess.status) {
                "ACTIVE" -> {
                    onStartMatch(
                        MatchSetup(
                            gameId = game.id,
                            mode = GameMode.entries.firstOrNull { it.name == sess.mode } ?: selectedMode,
                            playStyle = PlayStyle.entries.firstOrNull { it.name == sess.playStyle } ?: selectedStyle,
                            matchmakingKind = selectedKind,
                            bot = null,
                            equalEquipmentMode = equalEquipmentMode,
                            matchSessionId = sess.id.ifBlank { activeMatchId },
                            opponentUid = opponentUid,
                            opponentName = opponentName,
                            opponentRating = opponentRating,
                            isHost = isHost
                        )
                    )
                }
                "CANCELLED" -> {
                    activeMatchId = null
                    errorMsg = if (isAr) "ألغى الخصم المواجهة قبل البدء." else "Opponent cancelled before start."
                    phase = OnlineMatchmakingPhase.IDLE
                }
            }
        }
    }

    fun startSearchOrPractice() {
        errorMsg = null
        if (selectedKind == MatchmakingKind.PRACTICE_MATCH) {
            onStartMatch(
                MatchSetup(
                    gameId = game.id,
                    mode = GameMode.PRACTICE,
                    playStyle = selectedStyle,
                    matchmakingKind = MatchmakingKind.PRACTICE_MATCH,
                    bot = null,
                    equalEquipmentMode = equalEquipmentMode
                )
            )
            return
        }
        if (myUid.isBlank() || myUsername.isBlank()) {
            errorMsg = if (isAr) "يرجى إتمام التسجيل عبر Google أولاً." else "Please sign in with Google and complete your profile first."
            return
        }
        if (myLevel < game.minLevelRequired) {
            errorMsg = if (isAr) "يتطلب المستوى ${game.minLevelRequired} للعب هذه اللعبة." else "Requires Level ${game.minLevelRequired}."
            return
        }
        if (effectiveEntryFee > 0 && myAvailableSyp < effectiveEntryFee) {
            errorMsg = if (isAr) "رصيدك المتاح غير كافٍ (${SypCurrencyFormatter.formatSyp(myAvailableSyp, lang)})." else "Insufficient SYP balance (${SypCurrencyFormatter.formatSyp(myAvailableSyp, lang)})."
            return
        }

        submitting = true
        onJoinQueue(game, selectedMode, selectedStyle) { res ->
            submitting = false
            res.onSuccess { outcome ->
                when (outcome) {
                    is JoinQueueOutcome.Searching -> {
                        phase = OnlineMatchmakingPhase.SEARCHING
                    }
                    is JoinQueueOutcome.Matched -> {
                        activeMatchId = outcome.matchSessionId
                        isHost = outcome.isHost
                        opponentUid = outcome.opponentUid
                        opponentName = outcome.opponentUsername
                        opponentRating = outcome.opponentRating
                        phase = OnlineMatchmakingPhase.PREPARING
                    }
                }
            }.onFailure { err ->
                errorMsg = err.localizedMessage ?: "Matchmaking error"
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (phase == OnlineMatchmakingPhase.SEARCHING) onCancelQueue(game.id, false)
            if (phase == OnlineMatchmakingPhase.PREPARING) activeMatchId?.let(onCancelPreparingMatch)
            onDismiss()
        }
    ) {
        GlassCard(
            accentColor = colors.purple,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .testTag("real_matchmaking_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.matchmakingTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatusBadge(
                        text = if (selectedKind == MatchmakingKind.PRACTICE_MATCH)
                            (if (isAr) "تدريب" else "SOLO")
                        else
                            (if (isAr) "مباشر 1V1" else "ONLINE PVP"),
                        color = if (selectedKind == MatchmakingKind.PRACTICE_MATCH) colors.cyan else colors.win
                    )
                }

                Text(
                    text = if (isAr) game.titleAr else game.titleEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.blue
                )

                when (phase) {
                    OnlineMatchmakingPhase.IDLE -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val kinds = listOf(
                                MatchmakingKind.RANKED_MATCH to s.rankedMatch,
                                MatchmakingKind.QUICK_MATCH to s.quickMatch,
                                MatchmakingKind.PRACTICE_MATCH to s.practiceMatch
                            )
                            items(kinds) { (kind, label) ->
                                FilterChip(
                                    selected = selectedKind == kind,
                                    onClick = {
                                        selectedKind = kind
                                        errorMsg = null
                                        selectedMode = if (kind == MatchmakingKind.PRACTICE_MATCH) {
                                            GameMode.PRACTICE
                                        } else if (game.supportsRanked) {
                                            GameMode.RANKED
                                        } else {
                                            GameMode.PRACTICE
                                        }
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("mm_kind_${kind.name}")
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (game.supportsRealTime) {
                                FilterChip(
                                    selected = selectedStyle == PlayStyle.REAL_TIME,
                                    onClick = { selectedStyle = PlayStyle.REAL_TIME },
                                    label = { Text(s.styleRealTime) }
                                )
                            }
                            if (game.supportsTurnBased) {
                                FilterChip(
                                    selected = selectedStyle == PlayStyle.TURN_BASED,
                                    onClick = { selectedStyle = PlayStyle.TURN_BASED },
                                    label = { Text(s.styleTurnBased) }
                                )
                            }
                        }

                        if (game.id != GameId.BRAIN_DUEL) {
                            Surface(
                                onClick = { equalEquipmentMode = !equalEquipmentMode },
                                color = if (equalEquipmentMode) colors.win.copy(alpha = 0.14f) else colors.surfaceBg,
                                border = BorderStroke(1.dp, if (equalEquipmentMode) colors.win else colors.glassBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("equal_equipment_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isAr) "وضع المنافسة العادلة (معدات متكافئة)" else "Equal-Equipment Fair Mode",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(checked = equalEquipmentMode, onCheckedChange = { equalEquipmentMode = it })
                                }
                            }
                        }

                        // Entry fee & 25%/75% Economy Summary
                        Surface(
                            color = colors.surfaceBg,
                            border = BorderStroke(1.dp, colors.subtleDivider),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isAr)
                                        "رسوم الدخول: ${SypCurrencyFormatter.formatSyp(effectiveEntryFee, lang)} • المستوى المطلوب: ${game.minLevelRequired}"
                                    else
                                        "Entry Fee: ${SypCurrencyFormatter.formatSyp(effectiveEntryFee, lang)} • Min Level: ${game.minLevelRequired}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                                if (effectiveEntryFee > 0) {
                                    Text(
                                        text = if (isAr)
                                            "مجموع الجائزة: ${SypCurrencyFormatter.formatSyp(payoutPreview.totalPool, lang)} • للفائز (75%): ${SypCurrencyFormatter.formatSyp(payoutPreview.winnerReward, lang)} • عمولة المنصة (25%): ${SypCurrencyFormatter.formatSyp(payoutPreview.platformCommission, lang)}"
                                        else
                                            "Pool: ${SypCurrencyFormatter.formatSyp(payoutPreview.totalPool, lang)} • Winner (75%): ${SypCurrencyFormatter.formatSyp(payoutPreview.winnerReward, lang)} • Platform (25%): ${SypCurrencyFormatter.formatSyp(payoutPreview.platformCommission, lang)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                } else {
                                    Text(
                                        text = if (isAr)
                                            "دخول مجاني للتدريب الفردي وصقل المهارات"
                                        else
                                            "Free Solo Practice arena to sharpen your skills",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = colors.alert)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(s.cancel)
                            }
                            NeonGradientButton(
                                text = when {
                                    submitting -> if (isAr) "جارٍ الاتصال..." else "Connecting..."
                                    selectedKind == MatchmakingKind.PRACTICE_MATCH -> if (isAr) "بدء التدريب" else "Start Practice"
                                    else -> if (isAr) "ابحث عن منافس" else "Find Opponent"
                                },
                                icon = if (selectedKind == MatchmakingKind.PRACTICE_MATCH) Icons.Default.PlayArrow else Icons.Default.Search,
                                enabled = !submitting,
                                onClick = ::startSearchOrPractice,
                                modifier = Modifier.weight(1.4f),
                                testTag = "mm_start_btn"
                            )
                        }
                    }

                    OnlineMatchmakingPhase.SEARCHING -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = if (isAr) "جارٍ البحث عن لاعب حقيقي متصل... (${elapsedSec}s / 30s)"
                                else "Searching for a real online opponent... (${elapsedSec}s / 30s)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (isAr) "لا يتم استخدام لاعبين وهميين في المواجهات الرسمية."
                                else "No fake bots — waiting for another live player in the queue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = {
                                    onCancelQueue(game.id, false)
                                    phase = OnlineMatchmakingPhase.IDLE
                                },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(s.cancel)
                            }
                        }
                    }

                    OnlineMatchmakingPhase.TIMED_OUT -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = colors.gold, modifier = Modifier.size(36.dp))
                            Text(
                                text = if (isAr) "لم يتوفر خصم متصل خلال 30 ثانية." else "No live opponent found within 30 seconds.",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { phase = OnlineMatchmakingPhase.IDLE },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(s.back)
                                }
                                NeonGradientButton(
                                    text = if (isAr) "إعادة البحث" else "Retry Search",
                                    icon = Icons.Default.Refresh,
                                    onClick = {
                                        phase = OnlineMatchmakingPhase.IDLE
                                        startSearchOrPractice()
                                    },
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }

                    OnlineMatchmakingPhase.PREPARING -> {
                        val sess = activeSession
                        val myReady = if (isHost) (sess?.hostReady == true) else (sess?.guestReady == true)
                        val oppReady = if (isHost) (sess?.guestReady == true) else (sess?.hostReady == true)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusBadge(
                                text = if (isAr) "تم العثور على منافس!" else "OPPONENT FOUND!",
                                color = colors.win
                            )
                            Surface(
                                color = colors.surfaceBg,
                                border = BorderStroke(1.dp, colors.purple.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(myUsername.ifBlank { if (isAr) "أنت" else "You" }, style = MaterialTheme.typography.titleSmall, color = colors.cyan)
                                        Text(
                                            text = if (myReady) (if (isAr) "جاهز ✓" else "READY ✓") else (if (isAr) "في الانتظار" else "WAITING"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (myReady) colors.win else colors.gold
                                        )
                                    }
                                    Text("VS", style = MaterialTheme.typography.titleMedium, color = colors.purple, fontWeight = FontWeight.ExtraBold)
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(opponentName ?: (if (isAr) "الخصم" else "Opponent"), style = MaterialTheme.typography.titleSmall, color = colors.alert)
                                        Text(
                                            text = if (oppReady) (if (isAr) "جاهز ✓" else "READY ✓") else (if (isAr) "في الانتظار" else "WAITING"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (oppReady) colors.win else colors.gold
                                        )
                                    }
                                }
                            }
                            if (effectiveEntryFee > 0) {
                                Text(
                                    text = if (isAr)
                                        "مكافأة الفائز (75%): ${SypCurrencyFormatter.formatSyp(payoutPreview.winnerReward, lang)} • رسوم المنصة (25%): ${SypCurrencyFormatter.formatSyp(payoutPreview.platformCommission, lang)}"
                                    else
                                        "Winner Pool (75%): ${SypCurrencyFormatter.formatSyp(payoutPreview.winnerReward, lang)} • Platform Fee (25%): ${SypCurrencyFormatter.formatSyp(payoutPreview.platformCommission, lang)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        activeMatchId?.let(onCancelPreparingMatch)
                                        activeMatchId = null
                                        phase = OnlineMatchmakingPhase.IDLE
                                    },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(s.cancel)
                                }
                                NeonGradientButton(
                                    text = if (myReady) (if (isAr) "بانتظار الخصم..." else "Waiting for Opponent...")
                                    else (if (isAr) "أنا جاهز للبدء" else "I'm Ready"),
                                    icon = Icons.Default.Check,
                                    enabled = !myReady && !activeMatchId.isNullOrBlank(),
                                    onClick = { activeMatchId?.let { onSetMatchReady(it, isHost) } },
                                    modifier = Modifier.weight(1.4f),
                                    testTag = "mm_ready_btn"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginArenaBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = OneVOneTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_login_arena_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    if (colors.isDark) {
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianGraphite.copy(alpha = 0.22f),
                                ObsidianGraphite.copy(alpha = 0.46f),
                                ObsidianGraphite.copy(alpha = 0.58f),
                                ObsidianGraphite.copy(alpha = 0.64f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.canvasBg.copy(alpha = 0.78f),
                                colors.canvasBg.copy(alpha = 0.86f)
                            )
                        )
                    }
                )
        )
        content()
    }
}
