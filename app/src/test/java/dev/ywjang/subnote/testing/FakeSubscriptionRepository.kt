package dev.ywjang.subnote.testing

import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.model.SubscriptionDraft
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSubscriptionRepository(initial: List<Subscription> = emptyList()) : SubscriptionRepository {
    val items = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1

    override fun observeAll(): Flow<List<Subscription>> = items

    override suspend fun get(id: Long): Subscription? = items.value.firstOrNull { it.id == id }

    override suspend fun add(draft: SubscriptionDraft): Long {
        val id = nextId++
        items.update {
            it + Subscription(
                id = id,
                name = draft.name,
                amountWon = draft.amountWon,
                cycle = draft.cycle,
                billingAnchorDate = draft.billingAnchorDate,
                paymentMethodLabel = draft.paymentMethodLabel,
                memo = draft.memo,
            )
        }
        return id
    }

    override suspend fun update(subscription: Subscription) {
        items.update { list -> list.map { if (it.id == subscription.id) subscription else it } }
    }

    override suspend fun delete(id: Long) {
        items.update { list -> list.filterNot { it.id == id } }
    }
}
