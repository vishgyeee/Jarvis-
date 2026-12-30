package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GmailPolicyTest {
    private val clientId = "1234567890-abcdefghijklmnop.apps.googleusercontent.com"

    @Test fun sendApprovalActionBindsTheExactMailPayload() {
        val action = GmailPolicy.sendApprovalAction("a@example.com", "Subject", "Body")
        assertTrue(action.startsWith("send_email_gmail:"))
        assertEquals(SafetyCenter.Decision.REQUIRE_APPROVAL, SafetyCenter.classifyAction(action))
        assertEquals(action, GmailPolicy.sendApprovalAction("a@example.com", "Subject", "Body"))
        assertFalse(action == GmailPolicy.sendApprovalAction("b@example.com", "Subject", "Body"))
        assertFalse(action == GmailPolicy.sendApprovalAction("a@example.com", "Changed", "Body"))
        assertFalse(action == GmailPolicy.sendApprovalAction("a@example.com", "Subject", "Changed"))
    }

    @Test fun clientIdMustLookLikeAGoogleClientId() {
        assertTrue(GmailPolicy.isValidClientId(clientId))
        assertTrue(GmailPolicy.isValidClientId("  " + clientId + "  "))
        assertFalse(GmailPolicy.isValidClientId(""))
        assertFalse(GmailPolicy.isValidClientId("abc.apps.googleusercontent.com"))
        assertFalse(GmailPolicy.isValidClientId("1234567890-abcdefghijklmnop.apps.example.com"))
        assertFalse(GmailPolicy.isValidClientId(clientId + " bad"))
        assertFalse(GmailPolicy.isValidClientId("1".repeat(250) + ".apps.googleusercontent.com"))
    }

    @Test fun stateMustBeLongEnough() {
        assertTrue(GmailPolicy.isValidState("abcdefghijklmnop1234"))
        assertFalse(GmailPolicy.isValidState("short"))
        assertFalse(GmailPolicy.isValidState("has spaces in the state"))
    }

    @Test fun authUrlCarriesPkceAndOnlyTheTwoScopes() {
        val url = GmailPolicy.buildAuthUrl(clientId, "challenge-value", "state-abcdefghijkl")
        assertTrue(url.startsWith(GmailPolicy.AUTH_ENDPOINT + "?"))
        assertTrue(url.contains("code_challenge=challenge-value"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("access_type=offline"))
        assertTrue(url.contains("state=state-abcdefghijkl"))
        assertTrue(url.contains("gmail.readonly"))
        assertTrue(url.contains("gmail.compose"))
        assertTrue(url.contains("oauth2redirect"))
        assertFalse(url.contains("client_secret"))
    }

    @Test fun codeChallengeMatchesTheRfc7636Example() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", GmailPolicy.codeChallenge(verifier))
    }

    @Test fun redirectWithCodeAndMatchingStateIsAccepted() {
        val redirect = GmailPolicy.parseRedirect(
            "com.jarvis.app://oauth2redirect?code=abc123&state=state-abcdefghijkl",
            "state-abcdefghijkl"
        )
        assertEquals(GmailPolicy.RedirectResult.CODE, redirect.result)
        assertEquals("abc123", redirect.code)
    }

    @Test fun deniedAndTamperedRedirectsAreRejected() {
        val denied = GmailPolicy.parseRedirect(
            "com.jarvis.app://oauth2redirect?error=access_denied&state=state-abcdefghijkl",
            "state-abcdefghijkl"
        )
        assertEquals(GmailPolicy.RedirectResult.DENIED, denied.result)
        assertTrue(denied.error.contains("access_denied"))

        val tampered = GmailPolicy.parseRedirect(
            "com.jarvis.app://oauth2redirect?code=abc&state=attacker-state-1234",
            "state-abcdefghijkl"
        )
        assertEquals(GmailPolicy.RedirectResult.STATE_MISMATCH, tampered.result)

        assertEquals(
            GmailPolicy.RedirectResult.MALFORMED,
            GmailPolicy.parseRedirect("https://evil.example.com/?code=abc", "state-abcdefghijkl").result
        )
        assertEquals(
            GmailPolicy.RedirectResult.MALFORMED,
            GmailPolicy.parseRedirect("com.jarvis.app://oauth2redirect", "state-abcdefghijkl").result
        )
        assertEquals(
            GmailPolicy.RedirectResult.MALFORMED,
            GmailPolicy.parseRedirect("com.jarvis.app://oauth2redirect?state=state-abcdefghijkl", "state-abcdefghijkl").result
        )
    }

    @Test fun tokenResponseGivesAccessAndKeepsTheOldRefreshToken() {
        val now = 1_000_000L
        val fresh = GmailPolicy.parseTokenResponse(
            """{"access_token":"ya29.new","refresh_token":"1//refresh","expires_in":3600,"token_type":"Bearer"}""",
            now
        )!!
        assertEquals("ya29.new", fresh.access)
        assertEquals("1//refresh", fresh.refresh)
        assertEquals(now + 3_600_000L, fresh.expiresAt)

        val refreshed = GmailPolicy.parseTokenResponse("""{"access_token":"ya29.again","expires_in":1200}""", now, "1//refresh")!!
        assertEquals("1//refresh", refreshed.refresh)
        assertEquals(now + 1_200_000L, refreshed.expiresAt)

        assertNull(GmailPolicy.parseTokenResponse("""{"refresh_token":"1//x"}""", now))
        assertNull(GmailPolicy.parseTokenResponse("not json", now))
        assertNull(GmailPolicy.parseTokenResponse("", now))
    }

    @Test fun refreshIsNeededWhenTheTokenIsAboutToExpire() {
        val now = 500_000L
        val valid = GmailPolicy.Tokens("access", "refresh", now + 600_000L)
        assertFalse(GmailPolicy.requiresRefresh(valid, now))
        assertTrue(GmailPolicy.requiresRefresh(valid.copy(expiresAt = now + 30_000L), now))
        assertTrue(GmailPolicy.requiresRefresh(valid.copy(access = ""), now))
        assertTrue(GmailPolicy.hasRefreshToken(valid))
        assertFalse(GmailPolicy.hasRefreshToken(valid.copy(refresh = "")))
    }

    @Test fun requestBodiesNeverIncludeASecret() {
        val code = GmailPolicy.tokenRequestBody(clientId, "abc", "verifier-123")
        assertTrue(code.contains("grant_type=authorization_code"))
        assertTrue(code.contains("code_verifier=verifier-123"))
        assertTrue(code.contains("redirect_uri="))
        assertFalse(code.contains("client_secret"))

        val refresh = GmailPolicy.refreshRequestBody(clientId, "1//refresh")
        assertTrue(refresh.contains("grant_type=refresh_token"))
        assertTrue(refresh.contains("refresh_token=1%2F%2Frefresh"))
    }

    @Test fun urlsAreBoundedAndEncoded() {
        assertTrue(GmailPolicy.inboxUrl(999).contains("maxResults=" + GmailPolicy.MAX_MESSAGES))
        assertTrue(GmailPolicy.inboxUrl(0).contains("maxResults=1"))
        assertTrue(GmailPolicy.inboxUrl(5, "from:a@b.com").contains("q=from%3Aa%40b.com"))
        assertTrue(GmailPolicy.messageUrl("abc/def").contains("abc%2Fdef"))
        assertTrue(GmailPolicy.apiUrl("/profile").endsWith("/profile"))
        assertTrue(GmailPolicy.sendUrl().endsWith("/messages/send"))
        assertTrue(GmailPolicy.labelUrl("INBOX").endsWith("/labels/INBOX"))
    }

    @Test fun tokensAreRedactedForDisplay() {
        assertEquals("hidden", GmailPolicy.redact("abc"))
        assertEquals("…abcd", GmailPolicy.redact("ya29.very-long-token-abcd"))
    }

    @Test fun descriptionIsHonestAboutRequiringAClientId() {
        val text = GmailPolicy.describe()
        assertTrue(text.contains("client ID"))
        assertTrue(text.contains("encrypted"))
        assertTrue(text.contains("nahi") || text.contains("no "))
    }
}
