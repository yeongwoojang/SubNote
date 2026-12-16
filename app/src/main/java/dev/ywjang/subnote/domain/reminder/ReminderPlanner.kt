package dev.ywjang.subnote.domain.reminder

import dev.ywjang.subnote.domain.billing.BillingCalculator
import dev.ywjang.subnote.domain.model.Subscription
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 어떤 알림을 언제 보낼지 정하는 순수 함수들. "지금"은 인자로 받는다.
 *
 * 알림 시각은 (다음 결제일 - 알림 시점)의 오전 9시다. [handled]는 이미 보냈거나,
 * 보내지 않기로 한(알림 시각이 지난 뒤 등록·변경된) 결제일들이다.
 */
object ReminderPlanner {

    val REMINDER_TIME: LocalTime = LocalTime.of(9, 0)

    fun reminderTime(billingDate: LocalDate, lead: ReminderLead): LocalDateTime =
        BillingCalculator.daysBefore(billingDate, lead.daysBefore).atTime(REMINDER_TIME)

    /**
     * 지금 보내야 하는 알림. 다음 결제일이 아직 지나지 않았고, 알림 시각이 지났고,
     * 아직 처리하지 않은 것이다. 알림 시각에 기기가 꺼져 있었어도 결제일 전이면 여기에 들어간다.
     */
    fun dueReminders(
        subscriptions: List<Subscription>,
        settings: ReminderSettings,
        handled: Set<ReminderKey>,
        now: LocalDateTime,
    ): List<DueReminder> {
        if (!settings.enabled) return emptyList()
        val today = now.toLocalDate()
        return subscriptions.mapNotNull { subscription ->
            val billingDate = BillingCalculator.nextBillingDate(subscription, today)
            val key = ReminderKey(subscription.id, billingDate)
            if (key in handled || reminderTime(billingDate, settings.lead).isAfter(now)) {
                null
            } else {
                DueReminder(subscription.id, subscription.name, subscription.amountWon, billingDate)
            }
        }
    }

    /**
     * 다음에 알림을 확인해야 하는 시각. 지금 보낼 알림이 있으면 [now], 알림이 꺼져 있거나
     * 예정된 알림이 없으면 null.
     */
    fun nextCheckTime(
        subscriptions: List<Subscription>,
        settings: ReminderSettings,
        handled: Set<ReminderKey>,
        now: LocalDateTime,
    ): LocalDateTime? {
        if (!settings.enabled) return null
        val today = now.toLocalDate()
        return subscriptions.mapNotNull { subscription ->
            // 이번 결제일을 이미 처리했으면 그다음 결제일의 알림이 다음 후보다.
            val current = BillingCalculator.nextBillingDate(subscription, today)
            val billingDate = if (ReminderKey(subscription.id, current) in handled) {
                BillingCalculator.billingDateAfter(subscription, current)
            } else {
                current
            }
            val time = reminderTime(billingDate, settings.lead)
            if (time.isAfter(now)) time else now
        }.minOrNull()
    }

    /**
     * 알림 시각이 이미 지난 이번 결제일들. 구독을 등록하거나 결제일을 바꿨을 때, 알림을 켜거나
     * 시점을 바꿨을 때 이 결제들은 알리지 않고 그다음 결제부터 알린다.
     */
    fun alreadyPassed(
        subscriptions: List<Subscription>,
        lead: ReminderLead,
        now: LocalDateTime,
    ): Set<ReminderKey> {
        val today = now.toLocalDate()
        return subscriptions.mapNotNull { subscription ->
            val billingDate = BillingCalculator.nextBillingDate(subscription, today)
            if (reminderTime(billingDate, lead).isAfter(now)) null else ReminderKey(subscription.id, billingDate)
        }.toSet()
    }

    /** 결제일이 지난 기록은 더 이상 필요 없다. */
    fun prune(handled: Set<ReminderKey>, today: LocalDate): Set<ReminderKey> =
        handled.filterTo(mutableSetOf()) { !it.billingDate.isBefore(today) }
}
