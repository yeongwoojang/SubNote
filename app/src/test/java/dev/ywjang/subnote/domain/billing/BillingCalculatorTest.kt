package dev.ywjang.subnote.domain.billing

import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.BillingCycle.MONTHLY
import dev.ywjang.subnote.domain.model.BillingCycle.WEEKLY
import dev.ywjang.subnote.domain.model.BillingCycle.YEARLY
import dev.ywjang.subnote.domain.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BillingCalculatorTest {

    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)

    private fun next(anchor: LocalDate, cycle: BillingCycle, today: LocalDate) =
        BillingCalculator.nextBillingDate(anchor, cycle, today)

    // --- 기본 동작 ---

    @Test
    fun `기준일이 오늘 이후면 기준일 그대로`() {
        assertEquals(date(2027, 1, 20), next(date(2027, 1, 20), MONTHLY, date(2026, 12, 16)))
    }

    @Test
    fun `결제일 당일이면 오늘이 다음 결제일`() {
        assertEquals(date(2026, 12, 16), next(date(2026, 10, 16), MONTHLY, date(2026, 12, 16)))
    }

    @Test
    fun `결제일이 지난 다음 날이면 다음 주기로 넘어간다`() {
        assertEquals(date(2027, 1, 15), next(date(2026, 10, 15), MONTHLY, date(2026, 12, 16)))
    }

    @Test
    fun `오래전 기준일도 오늘 이후 첫 회차를 찾는다`() {
        assertEquals(date(2027, 1, 5), next(date(2010, 3, 5), MONTHLY, date(2026, 12, 16)))
    }

    // --- 짧은 달의 29~31일 결제일 ---

    @Test
    fun `31일 결제는 30일까지인 달에 말일로 맞춘다`() {
        assertEquals(date(2027, 4, 30), next(date(2027, 1, 31), MONTHLY, date(2027, 4, 1)))
    }

    @Test
    fun `31일 결제는 평년 2월에 28일`() {
        assertEquals(date(2027, 2, 28), next(date(2027, 1, 31), MONTHLY, date(2027, 2, 1)))
    }

    @Test
    fun `31일 결제는 윤년 2월에 29일`() {
        assertEquals(date(2028, 2, 29), next(date(2028, 1, 31), MONTHLY, date(2028, 2, 1)))
    }

    @Test
    fun `짧은 달을 지나면 원래 결제일 31일로 돌아온다`() {
        assertEquals(date(2027, 3, 31), next(date(2027, 1, 31), MONTHLY, date(2027, 3, 1)))
    }

    @Test
    fun `30일 결제는 평년 2월에 28일이고 3월엔 30일`() {
        assertEquals(date(2027, 2, 28), next(date(2027, 1, 30), MONTHLY, date(2027, 2, 2)))
        assertEquals(date(2027, 3, 30), next(date(2027, 1, 30), MONTHLY, date(2027, 3, 1)))
    }

    @Test
    fun `29일 결제는 평년 2월에 28일, 윤년 2월엔 29일`() {
        assertEquals(date(2027, 2, 28), next(date(2027, 1, 29), MONTHLY, date(2027, 2, 1)))
        assertEquals(date(2028, 2, 29), next(date(2028, 1, 29), MONTHLY, date(2028, 2, 1)))
    }

    @Test
    fun `말일로 맞춘 결제일 당일이면 그날이 다음 결제일`() {
        assertEquals(date(2027, 2, 28), next(date(2027, 1, 31), MONTHLY, date(2027, 2, 28)))
    }

    @Test
    fun `말일로 맞춘 결제일 다음 날이면 다음 달 원래 결제일`() {
        assertEquals(date(2027, 3, 31), next(date(2027, 1, 31), MONTHLY, date(2027, 3, 1)))
    }

    // --- 연간 요금제와 윤년 ---

    @Test
    fun `연간 결제는 매년 같은 날`() {
        assertEquals(date(2027, 3, 10), next(date(2024, 3, 10), YEARLY, date(2026, 12, 16)))
    }

    @Test
    fun `연간 결제가 올해 지났으면 내년`() {
        assertEquals(date(2027, 5, 1), next(date(2025, 5, 1), YEARLY, date(2026, 5, 2)))
    }

    @Test
    fun `2월 29일 연간 결제는 평년에 2월 28일`() {
        assertEquals(date(2027, 2, 28), next(date(2024, 2, 29), YEARLY, date(2026, 12, 16)))
    }

    @Test
    fun `2월 29일 연간 결제는 윤년에 다시 2월 29일`() {
        assertEquals(date(2028, 2, 29), next(date(2024, 2, 29), YEARLY, date(2027, 3, 1)))
    }

    // --- 주간 요금제 ---

    @Test
    fun `주간 결제는 7일 간격`() {
        // 2026-12-01(화) 기준 → 12-08, 12-15, 12-22
        assertEquals(date(2026, 12, 22), next(date(2026, 12, 1), WEEKLY, date(2026, 12, 16)))
    }

    @Test
    fun `주간 결제일 당일이면 오늘`() {
        assertEquals(date(2026, 12, 15), next(date(2026, 12, 1), WEEKLY, date(2026, 12, 15)))
    }

    @Test
    fun `주간 결제는 해와 윤년을 넘어가도 7일 간격`() {
        // 2027-12-28 + 9주 = 2028-02-29
        assertEquals(date(2028, 2, 29), next(date(2027, 12, 28), WEEKLY, date(2028, 2, 23)))
    }

    // --- 이번 달 결제 예정 총액 ---

    private fun sub(id: Long, amount: Long, cycle: BillingCycle, anchor: LocalDate) =
        Subscription(id, "s$id", amount, cycle, anchor, null, null)

    @Test
    fun `구독이 없으면 총액 0`() {
        assertEquals(0L, BillingCalculator.dueTotalThisMonth(emptyList(), date(2026, 12, 16)))
    }

    @Test
    fun `다음 결제일이 이번 달인 구독만 더한다`() {
        val today = date(2026, 12, 16)
        val subs = listOf(
            sub(1, 17_000, MONTHLY, date(2026, 11, 20)), // 다음 12-20 → 포함
            sub(2, 14_900, MONTHLY, date(2026, 11, 10)), // 다음 2027-01-10 → 제외
            sub(3, 99_000, YEARLY, date(2026, 12, 31)), // 12-31 → 포함
            sub(4, 5_000, MONTHLY, date(2026, 12, 16)), // 오늘 → 포함
        )
        assertEquals(17_000L + 99_000L + 5_000L, BillingCalculator.dueTotalThisMonth(subs, today))
    }

    @Test
    fun `주간 구독은 이번 달에 여러 번 있어도 1회분만 더한다`() {
        val subs = listOf(sub(1, 3_000, WEEKLY, date(2026, 12, 1)))
        assertEquals(3_000L, BillingCalculator.dueTotalThisMonth(subs, date(2026, 12, 2)))
    }

    @Test
    fun `달이 바뀌면 새 달 기준으로 다시 계산한다`() {
        val subs = listOf(
            sub(1, 10_000, MONTHLY, date(2026, 12, 31)),
            sub(2, 20_000, MONTHLY, date(2027, 1, 5)),
        )
        assertEquals(10_000L, BillingCalculator.dueTotalThisMonth(subs, date(2026, 12, 31)))
        // 1월 1일: 1번은 1월 31일, 2번은 1월 5일 → 둘 다 1월
        assertEquals(30_000L, BillingCalculator.dueTotalThisMonth(subs, date(2027, 1, 1)))
    }

    @Test
    fun `31일 결제는 짧은 달에도 말일로 이번 달 총액에 포함된다`() {
        val subs = listOf(sub(1, 10_000, MONTHLY, date(2027, 1, 31)))
        assertEquals(10_000L, BillingCalculator.dueTotalThisMonth(subs, date(2027, 2, 10)))
    }

    // --- 알림용 날짜 ---

    @Test
    fun `다음 회차 결제일`() {
        val monthly31 = sub(1, 1_000, MONTHLY, date(2027, 1, 31))
        assertEquals(date(2027, 3, 31), BillingCalculator.billingDateAfter(monthly31, date(2027, 2, 28)))
        val weekly = sub(2, 1_000, WEEKLY, date(2026, 12, 1))
        assertEquals(date(2026, 12, 15), BillingCalculator.billingDateAfter(weekly, date(2026, 12, 8)))
        val yearly = sub(3, 1_000, YEARLY, date(2024, 2, 29))
        assertEquals(date(2028, 2, 29), BillingCalculator.billingDateAfter(yearly, date(2027, 2, 28)))
    }

    @Test
    fun `결제일 며칠 전 날짜는 달과 해를 넘어간다`() {
        assertEquals(date(2027, 2, 26), BillingCalculator.daysBefore(date(2027, 3, 1), 3))
        assertEquals(date(2026, 12, 31), BillingCalculator.daysBefore(date(2027, 1, 1), 1))
        assertEquals(date(2027, 1, 1), BillingCalculator.daysBefore(date(2027, 1, 1), 0))
    }

    @Test
    fun `결제일까지 남은 날 수`() {
        assertEquals(0L, BillingCalculator.daysUntil(date(2026, 12, 16), date(2026, 12, 16)))
        assertEquals(1L, BillingCalculator.daysUntil(date(2027, 1, 1), date(2026, 12, 31)))
        assertEquals(3L, BillingCalculator.daysUntil(date(2027, 3, 1), date(2027, 2, 26)))
    }
}
