package dev.ywjang.subnote.domain.reminder

import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.BillingCycle.MONTHLY
import dev.ywjang.subnote.domain.model.BillingCycle.WEEKLY
import dev.ywjang.subnote.domain.model.BillingCycle.YEARLY
import dev.ywjang.subnote.domain.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderPlannerTest {

    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0) = LocalDateTime.of(y, m, d, h, min)

    private fun sub(id: Long, anchor: LocalDate, cycle: BillingCycle = MONTHLY, amount: Long = 10_000) =
        Subscription(id, "s$id", amount, cycle, anchor, paymentMethodLabel = "신한카드", memo = "메모")

    private val oneDay = ReminderSettings(enabled = true, lead = ReminderLead.ONE_DAY)

    private fun due(subs: List<Subscription>, now: LocalDateTime, settings: ReminderSettings = oneDay, handled: Set<ReminderKey> = emptySet()) =
        ReminderPlanner.dueReminders(subs, settings, handled, now)

    // --- 알림 시각 ---

    @Test
    fun `알림 시각은 결제일에서 시점만큼 앞선 날 오전 9시`() {
        val billing = date(2026, 12, 20)
        assertEquals(at(2026, 12, 20, 9), ReminderPlanner.reminderTime(billing, ReminderLead.SAME_DAY))
        assertEquals(at(2026, 12, 19, 9), ReminderPlanner.reminderTime(billing, ReminderLead.ONE_DAY))
        assertEquals(at(2026, 12, 17, 9), ReminderPlanner.reminderTime(billing, ReminderLead.THREE_DAYS))
    }

    @Test
    fun `1일 전 설정이면 전날 9시부터 보낼 알림이 된다`() {
        val subs = listOf(sub(1, date(2026, 12, 20)))
        assertTrue(due(subs, at(2026, 12, 19, 8, 59)).isEmpty())
        assertEquals(listOf(1L), due(subs, at(2026, 12, 19, 9)).map { it.subscriptionId })
    }

    @Test
    fun `당일과 3일 전 설정`() {
        val subs = listOf(sub(1, date(2026, 12, 20)))
        val sameDay = oneDay.copy(lead = ReminderLead.SAME_DAY)
        assertTrue(due(subs, at(2026, 12, 19, 10), sameDay).isEmpty())
        assertEquals(1, due(subs, at(2026, 12, 20, 9), sameDay).size)

        val threeDays = oneDay.copy(lead = ReminderLead.THREE_DAYS)
        assertTrue(due(subs, at(2026, 12, 17, 8, 59), threeDays).isEmpty())
        assertEquals(1, due(subs, at(2026, 12, 17, 9), threeDays).size)
    }

    @Test
    fun `알림에는 서비스명 금액 결제일만 담긴다`() {
        val reminder = due(listOf(sub(1, date(2026, 12, 20), amount = 13_500)), at(2026, 12, 19, 9)).single()
        assertEquals(DueReminder(1, "s1", 13_500, date(2026, 12, 20)), reminder)
    }

    @Test
    fun `이미 처리한 결제일은 다시 보내지 않는다`() {
        val subs = listOf(sub(1, date(2026, 12, 20)))
        val handled = setOf(ReminderKey(1, date(2026, 12, 20)))
        assertTrue(due(subs, at(2026, 12, 19, 9), handled = handled).isEmpty())
    }

    @Test
    fun `알림이 꺼져 있으면 보낼 알림이 없다`() {
        val subs = listOf(sub(1, date(2026, 12, 20)))
        assertTrue(due(subs, at(2026, 12, 19, 9), oneDay.copy(enabled = false)).isEmpty())
        assertNull(ReminderPlanner.nextCheckTime(subs, oneDay.copy(enabled = false), emptySet(), at(2026, 12, 1, 0)))
    }

    @Test
    fun `알림 시각을 놓쳐도 결제일 전이면 보낼 알림이다`() {
        val subs = listOf(sub(1, date(2026, 12, 20)))
        assertEquals(1, due(subs, at(2026, 12, 20, 23, 59)).size)
    }

    @Test
    fun `결제일이 지나면 그 결제의 알림은 보내지 않는다`() {
        // 12-20 결제를 놓친 채 12-21이 됨 → 다음 결제는 1-20, 알림은 1-19
        val subs = listOf(sub(1, date(2026, 12, 20)))
        assertTrue(due(subs, at(2026, 12, 21, 9)).isEmpty())
    }

    // --- 말일 보정 ---

    @Test
    fun `31일 결제는 30일까지인 달에 30일 기준으로 29일에 알린다`() {
        val subs = listOf(sub(1, date(2027, 1, 31)))
        assertTrue(due(subs, at(2027, 4, 28, 23)).isEmpty())
        assertEquals(date(2027, 4, 30), due(subs, at(2027, 4, 29, 9)).single().billingDate)
    }

    @Test
    fun `2월 29일 연간 결제는 평년에 2월 28일 기준으로 27일에 알린다`() {
        val subs = listOf(sub(1, date(2024, 2, 29), YEARLY))
        assertTrue(due(subs, at(2027, 2, 26, 23)).isEmpty())
        assertEquals(date(2027, 2, 28), due(subs, at(2027, 2, 27, 9)).single().billingDate)
    }

    // --- 다음 확인 시각 ---

    @Test
    fun `다음 확인 시각은 가장 이른 알림 시각`() {
        val subs = listOf(sub(1, date(2026, 12, 25)), sub(2, date(2026, 12, 20)))
        assertEquals(at(2026, 12, 19, 9), ReminderPlanner.nextCheckTime(subs, oneDay, emptySet(), at(2026, 12, 16, 12)))
    }

    @Test
    fun `보낼 알림이 있으면 지금 확인한다`() {
        val subs = listOf(sub(1, date(2026, 12, 20)))
        val now = at(2026, 12, 19, 10)
        assertEquals(now, ReminderPlanner.nextCheckTime(subs, oneDay, emptySet(), now))
    }

    @Test
    fun `이번 결제를 처리했으면 그다음 결제의 알림 시각`() {
        val subs = listOf(sub(1, date(2026, 12, 20)))
        val handled = setOf(ReminderKey(1, date(2026, 12, 20)))
        assertEquals(at(2027, 1, 19, 9), ReminderPlanner.nextCheckTime(subs, oneDay, handled, at(2026, 12, 19, 9)))
    }

    @Test
    fun `매주 결제는 매주 알린다`() {
        val subs = listOf(sub(1, date(2026, 12, 1), WEEKLY))
        val three = oneDay.copy(lead = ReminderLead.THREE_DAYS)
        var handled = emptySet<ReminderKey>()
        val sent = mutableListOf<LocalDate>()
        var now = at(2026, 12, 2, 0)
        repeat(4) {
            now = ReminderPlanner.nextCheckTime(subs, three, handled, now)!!
            val reminders = ReminderPlanner.dueReminders(subs, three, handled, now)
            sent += reminders.map { it.billingDate }
            handled = handled + reminders.map { it.key }
        }
        assertEquals(listOf(date(2026, 12, 8), date(2026, 12, 15), date(2026, 12, 22), date(2026, 12, 29)), sent)
    }

    @Test
    fun `구독이 없으면 확인할 필요가 없다`() {
        assertNull(ReminderPlanner.nextCheckTime(emptyList(), oneDay, emptySet(), at(2026, 12, 16, 0)))
    }

    // --- 이미 지난 알림 / 정리 ---

    @Test
    fun `알림 시각이 이미 지난 결제만 고른다`() {
        val subs = listOf(sub(1, date(2026, 12, 17)), sub(2, date(2026, 12, 18)))
        assertEquals(
            setOf(ReminderKey(1, date(2026, 12, 17))),
            ReminderPlanner.alreadyPassed(subs, ReminderLead.ONE_DAY, at(2026, 12, 16, 10)),
        )
    }

    @Test
    fun `결제일이 지난 기록은 정리한다`() {
        val keys = setOf(ReminderKey(1, date(2026, 12, 15)), ReminderKey(2, date(2026, 12, 16)))
        assertEquals(setOf(ReminderKey(2, date(2026, 12, 16))), ReminderPlanner.prune(keys, date(2026, 12, 16)))
    }
}
