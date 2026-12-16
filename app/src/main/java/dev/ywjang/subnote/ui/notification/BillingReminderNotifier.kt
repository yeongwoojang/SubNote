package dev.ywjang.subnote.ui.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.ywjang.subnote.MainActivity
import dev.ywjang.subnote.R
import dev.ywjang.subnote.domain.billing.BillingCalculator
import dev.ywjang.subnote.domain.reminder.DueReminder
import dev.ywjang.subnote.domain.reminder.ReminderNotifier
import dev.ywjang.subnote.ui.format.groupedNumber
import java.time.Clock
import java.time.LocalDate

/**
 * 결제일 알림을 보여 준다(명세 003). 결제일 하나에 알림 하나를 쓰고, 여러 구독이면 묶는다.
 * 결제 수단·메모는 받지도 보여 주지도 않으며, 잠금 화면에는 일반 문구만 보인다.
 */
class BillingReminderNotifier(
    private val context: Context,
    private val clock: Clock,
) : ReminderNotifier {

    private val manager = NotificationManagerCompat.from(context)

    init {
        createChannel()
    }

    override fun canNotify(): Boolean {
        if (!hasPostPermission() || !manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannel(CHANNEL_ID)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun isShowing(billingDate: LocalDate): Boolean {
        val system = context.getSystemService(NotificationManager::class.java) ?: return false
        return system.activeNotifications.any { it.id == notificationId(billingDate) }
    }

    override fun show(billingDate: LocalDate, reminders: List<DueReminder>, silently: Boolean) {
        if (reminders.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val whenText = whenText(billingDate)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openListIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(silently)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion())

        if (reminders.size == 1) {
            builder
                .setContentTitle(whenText)
                .setContentText(line(reminders.single()))
        } else {
            val style = NotificationCompat.InboxStyle()
            reminders.forEach { style.addLine(line(it)) }
            builder
                .setContentTitle(context.getString(R.string.reminder_title_count, whenText, reminders.size))
                .setContentText(reminders.joinToString(", ") { it.name })
                .setStyle(style)
        }
        manager.notify(notificationId(billingDate), builder.build())
    }

    override fun cancel(billingDate: LocalDate) {
        manager.cancel(notificationId(billingDate))
    }

    private fun hasPostPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun whenText(billingDate: LocalDate): String =
        when (val days = BillingCalculator.daysUntil(billingDate, LocalDate.now(clock))) {
            0L -> context.getString(R.string.reminder_when_today)
            1L -> context.getString(R.string.reminder_when_tomorrow)
            else -> context.getString(R.string.reminder_when_days, days.coerceAtLeast(0L).toInt())
        }

    private fun line(reminder: DueReminder): String =
        context.getString(
            R.string.reminder_line,
            reminder.name,
            context.getString(R.string.amount_won, groupedNumber(reminder.amountWon)),
        )

    /** 잠금 화면에서 보이는 내용. 서비스명·금액을 넣지 않는다. */
    private fun publicVersion() = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_reminder)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText(context.getString(R.string.reminder_public_text))
        .build()

    private fun openListIntent(): PendingIntent {
        // 앱을 처음 화면(구독 목록)부터 연다.
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun notificationId(billingDate: LocalDate): Int = billingDate.toEpochDay().toInt()

    companion object {
        const val CHANNEL_ID = "billing_reminder"
    }
}
