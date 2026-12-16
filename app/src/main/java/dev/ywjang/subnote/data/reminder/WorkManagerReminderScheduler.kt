package dev.ywjang.subnote.data.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.ywjang.subnote.domain.reminder.ReminderScheduler
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * 다음 알림 확인을 한 번짜리 작업으로 예약한다. WorkManager가 재부팅 뒤에도 예약을 되살리고,
 * 기기가 꺼져 있어 놓친 작업은 켜진 뒤 실행한다.
 */
class WorkManagerReminderScheduler(
    private val context: Context,
    private val clock: Clock,
) : ReminderScheduler {

    private val workManager get() = WorkManager.getInstance(context)

    override fun scheduleAt(at: LocalDateTime) {
        val delay = Duration.between(LocalDateTime.now(clock), at).coerceAtLeast(Duration.ZERO)
        val request = OneTimeWorkRequestBuilder<BillingReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    private companion object {
        const val WORK_NAME = "billing-reminder"
    }
}
