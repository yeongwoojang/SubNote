package dev.ywjang.subnote.testing

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** 테스트에서 "지금"을 바꿀 수 있는 시계. */
class MutableClock(now: LocalDateTime) : Clock() {
    constructor(today: LocalDate) : this(today.atStartOfDay())

    private val zone: ZoneId = ZoneOffset.UTC
    var now: LocalDateTime = now

    /** 날짜만 바꾸고 시각은 그대로 둔다. */
    var today: LocalDate
        get() = now.toLocalDate()
        set(value) {
            now = value.atTime(now.toLocalTime())
        }

    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = now.atZone(zone).toInstant()
}
