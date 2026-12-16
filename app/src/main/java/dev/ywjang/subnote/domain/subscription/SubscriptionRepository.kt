package dev.ywjang.subnote.domain.subscription

import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.model.SubscriptionDraft
import kotlinx.coroutines.flow.Flow

interface SubscriptionRepository {
    fun observeAll(): Flow<List<Subscription>>
    suspend fun get(id: Long): Subscription?
    suspend fun add(draft: SubscriptionDraft): Long
    suspend fun update(subscription: Subscription)
    suspend fun delete(id: Long)
}
