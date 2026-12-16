package dev.ywjang.subnote.data.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ywjang.subnote.SubNoteApplication

/** 예약한 시각에 깨어나 보낼 알림을 보내고 다음 확인을 예약한다. */
class BillingReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        (applicationContext as SubNoteApplication).container.reminderCoordinator.deliverDue()
        return Result.success()
    }
}
