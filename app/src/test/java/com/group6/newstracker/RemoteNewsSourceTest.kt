package com.group6.newstracker

import com.group6.newstracker.data.remote.GNewsRemoteSource
import com.group6.newstracker.data.remote.NetworkFactory
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsError
import com.group6.newstracker.domain.NewsException
import com.group6.newstracker.domain.NewsLanguage
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RemoteNewsSourceTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun source(hasKey: Boolean = true) = GNewsRemoteSource(
        NetworkFactory.createApi(server.url("/").toString(), "test-key", Duration.ofMillis(700)),
        hasApiKey = hasKey,
    )

    private fun load(hasKey: Boolean = true) = runBlocking {
        source(hasKey).topHeadlines(Category.SCIENCE, NewsLanguage.RUSSIAN)
    }

    private fun respond(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    private fun assertFails(expected: NewsError, hasKey: Boolean = true) {
        val error = assertThrows(NewsException::class.java) { load(hasKey) }
        assertEquals(expected, error.error)
    }

    @Test
    fun `sends category, language and key, parses article`() {
        respond(
            """{"totalArticles":1,"articles":[{"id":"1","title":"Заголовок","description":"Кратко",
            "content":"Текст","url":"https://example.com/1","image":"https://example.com/1.jpg",
            "publishedAt":"2026-01-15T06:30:00Z","source":{"name":"Газета","url":"https://example.com"}}]}""",
        )

        val article = load().single()

        assertEquals("Заголовок", article.title)
        assertEquals("Газета", article.sourceName)
        assertEquals(Instant.parse("2026-01-15T06:30:00Z"), article.publishedAt)
        val request = server.takeRequest()
        assertEquals("science", request.url.queryParameter("category"))
        assertEquals("ru", request.url.queryParameter("lang"))
        assertEquals("test-key", request.headers["X-Api-Key"])
    }

    @Test
    fun `skips broken and duplicate articles`() {
        val good = """{"title":"A","url":"https://example.com/a","publishedAt":"2026-01-15T06:30:00Z"}"""
        respond(
            """{"articles":[$good,$good,
            {"title":null,"url":"https://example.com/b","publishedAt":"2026-01-15T06:30:00Z"},
            {"title":"C","url":"javascript:alert(1)","publishedAt":"2026-01-15T06:30:00Z"},
            {"title":"D","url":"https://example.com/d","publishedAt":"вчера"}]}""",
        )
        assertEquals(listOf("https://example.com/a"), load().map { it.id })
    }

    @Test
    fun `empty and missing lists are not errors`() {
        respond("""{"totalArticles":0,"articles":[]}""")
        assertTrue(load().isEmpty())
        respond("""{"articles":null}""")
        assertTrue(load().isEmpty())
    }

    @Test
    fun `slow server is reported as timeout`() {
        server.enqueue(MockResponse.Builder().headersDelay(3, java.util.concurrent.TimeUnit.SECONDS).build())
        assertFails(NewsError.TIMEOUT)
    }

    @Test
    fun `http codes become clear errors`() {
        val expected = mapOf(
            401 to NewsError.API_KEY,
            403 to NewsError.LIMIT_REACHED,
            429 to NewsError.LIMIT_REACHED,
            400 to NewsError.BAD_REQUEST,
        )
        expected.forEach { (code, error) ->
            respond("{}", code)
            assertFails(error)
        }
        // По одному запросу на код: повторов не было.
        assertEquals(expected.size, server.requestCount)
    }

    @Test
    fun `retries after 500`() {
        respond("{}", 500)
        respond("""{"articles":[{"title":"A","url":"https://example.com/a","publishedAt":"2026-01-15T06:30:00Z"}]}""")

        assertEquals(1, load().size)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `gives up after two retries`() {
        repeat(3) { respond("{}", 500) }

        assertFails(NewsError.SERVER)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `invalid json is reported`() {
        respond("<html>")
        assertFails(NewsError.BAD_RESPONSE)
    }

    @Test
    fun `unreachable server means no internet`() {
        val source = source()
        server.close()
        val error = assertThrows(NewsException::class.java) {
            runBlocking { source.topHeadlines(Category.SCIENCE, NewsLanguage.RUSSIAN) }
        }
        assertEquals(NewsError.NO_INTERNET, error.error)
    }

    @Test
    fun `missing key fails without a request`() {
        assertFails(NewsError.API_KEY, hasKey = false)
        assertEquals(0, server.requestCount)
    }
}
