package dev.ywjang.subnote.domain.reminder

import dev.ywjang.subnote.domain.billing.BillingCalculator
import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 결제일 알림의 흐름을 맡는다(명세 003): 알림 보내기, 다음 확인 예약, 구독·설정이 바뀔 때 맞추기.
 *
 * [subscriptions]는 알림과 무관한 원본 저장소여야 한다.
 */
class ReminderCoordinator(
    private val subscriptions: SubscriptionRepository,
    private val store: ReminderStore,
    private val notifier: ReminderNotifier,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    val settings: StateFlow<ReminderSettings> get() = store.settings

    private fun now(): LocalDateTime = LocalDateTime.now(clock)

    /** 앱이 시작될 때. 처음이면 이미 지난 알림을 건너뛰고, 다음 확인을 다시 예약한다. */
    suspend fun onAppStart() = mutex.withLock {
        if (!store.isInitialized) {
            markPassedAsHandled(allSubscriptions())
            store.isInitialized = true
        }
        reschedule()
    }

    /** 예약한 시각이 되면 불린다. 보낼 알림을 보내고 다음 확인을 예약한다. */
    suspend fun deliverDue() = mutex.withLock {
        val now = now()
        val handled = ReminderPlanner.prune(store.handledKeys(), now.toLocalDate())
        val due = ReminderPlanner.dueReminders(allSubscriptions(), store.settings.value, handled, now)

        // 기기에서 알림이 꺼져 있으면 보내지 않고 처리한 것으로 둔다. 다시 켜면 이후 결제부터 알린다.
        if (due.isNotEmpty() && notifier.canNotify()) {
            val shownKeys = store.shownKeys()
            due.groupBy { it.billingDate }.forEach { (billingDate, reminders) ->
                // 같은 결제일 알림이 이미 떠 있으면 그 내용에 더해 하나로 묶는다.
                val alreadyShown = if (notifier.isShowing(billingDate)) remindersFor(billingDate, shownKeys) else emptyList()
                notifier.show(billingDate, alreadyShown + reminders, silently = false)
            }
            store.saveShownKeys(shownKeys + due.map { it.key })
        }
        store.saveHandledKeys(handled + due.map { it.key })
        reschedule()
    }

    suspend fun onSubscriptionAdded(subscription: Subscription) = mutex.withLock {
        markPassedAsHandled(listOf(subscription))
        if (!store.permissionRequested) store.setPermissionPromptPending(true)
        reschedule()
    }

    suspend fun onSubscriptionUpdated(before: Subscription, after: Subscription) = mutex.withLock {
        val billingChanged = before.cycle != after.cycle || before.billingAnchorDate != after.billingAnchorDate
        if (billingChanged) markPassedAsHandled(listOf(after))
        reschedule()
    }

    /** [deleted]는 삭제 전 구독. 이미 떠 있는 알림에서도 뺀다. */
    suspend fun onSubscriptionDeleted(deleted: Subscription) = mutex.withLock {
        val today = now().toLocalDate()
        val billingDate = BillingCalculator.nextBillingDate(deleted, today)
        // 삭제한 구독의 기록은 지운다(같은 id가 다시 쓰여도 알림이 막히지 않게).
        store.saveHandledKeys(store.handledKeys().filterTo(mutableSetOf()) { it.subscriptionId != deleted.id })
        val shownKeys = store.shownKeys().filterTo(mutableSetOf()) { it.subscriptionId != deleted.id }
        store.saveShownKeys(shownKeys)

        if (notifier.isShowing(billingDate)) {
            val remaining = remindersFor(billingDate, shownKeys)
            if (remaining.isEmpty()) {
                notifier.cancel(billingDate)
            } else {
                notifier.show(billingDate, remaining, silently = true)
            }
        }
        reschedule()
    }

    suspend fun setEnabled(enabled: Boolean) = mutex.withLock {
        val current = store.settings.value
        if (current.enabled == enabled) return@withLock
        // 다시 켜면 그 뒤에 다가오는 결제일부터 알린다.
        if (enabled) markPassedAsHandled(allSubscriptions(), current.lead)
        store.saveSettings(current.copy(enabled = enabled))
        reschedule()
    }

    suspend fun setLead(lead: ReminderLead) = mutex.withLock {
        val current = store.settings.value
        if (current.lead == lead) return@withLock
        // 바꾼 시점으로 이번 결제의 알림 시각이 이미 지났으면 그 결제는 알리지 않는다.
        markPassedAsHandled(allSubscriptions(), lead)
        store.saveSettings(current.copy(lead = lead))
        reschedule()
    }

    private suspend fun allSubscriptions(): List<Subscription> = subscriptions.observeAll().first()

    private fun markPassedAsHandled(
        targets: List<Subscription>,
        lead: ReminderLead = store.settings.value.lead,
    ) {
        val passed = ReminderPlanner.alreadyPassed(targets, lead, now())
        if (passed.isNotEmpty()) store.saveHandledKeys(store.handledKeys() + passed)
    }

    /** [billingDate]에 대해 이미 알린 구독들을 지금 내용(이름·금액)으로. */
    private suspend fun remindersFor(
        billingDate: LocalDate,
        shownKeys: Set<ReminderKey>,
    ): List<DueReminder> {
        val ids = shownKeys.filter { it.billingDate == billingDate }.map { it.subscriptionId }.toSet()
        return allSubscriptions()
            .filter { it.id in ids }
            .map { DueReminder(it.id, it.name, it.amountWon, billingDate) }
    }

    private suspend fun reschedule() {
        val now = now()
        val handled = ReminderPlanner.prune(store.handledKeys(), now.toLocalDate())
        store.saveHandledKeys(handled)
        store.saveShownKeys(ReminderPlanner.prune(store.shownKeys(), now.toLocalDate()))
        val next = ReminderPlanner.nextCheckTime(allSubscriptions(), store.settings.value, handled, now)
        if (next == null) scheduler.cancel() else scheduler.scheduleAt(next)
    }
}
