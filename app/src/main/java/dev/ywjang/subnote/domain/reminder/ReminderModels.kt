package dev.ywjang.subnote.domain.reminder

import java.time.LocalDate

/** 결제일 며칠 전에 알릴지. 앱 전체에 하나만 적용한다. */
enum class ReminderLead(val daysBefore: Int) {
    SAME_DAY(0),
    ONE_DAY(1),
    THREE_DAYS(3),
}

data class ReminderSettings(
    val enabled: Boolean = true,
    val lead: ReminderLead = ReminderLead.ONE_DAY,
)

/** 구독 하나의 결제일 하나. 같은 키로는 알림을 한 번만 보낸다. */
data class ReminderKey(
    val subscriptionId: Long,
    val billingDate: LocalDate,
)

/** 지금 보내야 하는 알림 한 건. 결제 수단·메모는 일부러 담지 않는다. */
data class DueReminder(
    val subscriptionId: Long,
    val name: String,
    val amountWon: Long,
    val billingDate: LocalDate,
) {
    val key: ReminderKey get() = ReminderKey(subscriptionId, billingDate)
}
