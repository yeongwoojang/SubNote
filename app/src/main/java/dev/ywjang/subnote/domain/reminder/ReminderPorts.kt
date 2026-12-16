package dev.ywjang.subnote.domain.reminder

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalDateTime

/** 알림 설정과 알림 처리 기록을 기기에 저장한다. */
interface ReminderStore {
    val settings: StateFlow<ReminderSettings>
    fun saveSettings(settings: ReminderSettings)

    /** 이미 보냈거나 보내지 않기로 한 결제일. 같은 결제일은 두 번 알리지 않는다. */
    fun handledKeys(): Set<ReminderKey>
    fun saveHandledKeys(keys: Set<ReminderKey>)

    /** [handledKeys] 중 실제로 알림에 보여 준 것. 떠 있는 알림을 다시 만들 때 쓴다. */
    fun shownKeys(): Set<ReminderKey>
    fun saveShownKeys(keys: Set<ReminderKey>)

    /** 알림 처리 기록을 처음 만들었는지. 기능을 처음 켤 때 지난 알림이 한꺼번에 오지 않게 한다. */
    var isInitialized: Boolean

    /** 알림 허락을 이미 요청했는지(허락·거부 무관). 한 번만 요청한다. */
    var permissionRequested: Boolean

    /** 첫 구독을 저장해 알림 허락 요청을 띄워야 하는 상태인지. */
    val permissionPromptPending: Flow<Boolean>
    fun setPermissionPromptPending(pending: Boolean)
}

/** 기기 알림을 보여 준다. */
interface ReminderNotifier {
    /** 기기에서 이 앱의 알림을 보여 줄 수 있는지(권한·기기 설정). */
    fun canNotify(): Boolean

    /** [billingDate]에 대한 알림이 지금 알림 영역에 떠 있는지. */
    fun isShowing(billingDate: LocalDate): Boolean

    /**
     * [billingDate]에 대한 알림을 [reminders] 내용으로 보여 준다. 한 건이면 단건, 여러 건이면 묶음이다.
     * [silently]면 이미 떠 있는 알림을 소리 없이 고친다.
     */
    fun show(billingDate: LocalDate, reminders: List<DueReminder>, silently: Boolean)

    fun cancel(billingDate: LocalDate)
}

/** [at]에 알림 확인을 예약한다. 기기를 재부팅해도 유지돼야 한다. */
interface ReminderScheduler {
    fun scheduleAt(at: LocalDateTime)
    fun cancel()
}
