package dev.ywjang.subnote.domain.reminder

import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.model.SubscriptionDraft
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import kotlinx.coroutines.flow.Flow

/** 구독을 저장·삭제할 때마다 알림을 맞춘다. 화면들은 이 저장소만 쓰면 된다. */
class ReminderSyncingSubscriptionRepository(
    private val delegate: SubscriptionRepository,
    private val reminders: ReminderCoordinator,
) : SubscriptionRepository {

    override fun observeAll(): Flow<List<Subscription>> = delegate.observeAll()

    override suspend fun get(id: Long): Subscription? = delegate.get(id)

    override suspend fun add(draft: SubscriptionDraft): Long {
        val id = delegate.add(draft)
        delegate.get(id)?.let { reminders.onSubscriptionAdded(it) }
        return id
    }

    override suspend fun update(subscription: Subscription) {
        val before = delegate.get(subscription.id)
        delegate.update(subscription)
        if (before != null) reminders.onSubscriptionUpdated(before, subscription)
    }

    override suspend fun delete(id: Long) {
        val before = delegate.get(id)
        delegate.delete(id)
        if (before != null) reminders.onSubscriptionDeleted(before)
    }
}
