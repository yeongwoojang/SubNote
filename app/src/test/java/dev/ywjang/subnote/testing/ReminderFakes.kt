package dev.ywjang.subnote.testing

import dev.ywjang.subnote.domain.reminder.DueReminder
import dev.ywjang.subnote.domain.reminder.ReminderKey
import dev.ywjang.subnote.domain.reminder.ReminderNotifier
import dev.ywjang.subnote.domain.reminder.ReminderScheduler
import dev.ywjang.subnote.domain.reminder.ReminderSettings
import dev.ywjang.subnote.domain.reminder.ReminderStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalDateTime

class FakeReminderStore(
    settings: ReminderSettings = ReminderSettings(),
    override var isInitialized: Boolean = true,
) : ReminderStore {
    private val _settings = MutableStateFlow(settings)
    override val settings: StateFlow<ReminderSettings> = _settings
    override fun saveSettings(settings: ReminderSettings) {
        _settings.value = settings
    }

    var handled: Set<ReminderKey> = emptySet()
    override fun handledKeys() = handled
    override fun saveHandledKeys(keys: Set<ReminderKey>) {
        handled = keys
    }

    var shown: Set<ReminderKey> = emptySet()
    override fun shownKeys() = shown
    override fun saveShownKeys(keys: Set<ReminderKey>) {
        shown = keys
    }

    override var permissionRequested: Boolean = false

    private val _promptPending = MutableStateFlow(false)
    override val permissionPromptPending: Flow<Boolean> = _promptPending
    val promptPending: Boolean get() = _promptPending.value
    override fun setPermissionPromptPending(pending: Boolean) {
        _promptPending.value = pending
    }
}

/** 알림 영역을 흉내 낸다. 결제일마다 알림 하나. */
class FakeReminderNotifier(var enabled: Boolean = true) : ReminderNotifier {
    data class Shown(val billingDate: LocalDate, val reminders: List<DueReminder>, val silently: Boolean)

    /** 지금 떠 있는 알림. */
    val active = mutableMapOf<LocalDate, List<DueReminder>>()

    /** 지금까지 보여 준 기록(소리 있는 것과 없는 것 모두). */
    val history = mutableListOf<Shown>()

    /** 소리와 함께 새로 온 알림 수. */
    val alertCount: Int get() = history.count { !it.silently }

    override fun canNotify() = enabled
    override fun isShowing(billingDate: LocalDate) = billingDate in active
    override fun show(billingDate: LocalDate, reminders: List<DueReminder>, silently: Boolean) {
        active[billingDate] = reminders
        history += Shown(billingDate, reminders, silently)
    }

    override fun cancel(billingDate: LocalDate) {
        active.remove(billingDate)
    }

    /** 사용자가 알림을 누르거나 밀어서 지운 경우. */
    fun dismiss(billingDate: LocalDate) {
        active.remove(billingDate)
    }
}

class FakeReminderScheduler : ReminderScheduler {
    var scheduledAt: LocalDateTime? = null
    override fun scheduleAt(at: LocalDateTime) {
        scheduledAt = at
    }

    override fun cancel() {
        scheduledAt = null
    }
}
