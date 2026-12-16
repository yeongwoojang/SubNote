package dev.ywjang.subnote.testing

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** 테스트에서 "오늘"을 바꿀 수 있는 시계. */
class MutableClock(today: LocalDate) : Clock() {
    private val zone: ZoneId = ZoneOffset.UTC
    var today: LocalDate = today

    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = today.atStartOfDay(zone).toInstant()
}
