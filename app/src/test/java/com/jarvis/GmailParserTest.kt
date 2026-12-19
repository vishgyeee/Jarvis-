package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GmailParserTest {
    @Test fun profileAndUnreadCountAreParsed() {
        assertEquals(
            "boss@example.com",
            GmailParser.parseProfileEmail("""{"emailAddress":"boss@example.com","messagesTotal":12}""")
        )
        assertNull(GmailParser.parseProfileEmail("""{"emailAddress":"not-an-email"}"""))
        assertNull(GmailParser.parseProfileEmail("garbage"))

        assertEquals(7, GmailParser.parseUnreadCount("""{"messagesUnread":7,"threadsUnread":3}"""))
        assertEquals(9, GmailParser.parseUnreadCount("""{"threadsUnread":9}"""))
        assertEquals(0, GmailParser.parseUnreadCount("""{"nope":1}"""))
        assertEquals(0, GmailParser.parseUnreadCount(""))
    }

    @Test fun messageListSkipsBrokenEntriesAndIsBounded() {
        val json = buildString {
            append("""{"messages":[""")
            append("""{"id":"m1","threadId":"t1"},""")
            append("""{"threadId":"t2"},""")
            append("""{"id":"m3","threadId":"t3"}""")
            append("]}")
        }
        val refs = GmailParser.parseMessageList(json)
        assertEquals(2, refs.size)
        assertEquals("m1", refs[0].id)
        assertEquals("m3", refs[1].id)
        assertTrue(GmailParser.parseMessageList("").isEmpty())
        assertTrue(GmailParser.parseMessageList("""{"messages":[]}""").isEmpty())
    }

    @Test fun messageSummaryCarriesHeadersBodyAndUnreadFlag() {
        val body = GmailParser.base64UrlEncode("Hello from the body")
        val json = """
            {"id":"m1","threadId":"t1","labelIds":["INBOX","UNREAD"],"snippet":"short snippet",
             "internalDate":"1712345678000",
             "payload":{"mimeType":"multipart/alternative","headers":[
                {"name":"Subject","value":"Meeting at 5"},
                {"name":"From","value":"Ravi <ravi@example.com>"},
                {"name":"Date","value":"Mon, 1 Jan 2026 10:00:00 +0530"}],
              "parts":[{"mimeType":"text/plain","body":{"data":"$body"}}]}}
        """.trimIndent()
        val message = GmailParser.parseMessage(json)!!
        assertEquals("m1", message.id)
        assertEquals("Meeting at 5", message.subject)
        assertEquals("Ravi <ravi@example.com>", message.from)
        assertTrue(message.unread)
        assertEquals("short snippet", message.snippet)
        assertEquals("Hello from the body", message.body)
        assertEquals(1712345678000L, GmailParser.internalDate(json))
    }

    @Test fun messageWithoutPayloadStillParses() {
        val message = GmailParser.parseMessage("""{"id":"m9"}""")!!
        assertEquals("(no subject)", message.subject)
        assertFalse(message.unread)
        assertEquals("", message.body)
        assertNull(GmailParser.parseMessage("""{"id":""}"""))
        assertNull(GmailParser.parseMessage("not json"))
    }

    @Test fun base64UrlHasNoPaddingAndRoundTrips() {
        val encoded = GmailParser.base64UrlEncode("sub?ject/with+chars")
        assertFalse(encoded.contains("="))
        assertFalse(encoded.contains("+"))
        assertFalse(encoded.contains("/"))
        assertEquals("sub?ject/with+chars", GmailParser.base64UrlDecode(encoded))
        assertEquals("", GmailParser.base64UrlDecode("!!!not base64!!!"))
    }

    @Test fun headersCannotBeInjected() {
        val sanitized = GmailParser.sanitizeHeader("Hello\r\nBcc: evil@example.com")
        assertFalse(sanitized.contains("\r"))
        assertFalse(sanitized.contains("\n"))
        assertTrue(sanitized.contains("Bcc"))

        val rfc = GmailParser.buildRfc822(
            "ravi@example.com\r\nBcc: evil@example.com",
            "Subject line\r\nX-Evil: 1",
            "Body text"
        )
        val headerBlock = rfc.substringBefore("\r\n\r\n")
        assertEquals(1, Regex("(?i)Bcc:").findAll(headerBlock).count())
        assertFalse(headerBlock.contains("X-Evil:\r\n"))
        assertTrue(rfc.endsWith("Body text"))
        assertTrue(rfc.contains("Content-Type: text/plain; charset=UTF-8"))
    }

    @Test fun nonAsciiSubjectsAreRfc2047Encoded() {
        assertEquals("Plain subject", GmailParser.encodeHeader("Plain subject"))
        val encoded = GmailParser.encodeHeader("बैठक कल")
        assertTrue(encoded.startsWith("=?UTF-8?B?"))
        assertTrue(encoded.endsWith("?="))
    }

    @Test fun gmailRawIsReversible() {
        val raw = GmailParser.encodeForGmail("ravi@example.com", "Hi", "Namaste")
        val decoded = GmailParser.base64UrlDecode(raw)
        assertTrue(decoded.contains("To: ravi@example.com"))
        assertTrue(decoded.contains("Subject: Hi"))
        assertTrue(decoded.contains("Namaste"))
    }

    @Test fun emailAddressCheckIsStrictEnough() {
        assertTrue(GmailParser.isProbablyEmail("ravi@example.com"))
        assertTrue(GmailParser.isProbablyEmail(" first.last@mail.co.in "))
        assertFalse(GmailParser.isProbablyEmail("ravi@example"))
        assertFalse(GmailParser.isProbablyEmail("ravi@@example.com"))
        assertFalse(GmailParser.isProbablyEmail("ravi example@x.com"))
        assertFalse(GmailParser.isProbablyEmail(""))
        assertFalse(GmailParser.isProbablyEmail("@example.com"))
    }

    @Test fun sendResponseAndErrorsAreReadable() {
        assertEquals("abc123", GmailParser.parseSendResponse("""{"id":"abc123","labelIds":["SENT"]}"""))
        assertNull(GmailParser.parseSendResponse("""{"labelIds":["SENT"]}"""))
        assertNull(GmailParser.parseSendResponse("nope"))

        assertTrue(GmailParser.errorMessage("", 401).contains("connect"))
        assertTrue(GmailParser.errorMessage("", 429).contains("rate limit"))
        val forbidden = GmailParser.errorMessage(
            """{"error":{"code":403,"message":"Insufficient Permission"}}""", 403
        )
        assertTrue(forbidden.contains("Insufficient Permission"))
        assertTrue(GmailParser.errorMessage("", 500).contains("500"))
    }
}
