package dev.ywjang.subnote.domain.reminder

import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.SubscriptionDraft
import dev.ywjang.subnote.testing.FakeReminderNotifier
import dev.ywjang.subnote.testing.FakeReminderScheduler
import dev.ywjang.subnote.testing.FakeReminderStore
import dev.ywjang.subnote.testing.FakeSubscriptionRepository
import dev.ywjang.subnote.testing.MutableClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderCoordinatorTest {

    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0) = LocalDateTime.of(y, m, d, h, min)

    private val clock = MutableClock(at(2026, 12, 16, 12))
    private val raw = FakeSubscriptionRepository()
    private val store = FakeReminderStore()
    private val notifier = FakeReminderNotifier()
    private val scheduler = FakeReminderScheduler()
    private val coordinator = ReminderCoordinator(raw, store, notifier, scheduler, clock)

    /** 화면들이 쓰는 저장소. */
    private val repository = ReminderSyncingSubscriptionRepository(raw, coordinator)

    private suspend fun add(
        name: String,
        anchor: LocalDate,
        amount: Long = 10_000,
        cycle: BillingCycle = BillingCycle.MONTHLY,
    ): Long = repository.add(SubscriptionDraft(name, amount, cycle, anchor, paymentMethodLabel = "신한카드", memo = "비밀 메모"))

    /** 예약된 시각까지 시간을 보내고 알림 확인을 실행한다(작업이 깨어나는 것과 같다). */
    private suspend fun runScheduled() {
        clock.now = scheduler.scheduledAt ?: error("예약된 확인이 없다")
        coordinator.deliverDue()
    }

    @Test
    fun `구독을 추가하면 1일 전 9시로 알림이 예약되고 그때 알림이 온다`() = runTest {
        add("넷플릭스", date(2026, 12, 20), amount = 13_500)

        assertEquals(at(2026, 12, 19, 9), scheduler.scheduledAt)
        runScheduled()

        val shown = notifier.active.getValue(date(2026, 12, 20)).single()
        assertEquals("넷플릭스", shown.name)
        assertEquals(13_500L, shown.amountWon)
        assertEquals(1, notifier.alertCount)
    }

    @Test
    fun `같은 결제일 알림은 한 번만 온다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        runScheduled()
        coordinator.deliverDue()
        coordinator.onAppStart()
        coordinator.deliverDue()

        assertEquals(1, notifier.alertCount)
    }

    @Test
    fun `알림을 보낸 뒤 다음 결제 알림이 자동으로 예약된다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        runScheduled()

        assertEquals(at(2027, 1, 19, 9), scheduler.scheduledAt)
        runScheduled()
        assertEquals(2, notifier.alertCount)
        assertTrue(date(2027, 1, 20) in notifier.active)
    }

    @Test
    fun `같은 날 여러 구독은 하나로 묶인다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        add("유튜브 프리미엄", date(2026, 12, 20))
        add("멜론", date(2026, 12, 20))
        runScheduled()

        assertEquals(1, notifier.alertCount)
        assertEquals(listOf("넷플릭스", "유튜브 프리미엄", "멜론"), notifier.active.getValue(date(2026, 12, 20)).map { it.name })
    }

    @Test
    fun `알림 시각이 이미 지난 뒤 추가하면 이번 결제는 알리지 않고 다음 결제부터 알린다`() = runTest {
        clock.now = at(2026, 12, 19, 10)
        add("넷플릭스", date(2026, 12, 20))

        coordinator.deliverDue()
        assertEquals(0, notifier.alertCount)
        assertEquals(at(2027, 1, 19, 9), scheduler.scheduledAt)

        runScheduled()
        assertEquals(1, notifier.alertCount)
    }

    @Test
    fun `알림 시각 전에 추가하면 이번 결제부터 알린다`() = runTest {
        clock.now = at(2026, 12, 19, 8)
        add("넷플릭스", date(2026, 12, 20))
        runScheduled()
        assertEquals(1, notifier.alertCount)
    }

    @Test
    fun `알림 시각에 기기가 꺼져 있었으면 켜진 뒤 결제일 전이면 한 번 보낸다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        // 12-19 9시에 꺼져 있다가 12-20 07시에 켜져 작업이 실행됨
        clock.now = at(2026, 12, 20, 7)
        coordinator.deliverDue()

        assertEquals(1, notifier.alertCount)
    }

    @Test
    fun `결제일이 지난 뒤 켜지면 그 결제의 알림은 보내지 않는다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        clock.now = at(2026, 12, 21, 7)
        coordinator.deliverDue()

        assertEquals(0, notifier.alertCount)
        assertEquals(at(2027, 1, 19, 9), scheduler.scheduledAt)
    }

    @Test
    fun `알림에 결제 수단과 메모는 전달되지 않는다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        runScheduled()

        val text = notifier.history.joinToString { it.reminders.toString() }
        assertFalse(text.contains("신한카드"))
        assertFalse(text.contains("비밀 메모"))
    }

    // --- 수정 / 삭제 ---

    @Test
    fun `금액과 이름을 수정하면 이후 알림에 반영된다`() = runTest {
        val id = add("넷플릭스", date(2026, 12, 20), amount = 13_500)
        repository.update(raw.get(id)!!.copy(name = "넷플릭스 프리미엄", amountWon = 17_000))
        runScheduled()

        val shown = notifier.active.getValue(date(2026, 12, 20)).single()
        assertEquals("넷플릭스 프리미엄", shown.name)
        assertEquals(17_000L, shown.amountWon)
    }

    @Test
    fun `결제일을 수정하면 바뀐 날짜 기준으로 알린다`() = runTest {
        val id = add("넷플릭스", date(2026, 12, 20))
        repository.update(raw.get(id)!!.copy(billingAnchorDate = date(2026, 12, 25)))

        assertEquals(at(2026, 12, 24, 9), scheduler.scheduledAt)
        runScheduled()
        assertTrue(date(2026, 12, 25) in notifier.active)
    }

    @Test
    fun `이미 알린 결제일은 결제일이 그대로면 수정해도 다시 알리지 않는다`() = runTest {
        val id = add("넷플릭스", date(2026, 12, 20))
        runScheduled()
        repository.update(raw.get(id)!!.copy(amountWon = 20_000))
        coordinator.deliverDue()

        assertEquals(1, notifier.alertCount)
    }

    @Test
    fun `수정으로 바뀐 결제일의 알림 시각이 이미 지났으면 그 결제는 알리지 않는다`() = runTest {
        val id = add("넷플릭스", date(2026, 12, 25))
        clock.now = at(2026, 12, 19, 10)
        repository.update(raw.get(id)!!.copy(billingAnchorDate = date(2026, 12, 20)))
        coordinator.deliverDue()

        assertEquals(0, notifier.alertCount)
    }

    @Test
    fun `구독을 삭제하면 더 이상 알리지 않는다`() = runTest {
        val id = add("넷플릭스", date(2026, 12, 20))
        repository.delete(id)

        assertNull(scheduler.scheduledAt)
        clock.now = at(2026, 12, 19, 9)
        coordinator.deliverDue()
        assertEquals(0, notifier.alertCount)
    }

    @Test
    fun `삭제하면 떠 있던 단건 알림이 사라진다`() = runTest {
        val id = add("넷플릭스", date(2026, 12, 20))
        runScheduled()
        repository.delete(id)

        assertFalse(date(2026, 12, 20) in notifier.active)
    }

    @Test
    fun `삭제하면 묶음 알림에서 그 구독만 소리 없이 빠진다`() = runTest {
        val netflix = add("넷플릭스", date(2026, 12, 20))
        add("멜론", date(2026, 12, 20))
        runScheduled()
        repository.delete(netflix)

        assertEquals(listOf("멜론"), notifier.active.getValue(date(2026, 12, 20)).map { it.name })
        assertTrue(notifier.history.last().silently)
        assertEquals(1, notifier.alertCount)
    }

    @Test
    fun `사용자가 지운 알림은 삭제 때 다시 나타나지 않는다`() = runTest {
        val netflix = add("넷플릭스", date(2026, 12, 20))
        add("멜론", date(2026, 12, 20))
        runScheduled()
        notifier.dismiss(date(2026, 12, 20))
        repository.delete(netflix)

        assertFalse(date(2026, 12, 20) in notifier.active)
    }

    @Test
    fun `같은 결제일 알림이 떠 있으면 새 알림을 합쳐 묶는다`() = runTest {
        // 3일 전 설정으로 넷플릭스(12-20) 알림이 12-17에 와서 떠 있다.
        clock.now = at(2026, 12, 16, 12)
        coordinator.setLead(ReminderLead.THREE_DAYS)
        add("넷플릭스", date(2026, 12, 20))
        runScheduled()
        assertEquals(at(2026, 12, 17, 9), clock.now)

        // 1일 전으로 바꾼 뒤 같은 결제일의 멜론을 추가하면 12-19에 둘이 묶여 보인다.
        clock.now = at(2026, 12, 18, 12)
        coordinator.setLead(ReminderLead.ONE_DAY)
        add("멜론", date(2026, 12, 20))
        runScheduled()

        assertEquals(listOf("넷플릭스", "멜론"), notifier.active.getValue(date(2026, 12, 20)).map { it.name })
        assertEquals(2, notifier.alertCount)
    }

    @Test
    fun `알리지 않기로 한 구독은 묶음 알림에 끼지 않는다`() = runTest {
        clock.now = at(2026, 12, 16, 12)
        coordinator.setLead(ReminderLead.THREE_DAYS)
        add("넷플릭스", date(2026, 12, 20))
        runScheduled() // 12-17 9시 넷플릭스 알림이 떠 있음

        add("늦게 등록", date(2026, 12, 20)) // 알림 시각이 지난 뒤 등록 → 이번 결제는 알리지 않음
        clock.now = at(2026, 12, 18, 12)
        coordinator.setLead(ReminderLead.ONE_DAY)
        add("멜론", date(2026, 12, 20))
        runScheduled()

        assertEquals(listOf("넷플릭스", "멜론"), notifier.active.getValue(date(2026, 12, 20)).map { it.name })
    }

    // --- 설정 ---

    @Test
    fun `처음 설치한 상태는 켜짐 1일 전`() {
        assertEquals(ReminderSettings(enabled = true, lead = ReminderLead.ONE_DAY), ReminderSettings())
    }

    @Test
    fun `알림을 끄면 어떤 알림도 오지 않는다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        coordinator.setEnabled(false)

        assertNull(scheduler.scheduledAt)
        clock.now = at(2026, 12, 19, 9)
        coordinator.deliverDue()
        assertEquals(0, notifier.alertCount)
    }

    @Test
    fun `다시 켜면 그 뒤에 다가오는 결제부터 알린다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        add("멜론", date(2026, 12, 25))
        coordinator.setEnabled(false)
        clock.now = at(2026, 12, 19, 12)
        coordinator.setEnabled(true)
        coordinator.deliverDue()

        assertEquals(0, notifier.alertCount) // 넷플릭스 12-19 9시는 이미 지남
        assertEquals(at(2026, 12, 24, 9), scheduler.scheduledAt)
        runScheduled()
        assertEquals(listOf("멜론"), notifier.active.getValue(date(2026, 12, 25)).map { it.name })
    }

    @Test
    fun `시점을 3일 전으로 바꾸면 3일 전에 알린다`() = runTest {
        add("넷플릭스", date(2026, 12, 25))
        coordinator.setLead(ReminderLead.THREE_DAYS)

        assertEquals(at(2026, 12, 22, 9), scheduler.scheduledAt)
    }

    @Test
    fun `시점을 바꿔 이번 알림 시각이 이미 지났으면 그 결제는 알리지 않는다`() = runTest {
        add("넷플릭스", date(2026, 12, 18))
        clock.now = at(2026, 12, 16, 12)
        coordinator.setLead(ReminderLead.THREE_DAYS) // 12-15 9시 → 이미 지남

        coordinator.deliverDue()
        assertEquals(0, notifier.alertCount)
        assertEquals(at(2027, 1, 15, 9), scheduler.scheduledAt)
    }

    @Test
    fun `기기에서 알림이 꺼져 있으면 보내지 않고, 다시 켜도 지난 알림은 오지 않는다`() = runTest {
        add("넷플릭스", date(2026, 12, 20))
        notifier.enabled = false
        runScheduled()
        assertEquals(0, notifier.alertCount)

        notifier.enabled = true
        coordinator.deliverDue()
        assertEquals(0, notifier.alertCount)
    }

    // --- 첫 실행 / 권한 ---

    @Test
    fun `기능을 처음 켤 때 이미 지난 알림은 한꺼번에 오지 않는다`() = runTest {
        val firstRun = FakeReminderStore(isInitialized = false)
        val coordinator = ReminderCoordinator(raw, firstRun, notifier, scheduler, clock)
        raw.add(SubscriptionDraft("넷플릭스", 10_000, BillingCycle.MONTHLY, date(2026, 12, 17), null, null))
        clock.now = at(2026, 12, 16, 10)

        coordinator.onAppStart()
        coordinator.deliverDue()

        assertTrue(firstRun.isInitialized)
        assertEquals(0, notifier.alertCount)
    }

    @Test
    fun `첫 구독을 저장하면 알림 허락 요청을 띄울 상태가 된다`() = runTest {
        assertFalse(store.promptPending)
        add("넷플릭스", date(2026, 12, 20))
        assertTrue(store.promptPending)
    }

    @Test
    fun `이미 허락을 요청했으면 다시 띄우지 않는다`() = runTest {
        store.permissionRequested = true
        add("넷플릭스", date(2026, 12, 20))
        assertFalse(store.promptPending)
    }
}
