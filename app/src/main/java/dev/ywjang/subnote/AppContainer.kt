package dev.ywjang.subnote

import android.content.Context
import dev.ywjang.subnote.data.RoomSubscriptionRepository
import dev.ywjang.subnote.data.catalog.AssetServiceCatalog
import dev.ywjang.subnote.data.local.SubNoteDatabase
import dev.ywjang.subnote.domain.catalog.ServiceCatalog
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import java.time.Clock

/** 앱 전체에서 공유하는 의존성. */
class AppContainer(context: Context) {
    val clock: Clock = Clock.systemDefaultZone()

    private val database: SubNoteDatabase by lazy { SubNoteDatabase.build(context) }

    val subscriptionRepository: SubscriptionRepository by lazy {
        RoomSubscriptionRepository(database.subscriptionDao())
    }

    val serviceCatalog: ServiceCatalog by lazy { AssetServiceCatalog(context.applicationContext) }
}
