package dev.ywjang.subnote

import android.content.Context
import dev.ywjang.subnote.data.RoomSubscriptionRepository
import dev.ywjang.subnote.data.catalog.AssetServiceCatalog
import dev.ywjang.subnote.data.local.SubNoteDatabase
import dev.ywjang.subnote.data.reminder.SharedPreferencesReminderStore
import dev.ywjang.subnote.data.reminder.WorkManagerReminderScheduler
import dev.ywjang.subnote.domain.catalog.ServiceCatalog
import dev.ywjang.subnote.domain.reminder.ReminderCoordinator
import dev.ywjang.subnote.domain.reminder.ReminderStore
import dev.ywjang.subnote.domain.reminder.ReminderSyncingSubscriptionRepository
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import dev.ywjang.subnote.ui.notification.BillingReminderNotifier
import java.time.Clock

/** 앱 전체에서 공유하는 의존성. */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val clock: Clock = Clock.systemDefaultZone()

    private val database: SubNoteDatabase by lazy { SubNoteDatabase.build(appContext) }

    /** 알림과 무관한 원본 저장소. 알림 조율기만 직접 쓴다. */
    private val roomSubscriptionRepository by lazy { RoomSubscriptionRepository(database.subscriptionDao()) }

    val reminderStore: ReminderStore by lazy { SharedPreferencesReminderStore(appContext) }

    val reminderCoordinator: ReminderCoordinator by lazy {
        ReminderCoordinator(
            subscriptions = roomSubscriptionRepository,
            store = reminderStore,
            notifier = BillingReminderNotifier(appContext, clock),
            scheduler = WorkManagerReminderScheduler(appContext, clock),
            clock = clock,
        )
    }

    /** 화면들이 쓰는 저장소. 구독을 저장·삭제하면 알림도 맞춘다. */
    val subscriptionRepository: SubscriptionRepository by lazy {
        ReminderSyncingSubscriptionRepository(roomSubscriptionRepository, reminderCoordinator)
    }

    val serviceCatalog: ServiceCatalog by lazy { AssetServiceCatalog(appContext) }
}
