package dev.ywjang.subnote.domain.billing

import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.Subscription
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * 결제일 계산을 하는 유일한 곳. 모든 함수는 순수 함수이며 "오늘"은 인자로 받는다.
 */
object BillingCalculator {

    /**
     * [anchorDate]부터 [cycle] 간격으로 반복되는 결제일 중 [today] 당일 또는 그 이후의 첫 날짜.
     *
     * 매 회차는 직전 회차가 아니라 항상 [anchorDate]에서 계산한다. 그래서 31일 결제는
     * 2월에 말일(28일/29일)로 맞춰졌다가 3월에는 다시 31일이 되고, 2월 29일 연간 결제는
     * 평년에 2월 28일이 된다.
     */
    fun nextBillingDate(anchorDate: LocalDate, cycle: BillingCycle, today: LocalDate): LocalDate {
        if (!anchorDate.isBefore(today)) return anchorDate

        // 기준일과 오늘 사이의 온전한 주기 수부터 시작한다. 이 회차는 항상 오늘 이전이거나 오늘이다.
        var period = cycle.unit.between(anchorDate, today)
        while (true) {
            val candidate = occurrence(anchorDate, cycle, period)
            if (!candidate.isBefore(today)) return candidate
            period++
        }
    }

    fun nextBillingDate(subscription: Subscription, today: LocalDate): LocalDate =
        nextBillingDate(subscription.billingAnchorDate, subscription.cycle, today)

    /**
     * 다음 결제일이 [today]와 같은 달에 있는 구독들의 금액 합(원).
     * 한 달에 여러 번 결제되는 주간 구독도 다음 결제 1회분만 더한다.
     */
    fun dueTotalThisMonth(subscriptions: List<Subscription>, today: LocalDate): Long {
        val thisMonth = YearMonth.from(today)
        return subscriptions
            .filter { YearMonth.from(nextBillingDate(it, today)) == thisMonth }
            .sumOf { it.amountWon }
    }

    /** [billingDate] 다음 회차의 결제일. [billingDate]는 이 구독의 결제일 중 하나여야 한다. */
    fun billingDateAfter(subscription: Subscription, billingDate: LocalDate): LocalDate =
        nextBillingDate(subscription, billingDate.plusDays(1))

    /** 결제일 [daysBefore]일 전의 날짜. 알림을 보낼 날을 정할 때 쓴다. */
    fun daysBefore(billingDate: LocalDate, daysBefore: Int): LocalDate =
        billingDate.minusDays(daysBefore.toLong())

    /** [today]부터 [billingDate]까지 남은 날 수. 알림에 "내일", "3일 후"를 쓸 때 쓴다. */
    fun daysUntil(billingDate: LocalDate, today: LocalDate): Long =
        ChronoUnit.DAYS.between(today, billingDate)

    private fun occurrence(anchorDate: LocalDate, cycle: BillingCycle, period: Long): LocalDate =
        when (cycle) {
            BillingCycle.WEEKLY -> anchorDate.plusWeeks(period)
            // plusMonths/plusYears는 없는 날짜를 그 달의 말일로 맞춘다.
            BillingCycle.MONTHLY -> anchorDate.plusMonths(period)
            BillingCycle.YEARLY -> anchorDate.plusYears(period)
        }

    private val BillingCycle.unit: ChronoUnit
        get() = when (this) {
            BillingCycle.WEEKLY -> ChronoUnit.WEEKS
            BillingCycle.MONTHLY -> ChronoUnit.MONTHS
            BillingCycle.YEARLY -> ChronoUnit.YEARS
        }
}
