package com.pagos.gastos.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

interface TimeProvider {
    fun now(): Instant

    fun zone(): ZoneId

    fun today(): LocalDate = LocalDate.ofInstant(now(), zone())
}

/** Device time zone (America/Bogota for most users). */
class SystemTimeProvider
@Inject
constructor() : TimeProvider {
    override fun now(): Instant = Instant.now()

    override fun zone(): ZoneId = ZoneId.systemDefault()
}
