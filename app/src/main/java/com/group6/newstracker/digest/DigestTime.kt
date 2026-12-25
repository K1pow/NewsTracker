package com.group6.newstracker.digest

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

/** Сколько ждать до ближайшего [time]: сегодня, а если оно уже прошло, то завтра. */
fun delayUntil(time: LocalTime, now: ZonedDateTime): Duration {
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    val next = if (today.isAfter(now)) {
        today
    } else {
        now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
    }
    return Duration.between(now, next)
}
