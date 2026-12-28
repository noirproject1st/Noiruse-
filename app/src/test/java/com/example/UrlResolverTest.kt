package com.example

import com.example.util.UrlResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlResolverTest {

    @Test
    fun `resolves bare domain to https`() {
        assertEquals("https://wikipedia.org", UrlResolver.resolve("wikipedia.org"))
        assertTrue(UrlResolver.looksLikeUrl("developer.android.com/compose"))
        assertEquals(
            "https://developer.android.com/compose",
            UrlResolver.resolve("developer.android.com/compose"),
        )
    }

    @Test
    fun `preserves explicit http and https schemes`() {
        assertEquals("http://example.com", UrlResolver.resolve("http://example.com"))
        assertEquals("https://example.com/a?b=1", UrlResolver.resolve("https://example.com/a?b=1"))
        assertTrue(UrlResolver.isSecure("https://example.com"))
        assertTrue(UrlResolver.isInsecureHttp("http://example.com"))
        assertFalse(UrlResolver.isSecure("http://example.com"))
    }

    @Test
    fun `resolves localhost and ipv4 to http`() {
        assertEquals("http://localhost:8080", UrlResolver.resolve("localhost:8080"))
        assertEquals("http://192.168.1.1", UrlResolver.resolve("192.168.1.1"))
    }

    @Test
    fun `resolves search queries to google search`() {
        assertFalse(UrlResolver.looksLikeUrl("liquid glass design"))
        assertEquals(
            "https://www.google.com/search?q=liquid+glass+design",
            UrlResolver.resolve("liquid glass design"),
        )
    }

    @Test
    fun `handles empty and about blank`() {
        assertEquals("", UrlResolver.resolve("   "))
        assertEquals("about:blank", UrlResolver.resolve("about:blank"))
    }
}
