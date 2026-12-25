package com.group6.newstracker

import com.group6.newstracker.domain.Article
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

val NOW: Instant = Instant.parse("2026-01-15T09:00:00Z")

fun article(id: String, ageHours: Long = 1) = Article(
    id = "https://example.com/$id",
    title = "Статья $id",
    description = "Описание",
    content = "Текст",
    imageUrl = null,
    sourceName = "Источник",
    publishedAt = NOW.minus(Duration.ofHours(ageHours)),
)

class MutableClock(var now: Instant = NOW) : Clock() {
    override fun instant(): Instant = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this
}

/** Подменяет Dispatchers.Main, на котором работает viewModelScope. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
