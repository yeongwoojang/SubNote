package dev.ywjang.subnote.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.ywjang.subnote.domain.billing.BillingCalculator
import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.reminder.ReminderStore
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class SubscriptionListItem(
    val id: Long,
    val name: String,
    val amountWon: Long,
    val cycle: BillingCycle,
    val nextBillingDate: LocalDate,
)

data class SubscriptionListUiState(
    val isLoading: Boolean = true,
    val items: List<SubscriptionListItem> = emptyList(),
    val dueTotalThisMonthWon: Long = 0L,
    /** 삭제 확인을 기다리는 항목. null이면 확인 창이 없다. */
    val pendingDelete: SubscriptionListItem? = null,
)

class SubscriptionListViewModel(
    private val repository: SubscriptionRepository,
    private val reminderStore: ReminderStore,
    private val clock: Clock,
) : ViewModel() {

    /** 첫 구독을 저장해 알림 허락을 요청해야 하는지(명세 003). */
    val showPermissionPrompt: StateFlow<Boolean> = reminderStore.permissionPromptPending.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    /** 허락 요청이 끝났다(허락·거부·나중에 무관). 다시 요청하지 않는다. */
    fun onPermissionPromptDone() {
        reminderStore.permissionRequested = true
        reminderStore.setPermissionPromptPending(false)
    }

    // 화면에 다시 돌아올 때마다 올려서, 날짜가 바뀌었으면 오늘 기준으로 다시 계산하게 한다.
    private val refreshTick = MutableStateFlow(0)
    private val pendingDeleteId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<SubscriptionListUiState> =
        combine(repository.observeAll(), refreshTick, pendingDeleteId) { subscriptions, _, deleteId ->
            val today = LocalDate.now(clock)
            val items = subscriptions
                .map {
                    SubscriptionListItem(
                        id = it.id,
                        name = it.name,
                        amountWon = it.amountWon,
                        cycle = it.cycle,
                        nextBillingDate = BillingCalculator.nextBillingDate(it, today),
                    )
                }
                .sortedWith(compareBy({ it.nextBillingDate }, { it.name }, { it.id }))
            SubscriptionListUiState(
                isLoading = false,
                items = items,
                dueTotalThisMonthWon = BillingCalculator.dueTotalThisMonth(subscriptions, today),
                pendingDelete = items.firstOrNull { it.id == deleteId },
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SubscriptionListUiState(),
        )

    fun refresh() {
        refreshTick.update { it + 1 }
    }

    /** 삭제 확인 창을 띄운다. 이것만으로는 아무것도 지우지 않는다. */
    fun requestDelete(id: Long) {
        pendingDeleteId.value = id
    }

    fun cancelDelete() {
        pendingDeleteId.value = null
    }

    fun confirmDelete() {
        val id = pendingDeleteId.value ?: return
        pendingDeleteId.value = null
        viewModelScope.launch { repository.delete(id) }
    }
}
