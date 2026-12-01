package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.i18n.AppLanguage
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

enum class AuthFailureKind {
    USER_CANCELLED,
    CREDENTIAL_CANCELLED_BY_PROVIDER,
    DEVELOPER_CONFIG_ERROR,
    CONFIGURATION_MISSING,
    NO_CREDENTIAL,
    INTERRUPTED,
    PROVIDER_UNAVAILABLE,
    TOKEN_PARSING_FAILED,
    FIREBASE_AUTH_ERROR,
    NETWORK_ERROR,
    RATE_LIMITED_OR_BLOCKED,
    ACTIVITY_UNAVAILABLE,
    UNEXPECTED_ERROR
}

data class AuthFailure(
    val kind: AuthFailureKind,
    val errorCode: String? = null,
    val providerType: String? = null,
    val diagnosticSummary: String? = null
)

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object ProductionAuthManager {
    private const val TAG = "Auth"

    @Volatile
    private var activeAutoSignInJob: Job? = null

    @Volatile
    private var activeManualSignInJob: Job? = null

    fun currentUserOrNull(): FirebaseUser? = try {
        Firebase.auth.currentUser
    } catch (_: Throwable) {
        null
    }

    fun authStateFlow(auth: FirebaseAuth = Firebase.auth): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    internal fun validateWebClientId(rawClientId: String?): String? {
        val trimmed = rawClientId?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        if (!trimmed.endsWith(".apps.googleusercontent.com")) return null
        val lower = trimmed.lowercase()
        if (lower.contains("your_") || lower.contains("placeholder") || lower.contains("remixed")) {
            return null
        }
        return trimmed
    }

    internal fun sanitizeDiagnosticText(raw: CharSequence?): String {
        val text = raw?.toString()?.trim().orEmpty()
        if (text.isBlank()) return ""
        val withoutJwt = text.replace(Regex("eyJ[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+(?:\\.[A-Za-z0-9_\\-]+)?"), "[redacted-token]")
        val withoutEmail = withoutJwt.replace(Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}"), "[redacted-email]")
        return withoutEmail.take(180)
    }

    internal fun classifyException(throwable: Throwable): AuthFailure {
        return when (throwable) {
            is GetCredentialCancellationException -> {
                val raw = sanitizeDiagnosticText(throwable.errorMessage ?: throwable.message)
                classifyCancellationMessage(
                    rawMessage = raw,
                    providerType = throwable.type
                )
            }
            is GetCredentialInterruptedException -> AuthFailure(
                kind = AuthFailureKind.INTERRUPTED,
                providerType = throwable.type,
                diagnosticSummary = sanitizeDiagnosticText(throwable.errorMessage ?: throwable.message).ifBlank { "interrupted" }
            )
            is NoCredentialException -> {
                val raw = sanitizeDiagnosticText(throwable.errorMessage ?: throwable.message)
                val lower = raw.lowercase()
                when {
                    isDeveloperConfigSignal(lower) -> AuthFailure(
                        kind = AuthFailureKind.DEVELOPER_CONFIG_ERROR,
                        errorCode = extractNumericCode(lower),
                        providerType = throwable.type,
                        diagnosticSummary = raw
                    )
                    isRateLimitSignal(lower) -> AuthFailure(
                        kind = AuthFailureKind.RATE_LIMITED_OR_BLOCKED,
                        errorCode = extractNumericCode(lower),
                        providerType = throwable.type,
                        diagnosticSummary = raw
                    )
                    isNetworkSignal(lower) -> AuthFailure(
                        kind = AuthFailureKind.NETWORK_ERROR,
                        errorCode = extractNumericCode(lower),
                        providerType = throwable.type,
                        diagnosticSummary = raw
                    )
                    else -> AuthFailure(
                        kind = AuthFailureKind.NO_CREDENTIAL,
                        errorCode = extractNumericCode(lower),
                        providerType = throwable.type,
                        diagnosticSummary = raw.ifBlank { "no_credential" }
                    )
                }
            }
            is GetCredentialProviderConfigurationException,
            is GetCredentialUnsupportedException -> AuthFailure(
                kind = AuthFailureKind.PROVIDER_UNAVAILABLE,
                providerType = (throwable as? GetCredentialException)?.type,
                diagnosticSummary = sanitizeDiagnosticText((throwable as? GetCredentialException)?.errorMessage ?: throwable.message)
            )
            is GetCredentialCustomException,
            is GetCredentialUnknownException,
            is GetCredentialException -> {
                val ge = throwable as GetCredentialException
                val raw = sanitizeDiagnosticText(ge.errorMessage ?: ge.message)
                val lower = raw.lowercase()
                when {
                    isDeveloperConfigSignal(lower) -> AuthFailure(
                        kind = AuthFailureKind.DEVELOPER_CONFIG_ERROR,
                        errorCode = extractNumericCode(lower),
                        providerType = ge.type,
                        diagnosticSummary = raw
                    )
                    isRateLimitSignal(lower) -> AuthFailure(
                        kind = AuthFailureKind.RATE_LIMITED_OR_BLOCKED,
                        errorCode = extractNumericCode(lower),
                        providerType = ge.type,
                        diagnosticSummary = raw
                    )
                    isNetworkSignal(lower) -> AuthFailure(
                        kind = AuthFailureKind.NETWORK_ERROR,
                        errorCode = extractNumericCode(lower),
                        providerType = ge.type,
                        diagnosticSummary = raw
                    )
                    else -> AuthFailure(
                        kind = AuthFailureKind.CREDENTIAL_CANCELLED_BY_PROVIDER,
                        errorCode = extractNumericCode(lower),
                        providerType = ge.type,
                        diagnosticSummary = raw.ifBlank { ge::class.java.simpleName }
                    )
                }
            }
            is GoogleIdTokenParsingException -> AuthFailure(
                kind = AuthFailureKind.TOKEN_PARSING_FAILED,
                diagnosticSummary = sanitizeDiagnosticText(throwable.message).ifBlank { "GoogleIdTokenParsingException" }
            )
            is FirebaseNetworkException -> AuthFailure(
                kind = AuthFailureKind.NETWORK_ERROR,
                diagnosticSummary = sanitizeDiagnosticText(throwable.message).ifBlank { "FirebaseNetworkException" }
            )
            is FirebaseTooManyRequestsException -> AuthFailure(
                kind = AuthFailureKind.RATE_LIMITED_OR_BLOCKED,
                diagnosticSummary = sanitizeDiagnosticText(throwable.message).ifBlank { "FirebaseTooManyRequestsException" }
            )
            is FirebaseAuthException -> {
                val code = throwable.errorCode.ifBlank { "FIREBASE_AUTH_ERROR" }
                if (code == "ERROR_NETWORK_REQUEST_FAILED") {
                    AuthFailure(
                        kind = AuthFailureKind.NETWORK_ERROR,
                        errorCode = code,
                        diagnosticSummary = sanitizeDiagnosticText(throwable.message)
                    )
                } else {
                    AuthFailure(
                        kind = AuthFailureKind.FIREBASE_AUTH_ERROR,
                        errorCode = code,
                        diagnosticSummary = sanitizeDiagnosticText(throwable.message).ifBlank { code }
                    )
                }
            }
            is IOException -> AuthFailure(
                kind = AuthFailureKind.NETWORK_ERROR,
                diagnosticSummary = sanitizeDiagnosticText(throwable.message).ifBlank { "IOException" }
            )
            else -> AuthFailure(
                kind = AuthFailureKind.UNEXPECTED_ERROR,
                diagnosticSummary = sanitizeDiagnosticText(throwable.message).ifBlank { throwable::class.java.simpleName }
            )
        }
    }

    internal fun classifyCancellationMessage(rawMessage: String, providerType: String? = null): AuthFailure {
        val clean = sanitizeDiagnosticText(rawMessage)
        val lower = clean.lowercase()
        return when {
            isDeveloperConfigSignal(lower) -> AuthFailure(
                kind = AuthFailureKind.DEVELOPER_CONFIG_ERROR,
                errorCode = extractNumericCode(lower),
                providerType = providerType,
                diagnosticSummary = clean
            )
            isRateLimitSignal(lower) -> AuthFailure(
                kind = AuthFailureKind.RATE_LIMITED_OR_BLOCKED,
                errorCode = extractNumericCode(lower),
                providerType = providerType,
                diagnosticSummary = clean
            )
            isNetworkSignal(lower) -> AuthFailure(
                kind = AuthFailureKind.NETWORK_ERROR,
                errorCode = extractNumericCode(lower),
                providerType = providerType,
                diagnosticSummary = clean
            )
            lower.contains("reauth") -> AuthFailure(
                kind = AuthFailureKind.NO_CREDENTIAL,
                errorCode = extractNumericCode(lower),
                providerType = providerType,
                diagnosticSummary = clean
            )
            isPureUserDismissal(lower) -> AuthFailure(
                kind = AuthFailureKind.USER_CANCELLED,
                providerType = providerType,
                diagnosticSummary = clean
            )
            else -> AuthFailure(
                kind = AuthFailureKind.CREDENTIAL_CANCELLED_BY_PROVIDER,
                errorCode = extractNumericCode(lower),
                providerType = providerType,
                diagnosticSummary = clean
            )
        }
    }

    internal fun shouldFallbackToGoogleIdOption(throwable: Throwable): Boolean {
        if (throwable is NoCredentialException) return true
        val failure = classifyException(throwable)
        return failure.kind == AuthFailureKind.NO_CREDENTIAL ||
            (failure.kind == AuthFailureKind.CREDENTIAL_CANCELLED_BY_PROVIDER && failure.errorCode == "16")
    }

    internal fun inspectPlayServicesState(context: Context): String {
        return try {
            val info = context.packageManager.getApplicationInfo("com.google.android.gms", 0)
            if (info.enabled) "gms=enabled" else "gms=disabled"
        } catch (_: PackageManager.NameNotFoundException) {
            "gms=missing"
        } catch (_: Throwable) {
            "gms=unknown"
        }
    }

    private fun isDeveloperConfigSignal(lower: String): Boolean {
        return lower.contains("28444") ||
            lower.contains("developer console") ||
            lower.contains("developer_error") ||
            lower.contains("develop_error") ||
            Regex("(^|\\D)10:(\\s|$)").containsMatchIn(lower) ||
            lower.contains("sha-1") ||
            lower.contains("sha1") ||
            lower.contains("fingerprint") ||
            lower.contains("oauth") ||
            lower.contains("invalid_client") ||
            lower.contains("server_client_id") ||
            lower.contains("default_web_client_id") ||
            lower.contains("not registered") ||
            lower.contains("unregistered")
    }

    private fun isRateLimitSignal(lower: String): Boolean {
        return lower.contains("28436") ||
            lower.contains("28443") ||
            lower.contains("too many") ||
            lower.contains("cooldown") ||
            lower.contains("exponential") ||
            lower.contains("throttl") ||
            lower.contains("blocked")
    }

    private fun isNetworkSignal(lower: String): Boolean {
        return lower.contains("network") ||
            lower.contains("timeout") ||
            lower.contains("timed out") ||
            lower.contains("offline") ||
            lower.contains("unable to resolve") ||
            Regex("(^|\\D)7:(\\s|$)").containsMatchIn(lower)
    }

    private fun isPureUserDismissal(lower: String): Boolean {
        if (lower.isBlank()) return true
        val hasGmsErrorCode = Regex("\\[\\d{4,5}]|(^|\\s)(8|10|16|17):").containsMatchIn(lower)
        if (hasGmsErrorCode) return false
        return lower.contains("activity is cancelled by the user") ||
            lower.contains("activity is canceled by the user") ||
            lower.contains("cancelled by the user") ||
            lower.contains("canceled by the user") ||
            lower.contains("cancelled by user") ||
            lower.contains("canceled by user") ||
            lower.contains("user cancelled") ||
            lower.contains("user canceled") ||
            lower == "cancelled" ||
            lower == "canceled"
    }

    private fun extractNumericCode(lower: String): String? {
        val bracketMatch = Regex("\\[(\\d{4,5})]").find(lower)?.groupValues?.getOrNull(1)
        if (bracketMatch != null) return bracketMatch
        val statusMatch = Regex("(?:^|\\s)(\\d{1,2}):").find(lower)?.groupValues?.getOrNull(1)
        return statusMatch
    }

    internal fun formatFailureMessage(failure: AuthFailure, language: AppLanguage): String {
        val isAr = language == AppLanguage.AR
        val codeSuffix = failure.errorCode?.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
        return when (failure.kind) {
            AuthFailureKind.USER_CANCELLED -> if (isAr) {
                "تم إلغاء عملية تسجيل الدخول. اضغط للمحاولة مرة أخرى."
            } else {
                "Sign-in cancelled. Tap to try again."
            }

            AuthFailureKind.DEVELOPER_CONFIG_ERROR -> if (isAr) {
                "فشل التحقق من تطبيق Google Play Services بسبب إعدادات SHA-1 / OAuth في Firebase Console$codeSuffix. تأكد من إضافة بصمة شهادة التوقيع لنسخة APK الحالية إلى مشروع Firebase."
            } else {
                "Google Play Services rejected sign-in due to OAuth / SHA-1 mismatch$codeSuffix. Register this build's signing SHA-1/SHA-256 fingerprint in Firebase Console."
            }

            AuthFailureKind.CONFIGURATION_MISSING -> if (isAr) {
                "إعدادات تسجيل الدخول عبر Google غير مكتملة (default_web_client_id مفقود أو غير صالح)."
            } else {
                "Google Sign-In configuration is missing or invalid (default_web_client_id)."
            }

            AuthFailureKind.NO_CREDENTIAL -> {
                val detail = failure.diagnosticSummary
                    ?.takeIf { it.isNotBlank() && it != "no_credential" }
                    ?.let { " ($it)" }
                    .orEmpty()
                if (isAr) {
                    "لا يوجد حساب Google جاهز للمصادقة على هذا الجهاز، أو يحتاج الحساب إلى إعادة تسجيل الدخول في خدمات Google Play$codeSuffix$detail."
                } else {
                    "No eligible Google account is available on this device, or the account requires reauthentication in Google Play Services$codeSuffix$detail."
                }
            }

            AuthFailureKind.INTERRUPTED -> if (isAr) {
                "توقفت نافذة تسجيل الدخول مؤقتاً. يرجى المحاولة مرة أخرى."
            } else {
                "Google Sign-In was interrupted temporarily. Please try again."
            }

            AuthFailureKind.PROVIDER_UNAVAILABLE -> if (isAr) {
                "خدمة Credential Manager أو خدمات Google Play غير متاحة أو تحتاج إلى تحديث على هذا الجهاز."
            } else {
                "Credential Manager or Google Play Services is unavailable or needs an update on this device."
            }

            AuthFailureKind.TOKEN_PARSING_FAILED -> if (isAr) {
                "تعذّرت قراءة رمز التحقق من Google (ID Token). تحقق من تحديث خدمات Google Play وإعداد OAuth."
            } else {
                "Failed to parse the Google ID token. Update Google Play Services and verify OAuth Web Client configuration."
            }

            AuthFailureKind.NETWORK_ERROR -> if (isAr) {
                "تعذّر الاتصال بخوادم المصادقة. تحقق من اتصال الإنترنت وحاول مرة أخرى."
            } else {
                "Network error contacting authentication servers. Check your internet connection and retry."
            }

            AuthFailureKind.RATE_LIMITED_OR_BLOCKED -> if (isAr) {
                "تم تقييد محاولات تسجيل الدخول مؤقتاً بواسطة Google أو Firebase$codeSuffix. انتظر قليلاً ثم حاول مجدداً."
            } else {
                "Sign-in requests were temporarily rate-limited or blocked$codeSuffix. Please wait a moment and try again."
            }

            AuthFailureKind.FIREBASE_AUTH_ERROR -> {
                val code = failure.errorCode.orEmpty()
                when (code) {
                    "ERROR_OPERATION_NOT_ALLOWED" -> if (isAr) {
                        "مزوّد تسجيل الدخول عبر Google غير مفعّل في Firebase Authentication [$code]."
                    } else {
                        "Google Sign-In provider is not enabled in Firebase Authentication [$code]."
                    }
                    "ERROR_USER_DISABLED" -> if (isAr) {
                        "تم تعطيل هذا الحساب في نظام المصادقة [$code]."
                    } else {
                        "This user account has been disabled in Firebase Auth [$code]."
                    }
                    "ERROR_INVALID_CREDENTIAL" -> if (isAr) {
                        "رفض Firebase Auth رمز Google ID Token [$code]. تحقق من تطابق OAuth Web Client ID في Firebase Console."
                    } else {
                        "Firebase Auth rejected the Google ID token [$code]. Verify OAuth Web Client ID configuration in Firebase Console."
                    }
                    "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> if (isAr) {
                        "يوجد حساب مرتبط بنفس البريد الإلكتروني بطريقة تسجيل دخول مختلفة [$code]."
                    } else {
                        "An account already exists with this email using a different sign-in provider [$code]."
                    }
                    else -> if (isAr) {
                        "فشلت مصادقة Firebase Auth [${code.ifBlank { "UNKNOWN" }}]."
                    } else {
                        "Firebase authentication failed [${code.ifBlank { "UNKNOWN" }}]."
                    }
                }
            }

            AuthFailureKind.CREDENTIAL_CANCELLED_BY_PROVIDER -> {
                val detail = failure.diagnosticSummary?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                if (isAr) {
                    "أنهت خدمات Google Play عملية المصادقة قبل إصدار الرمز$codeSuffix$detail."
                } else {
                    "Google Play Services terminated sign-in before issuing a token$codeSuffix$detail."
                }
            }

            AuthFailureKind.ACTIVITY_UNAVAILABLE -> if (isAr) {
                "الشاشة غير جاهزة لعرض نافذة Google حالياً. حاول مرة أخرى."
            } else {
                "Screen is not ready to present the Google sign-in prompt. Please try again."
            }

            AuthFailureKind.UNEXPECTED_ERROR -> {
                val detail = failure.diagnosticSummary?.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
                if (isAr) {
                    "تعذّر إكمال تسجيل الدخول عبر Google$detail"
                } else {
                    "Google Sign-In failed$detail"
                }
            }
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        if (currentUserOrNull() != null) {
            Log.i(TAG, "Stage=AUTO_SIGNIN_SKIPPED reason=existing_firebase_session")
            onAuthSuccess()
            return
        }
        val rawClientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w(TAG, "Stage=AUTO_SIGNIN_CONFIG_MISSING error=${e::class.java.simpleName}")
            onUnauthenticated()
            return
        }
        val clientId = validateWebClientId(rawClientId)
        if (clientId == null) {
            Log.w(TAG, "Stage=AUTO_SIGNIN_CONFIG_INVALID hasWebClientId=false")
            onUnauthenticated()
            return
        }
        val activity = context.findActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            Log.w(TAG, "Stage=AUTO_SIGNIN_SKIPPED reason=activity_unavailable")
            onUnauthenticated()
            return
        }
        val credentialManager = CredentialManager.create(activity.applicationContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        activeAutoSignInJob?.cancel()
        val job = scope.launch {
            Log.i(TAG, "Stage=AUTO_SIGNIN_START package=${context.packageName} webClientSuffix=${clientId.takeLast(12)}")
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                Log.i(TAG, "Stage=AUTO_SIGNIN_CREDENTIAL_RECEIVED credClass=${cred::class.java.simpleName} credType=${cred.type}")
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    if (token.isBlank()) {
                        Log.w(TAG, "Stage=AUTO_SIGNIN_TOKEN_EMPTY")
                        onUnauthenticated()
                        return@launch
                    }
                    Log.i(TAG, "Stage=AUTO_SIGNIN_FIREBASE_EXCHANGE_START tokenLength=${token.length}")
                    val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val signedIn = authResult.user != null && Firebase.auth.currentUser != null
                    Log.i(TAG, "Stage=AUTO_SIGNIN_FIREBASE_EXCHANGE_DONE signedIn=$signedIn")
                    if (signedIn) onAuthSuccess() else onUnauthenticated()
                } else {
                    Log.w(TAG, "Stage=AUTO_SIGNIN_UNEXPECTED_CREDENTIAL credType=${cred.type}")
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                Log.i(TAG, "Stage=AUTO_SIGNIN_COROUTINE_CANCELLED")
                throw e
            } catch (e: GetCredentialException) {
                Log.d(TAG, "Stage=AUTO_SIGNIN_SKIPPED exception=${e::class.java.simpleName} type=${e.type}")
                onUnauthenticated()
            } catch (e: Exception) {
                Log.w(TAG, "Stage=AUTO_SIGNIN_FAILED exception=${e::class.java.simpleName}")
                onUnauthenticated()
            }
        }
        activeAutoSignInJob = job
    }

    fun onGoogleSignInClicked(
        context: Context,
        scope: CoroutineScope,
        language: AppLanguage = AppLanguage.EN,
        onAuthSuccess: () -> Unit,
        onAuthCancelled: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        if (activeManualSignInJob?.isActive == true) {
            Log.w(TAG, "Stage=MANUAL_SIGNIN_IGNORED reason=already_in_progress")
            return
        }
        val pendingAutoSignInJob = activeAutoSignInJob
        activeAutoSignInJob = null

        val rawClientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "Stage=CONFIG_CHECK_FAILED resource=default_web_client_id exception=${e::class.java.simpleName}")
            onAuthError(formatFailureMessage(AuthFailure(AuthFailureKind.CONFIGURATION_MISSING), language))
            return
        }
        val clientId = validateWebClientId(rawClientId)
        if (clientId == null) {
            Log.e(TAG, "Stage=CONFIG_CHECK_INVALID resource=default_web_client_id")
            onAuthError(formatFailureMessage(AuthFailure(AuthFailureKind.CONFIGURATION_MISSING), language))
            return
        }

        val activity = context.findActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            Log.e(TAG, "Stage=ACTIVITY_CHECK_FAILED hasActivity=${activity != null} finishing=${activity?.isFinishing} destroyed=${activity?.isDestroyed}")
            onAuthError(formatFailureMessage(AuthFailure(AuthFailureKind.ACTIVITY_UNAVAILABLE), language))
            return
        }

        val credentialManager = CredentialManager.create(activity.applicationContext)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        lateinit var launchedJob: Job
        launchedJob = scope.launch {
            pendingAutoSignInJob?.cancelAndJoin()
            Log.i(
                TAG,
                "Stage=ACCOUNT_SELECTOR_LAUNCH package=${context.packageName} webClientSuffix=${clientId.takeLast(12)}"
            )
            try {
                val response = try {
                    credentialManager.getCredential(activity, request)
                } catch (e: CancellationException) {
                    throw e
                } catch (primaryError: Throwable) {
                    if (shouldFallbackToGoogleIdOption(primaryError)) {
                        val primaryFailure = classifyException(primaryError)
                        Log.w(
                            TAG,
                            "Stage=SIWG_FALLBACK_TO_GOOGLE_ID reason=${primaryFailure.kind} code=${primaryFailure.errorCode} summary=${primaryFailure.diagnosticSummary}"
                        )
                        val fallbackOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(clientId)
                            .setAutoSelectEnabled(false)
                            .build()
                        val fallbackRequest = GetCredentialRequest.Builder()
                            .addCredentialOption(fallbackOption)
                            .build()
                        credentialManager.getCredential(activity, fallbackRequest)
                    } else {
                        throw primaryError
                    }
                }
                val cred = response.credential
                Log.i(
                    TAG,
                    "Stage=CREDENTIAL_RETRIEVED credClass=${cred::class.java.simpleName} credType=${cred.type}"
                )

                if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    Log.e(TAG, "Stage=CREDENTIAL_TYPE_MISMATCH credType=${cred.type}")
                    onAuthError(
                        formatFailureMessage(
                            AuthFailure(
                                kind = AuthFailureKind.UNEXPECTED_ERROR,
                                diagnosticSummary = "Unexpected credential type: ${cred.type}"
                            ),
                            language
                        )
                    )
                    return@launch
                }

                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(cred.data)
                val idToken = googleIdTokenCredential.idToken
                if (idToken.isBlank()) {
                    Log.e(TAG, "Stage=ID_TOKEN_EMPTY")
                    onAuthError(formatFailureMessage(AuthFailure(AuthFailureKind.TOKEN_PARSING_FAILED), language))
                    return@launch
                }
                Log.i(TAG, "Stage=ID_TOKEN_PARSED tokenPresent=true tokenLength=${idToken.length}")

                Log.i(TAG, "Stage=FIREBASE_SIGN_IN_START")
                val authResult = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(idToken, null)
                ).await()
                val signedInUser = authResult.user ?: Firebase.auth.currentUser
                Log.i(
                    TAG,
                    "Stage=FIREBASE_SIGN_IN_SUCCESS hasUser=${signedInUser != null} isNewUser=${authResult.additionalUserInfo?.isNewUser}"
                )
                if (signedInUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError(
                        formatFailureMessage(
                            AuthFailure(
                                kind = AuthFailureKind.FIREBASE_AUTH_ERROR,
                                errorCode = "NULL_FIREBASE_USER"
                            ),
                            language
                        )
                    )
                }
            } catch (e: CancellationException) {
                Log.i(TAG, "Stage=COROUTINE_CANCELLED")
                throw e
            } catch (e: Throwable) {
                val baseFailure = classifyException(e)
                val failure = if (baseFailure.kind == AuthFailureKind.NO_CREDENTIAL) {
                    val gmsState = inspectPlayServicesState(context)
                    val combinedSummary = listOfNotNull(
                        baseFailure.diagnosticSummary?.takeIf { it.isNotBlank() && it != "no_credential" },
                        gmsState.takeIf { it != "gms=enabled" }
                    ).joinToString("; ").ifBlank { baseFailure.diagnosticSummary }
                    baseFailure.copy(diagnosticSummary = combinedSummary)
                } else {
                    baseFailure
                }
                Log.w(
                    TAG,
                    "Stage=AUTH_FAILED kind=${failure.kind} exClass=${e::class.java.simpleName} type=${failure.providerType} code=${failure.errorCode} summary=${failure.diagnosticSummary} package=${context.packageName}",
                    e
                )
                if (failure.kind == AuthFailureKind.USER_CANCELLED) {
                    onAuthCancelled()
                } else {
                    onAuthError(formatFailureMessage(failure, language))
                }
            } finally {
                if (activeManualSignInJob === launchedJob) {
                    activeManualSignInJob = null
                }
            }
        }
        activeManualSignInJob = launchedJob
    }

    fun signOut(
        context: Context,
        scope: CoroutineScope,
        beforeFirebaseSignOut: suspend () -> Unit = {},
        onSignOutComplete: () -> Unit = {}
    ) {
        activeAutoSignInJob?.cancel()
        activeAutoSignInJob = null
        activeManualSignInJob?.cancel()
        activeManualSignInJob = null

        val credentialManager = CredentialManager.create(context.applicationContext)
        scope.launch {
            withContext(NonCancellable) {
                Log.i(TAG, "Stage=SIGN_OUT_START")
                try {
                    beforeFirebaseSignOut()
                } catch (e: Exception) {
                    Log.w(TAG, "Stage=SIGN_OUT_PRE_CLEANUP_WARN exception=${e::class.java.simpleName}")
                }
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    Log.i(TAG, "Stage=CREDENTIAL_STATE_CLEARED")
                } catch (e: Exception) {
                    Log.w(TAG, "Stage=CREDENTIAL_STATE_CLEAR_WARN exception=${e::class.java.simpleName}")
                } finally {
                    Firebase.auth.signOut()
                    Log.i(TAG, "Stage=SIGN_OUT_COMPLETE")
                    onSignOutComplete()
                }
            }
        }
    }
}
