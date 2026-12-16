package dev.ywjang.subnote.data

import dev.ywjang.subnote.data.local.SubscriptionDao
import dev.ywjang.subnote.data.local.SubscriptionEntity
import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.model.SubscriptionDraft
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class RoomSubscriptionRepository(
    private val dao: SubscriptionDao,
) : SubscriptionRepository {

    override fun observeAll(): Flow<List<Subscription>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun get(id: Long): Subscription? = dao.getById(id)?.toDomain()

    override suspend fun add(draft: SubscriptionDraft): Long =
        dao.insert(
            SubscriptionEntity(
                name = draft.name,
                amountWon = draft.amountWon,
                cycle = draft.cycle.name,
                billingAnchorEpochDay = draft.billingAnchorDate.toEpochDay(),
                paymentMethodLabel = draft.paymentMethodLabel,
                memo = draft.memo,
            ),
        )

    override suspend fun update(subscription: Subscription) {
        dao.update(subscription.toEntity())
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }
}

private fun SubscriptionEntity.toDomain() = Subscription(
    id = id,
    name = name,
    amountWon = amountWon,
    cycle = BillingCycle.valueOf(cycle),
    billingAnchorDate = LocalDate.ofEpochDay(billingAnchorEpochDay),
    paymentMethodLabel = paymentMethodLabel,
    memo = memo,
)

private fun Subscription.toEntity() = SubscriptionEntity(
    id = id,
    name = name,
    amountWon = amountWon,
    cycle = cycle.name,
    billingAnchorEpochDay = billingAnchorDate.toEpochDay(),
    paymentMethodLabel = paymentMethodLabel,
    memo = memo,
)
