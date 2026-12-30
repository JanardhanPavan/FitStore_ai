package com.fitstore.app.core.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** How long to wait before looking at the date again: until midnight, but never long, as the clock or time zone can change. */
fun untilNextLook(now: LocalDateTime): Long =
    Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis().coerceIn(50, 30_000)

/** Today's date, and the next one as soon as midnight passes. Everything that starts fresh each day hangs on this. */
fun today(now: () -> LocalDateTime = LocalDateTime::now): Flow<LocalDate> = flow {
    while (true) {
        emit(now().toLocalDate())
        delay(untilNextLook(now()))
    }
}.distinctUntilChanged()
