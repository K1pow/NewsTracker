package com.group6.newstracker.ui.common

import androidx.annotation.StringRes
import com.group6.newstracker.R
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsError
import com.group6.newstracker.domain.NewsLanguage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@get:StringRes
val Category.label: Int
    get() = when (this) {
        Category.TECHNOLOGY -> R.string.category_technology
        Category.SCIENCE -> R.string.category_science
        Category.SPORTS -> R.string.category_sports
    }

@get:StringRes
val NewsLanguage.label: Int
    get() = when (this) {
        NewsLanguage.RUSSIAN -> R.string.language_russian
        NewsLanguage.ENGLISH -> R.string.language_english
    }

@get:StringRes
val NewsError.message: Int
    get() = when (this) {
        NewsError.NO_INTERNET -> R.string.error_no_internet
        NewsError.TIMEOUT -> R.string.error_timeout
        NewsError.API_KEY -> R.string.error_api_key
        NewsError.LIMIT_REACHED -> R.string.error_limit
        NewsError.SERVER -> R.string.error_server
        NewsError.BAD_RESPONSE -> R.string.error_bad_response
        NewsError.BAD_REQUEST -> R.string.error_bad_request
    }

// Весь интерфейс на русском, поэтому и даты всегда русские.
private val RUSSIAN: Locale = Locale.forLanguageTag("ru")

fun Instant.toDisplayDateTime(): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(RUSSIAN)
        .format(atZone(ZoneId.systemDefault()))
