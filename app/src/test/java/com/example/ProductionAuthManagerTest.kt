package com.example

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.remote.AuthFailureKind
import com.example.data.remote.ProductionAuthManager
import com.example.i18n.AppLanguage
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionAuthManagerTest {

    @Test
    fun `validateWebClientId accepts real OAuth web client id and rejects blank or placeholders`() {
        val valid = ProductionAuthManager.validateWebClientId(
            " 483534031213-5ck72hn08ag6nc7nveias9pjobasd1kt.apps.googleusercontent.com "
        )
        assertEquals(
            "483534031213-5ck72hn08ag6nc7nveias9pjobasd1kt.apps.googleusercontent.com",
            valid
        )
        assertNull(ProductionAuthManager.validateWebClientId(""))
        assertNull(ProductionAuthManager.validateWebClientId("   "))
        assertNull(ProductionAuthManager.validateWebClientId("YOUR_WEB_CLIENT_ID.apps.googleusercontent.com"))
        assertNull(ProductionAuthManager.validateWebClientId("not-a-valid-client-id"))
    }

    @Test
    fun `pure user GetCredentialCancellationException classifies as USER_CANCELLED`() {
        val ex1 = GetCredentialCancellationException("activity is cancelled by the user.")
        val ex2 = GetCredentialCancellationException(null)

        assertEquals(AuthFailureKind.USER_CANCELLED, ProductionAuthManager.classifyException(ex1).kind)
        assertEquals(AuthFailureKind.USER_CANCELLED, ProductionAuthManager.classifyException(ex2).kind)

        val arMsg = ProductionAuthManager.formatFailureMessage(
            ProductionAuthManager.classifyException(ex1),
            AppLanguage.AR
        )
        assertTrue(arMsg.contains("تم إلغاء عملية تسجيل الدخول"))
    }

    @Test
    fun `GetCredentialCancellationException carrying 28444 or developer error classifies as DEVELOPER_CONFIG_ERROR`() {
        val ex28444 = GetCredentialCancellationException(
            "Caller failed: [28444] Developer console is not set up correctly."
        )
        val res28444 = ProductionAuthManager.classifyException(ex28444)
        assertEquals(AuthFailureKind.DEVELOPER_CONFIG_ERROR, res28444.kind)
        assertEquals("28444", res28444.errorCode)

        val exDev10 = GetCredentialCancellationException("10: DEVELOPER_ERROR")
        val resDev10 = ProductionAuthManager.classifyException(exDev10)
        assertEquals(AuthFailureKind.DEVELOPER_CONFIG_ERROR, resDev10.kind)
        assertEquals("10", resDev10.errorCode)

        val arMsg = ProductionAuthManager.formatFailureMessage(res28444, AppLanguage.AR)
        val enMsg = ProductionAuthManager.formatFailureMessage(res28444, AppLanguage.EN)
        assertFalse(arMsg.contains("تم إلغاء عملية تسجيل الدخول"))
        assertTrue(arMsg.contains("SHA-1"))
        assertTrue(enMsg.contains("SHA-1"))
        assertTrue(enMsg.contains("[28444]"))
    }

    @Test
    fun `GetCredentialCancellationException with provider internal error or reauth does not mask as user cancel`() {
        val ex16 = GetCredentialCancellationException("16: Cannot find a matching credential.")
        val res16 = ProductionAuthManager.classifyException(ex16)
        assertEquals(AuthFailureKind.CREDENTIAL_CANCELLED_BY_PROVIDER, res16.kind)
        assertEquals("16", res16.errorCode)

        val exReauth = GetCredentialCancellationException("Account reauth required")
        assertEquals(AuthFailureKind.NO_CREDENTIAL, ProductionAuthManager.classifyException(exReauth).kind)
    }

    @Test
    fun `credential and firebase exceptions map to distinct diagnostic failure kinds`() {
        assertEquals(
            AuthFailureKind.INTERRUPTED,
            ProductionAuthManager.classifyException(GetCredentialInterruptedException("Interrupted")).kind
        )
        assertEquals(
            AuthFailureKind.NO_CREDENTIAL,
            ProductionAuthManager.classifyException(NoCredentialException("No credentials")).kind
        )
        assertEquals(
            AuthFailureKind.PROVIDER_UNAVAILABLE,
            ProductionAuthManager.classifyException(GetCredentialProviderConfigurationException("Missing provider")).kind
        )
        assertEquals(
            AuthFailureKind.PROVIDER_UNAVAILABLE,
            ProductionAuthManager.classifyException(GetCredentialUnsupportedException("Unsupported")).kind
        )
        assertEquals(
            AuthFailureKind.TOKEN_PARSING_FAILED,
            ProductionAuthManager.classifyException(GoogleIdTokenParsingException(IllegalArgumentException("bad jwt"))).kind
        )
        assertEquals(
            AuthFailureKind.NETWORK_ERROR,
            ProductionAuthManager.classifyException(FirebaseNetworkException("offline")).kind
        )
        assertEquals(
            AuthFailureKind.NETWORK_ERROR,
            ProductionAuthManager.classifyException(IOException("timeout")).kind
        )
        assertEquals(
            AuthFailureKind.DEVELOPER_CONFIG_ERROR,
            ProductionAuthManager.classifyException(
                GetCredentialCustomException("com.google.android.gms.common.api.ApiException", "[28444] Developer console is not set up correctly")
            ).kind
        )

        val fbInvalid = FirebaseAuthException("ERROR_INVALID_CREDENTIAL", "Bad token")
        val classifiedFb = ProductionAuthManager.classifyException(fbInvalid)
        assertEquals(AuthFailureKind.FIREBASE_AUTH_ERROR, classifiedFb.kind)
        assertEquals("ERROR_INVALID_CREDENTIAL", classifiedFb.errorCode)

        val fbNetwork = FirebaseAuthException("ERROR_NETWORK_REQUEST_FAILED", "Network failure")
        assertEquals(AuthFailureKind.NETWORK_ERROR, ProductionAuthManager.classifyException(fbNetwork).kind)
    }

    @Test
    fun `sanitizeDiagnosticText redacts JWT tokens and email addresses`() {
        val raw = "Failed for user player@example.com with token eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signaturePart"
        val clean = ProductionAuthManager.sanitizeDiagnosticText(raw)
        assertNotNull(clean)
        assertFalse(clean.contains("player@example.com"))
        assertFalse(clean.contains("eyJhbGci"))
        assertTrue(clean.contains("[redacted-email]"))
        assertTrue(clean.contains("[redacted-token]"))
    }

    @Test
    fun `NoCredentialException preserves diagnostic detail and detects embedded developer config signal`() {
        val plain = ProductionAuthManager.classifyException(NoCredentialException("16: Account reauth required"))
        assertEquals(AuthFailureKind.NO_CREDENTIAL, plain.kind)
        assertEquals("16", plain.errorCode)
        val arMsg = ProductionAuthManager.formatFailureMessage(plain, AppLanguage.AR)
        assertTrue(arMsg.contains("[16]"))
        assertTrue(arMsg.contains("Account reauth required"))

        val devConfigInNoCred = ProductionAuthManager.classifyException(
            NoCredentialException("[28444] Developer console is not set up correctly")
        )
        assertEquals(AuthFailureKind.DEVELOPER_CONFIG_ERROR, devConfigInNoCred.kind)
        assertEquals("28444", devConfigInNoCred.errorCode)
    }

    @Test
    fun `shouldFallbackToGoogleIdOption triggers on NoCredential and GMS 16 but never on user cancel or developer error`() {
        assertTrue(ProductionAuthManager.shouldFallbackToGoogleIdOption(NoCredentialException("No credentials available")))
        assertTrue(ProductionAuthManager.shouldFallbackToGoogleIdOption(GetCredentialCancellationException("Account reauth required")))
        assertTrue(ProductionAuthManager.shouldFallbackToGoogleIdOption(GetCredentialCancellationException("16: Cannot find a matching credential.")))

        assertFalse(ProductionAuthManager.shouldFallbackToGoogleIdOption(GetCredentialCancellationException("activity is cancelled by the user.")))
        assertFalse(ProductionAuthManager.shouldFallbackToGoogleIdOption(GetCredentialCancellationException("[28444] Developer console is not set up correctly.")))
    }
}
