package dev.ywjang.subnote.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.ywjang.subnote.domain.billing.BillingCalculator
import dev.ywjang.subnote.domain.catalog.CatalogSearch
import dev.ywjang.subnote.domain.catalog.CatalogService
import dev.ywjang.subnote.domain.catalog.ServiceCatalog
import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.subscription.InputError
import dev.ywjang.subnote.domain.subscription.SubscriptionInput
import dev.ywjang.subnote.domain.subscription.SubscriptionInputValidator
import dev.ywjang.subnote.domain.subscription.SubscriptionRepository
import dev.ywjang.subnote.domain.subscription.ValidationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class SubscriptionEditUiState(
    val isEditing: Boolean,
    val isLoading: Boolean = isEditing,
    val name: String = "",
    /** 서비스명 입력값과 일치하는 카탈로그 후보. 비어 있으면 후보 목록을 보여주지 않는다. */
    val nameSuggestions: List<String> = emptyList(),
    val amountText: String = "",
    val cycle: BillingCycle? = null,
    val billingDate: LocalDate? = null,
    val paymentMethodLabel: String = "",
    val memo: String = "",
    val errors: Set<InputError> = emptySet(),
    val isSaving: Boolean = false,
    /** 저장을 마쳤거나 수정할 구독이 없어 화면을 닫아야 한다. */
    val isFinished: Boolean = false,
)

/**
 * 등록과 수정을 함께 맡는다. [subscriptionId]가 null이면 등록이다.
 */
class SubscriptionEditViewModel(
    private val repository: SubscriptionRepository,
    private val catalog: ServiceCatalog,
    private val clock: Clock,
    private val subscriptionId: Long?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubscriptionEditUiState(isEditing = subscriptionId != null))
    val uiState: StateFlow<SubscriptionEditUiState> = _uiState.asStateFlow()

    private var original: Subscription? = null
    private var originalShownDate: LocalDate? = null
    private var catalogServices: List<CatalogService> = emptyList()

    init {
        viewModelScope.launch {
            // 카탈로그를 못 읽어도 직접 입력으로 등록할 수 있어야 하므로 후보 없이 계속한다.
            catalogServices = runCatching { catalog.services() }.getOrDefault(emptyList())
        }
        if (subscriptionId != null) load(subscriptionId)
    }

    private fun load(id: Long) {
        viewModelScope.launch {
            val subscription = repository.get(id)
            if (subscription == null) {
                _uiState.update { it.copy(isLoading = false, isFinished = true) }
                return@launch
            }
            // 결제 기준일이 아니라 오늘 기준의 다음 결제일을 보여준다.
            val shownDate = BillingCalculator.nextBillingDate(subscription, LocalDate.now(clock))
            original = subscription
            originalShownDate = shownDate
            _uiState.update {
                it.copy(
                    isLoading = false,
                    name = subscription.name,
                    amountText = subscription.amountWon.toString(),
                    cycle = subscription.cycle,
                    billingDate = shownDate,
                    paymentMethodLabel = subscription.paymentMethodLabel.orEmpty(),
                    memo = subscription.memo.orEmpty(),
                )
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update {
        it.copy(
            name = value,
            nameSuggestions = CatalogSearch.suggest(catalogServices, value),
            errors = it.errors - InputError.NAME_BLANK,
        )
    }

    /** 후보를 고르면 서비스명만 채운다. 금액·결제 주기는 요금제마다 달라 건드리지 않는다. */
    fun onNameSuggestionSelect(name: String) = _uiState.update {
        it.copy(name = name, nameSuggestions = emptyList(), errors = it.errors - InputError.NAME_BLANK)
    }

    fun dismissNameSuggestions() = _uiState.update { it.copy(nameSuggestions = emptyList()) }

    fun onAmountChange(value: String) = _uiState.update {
        it.copy(amountText = value, errors = it.errors - AMOUNT_ERRORS)
    }

    fun onCycleChange(value: BillingCycle) = _uiState.update {
        it.copy(cycle = value, errors = it.errors - InputError.CYCLE_MISSING)
    }

    fun onBillingDateChange(value: LocalDate) = _uiState.update {
        it.copy(billingDate = value, errors = it.errors - InputError.DATE_MISSING)
    }

    fun onPaymentMethodLabelChange(value: String) = _uiState.update { it.copy(paymentMethodLabel = value) }

    fun onMemoChange(value: String) = _uiState.update { it.copy(memo = value) }

    fun save() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving || state.isFinished) return

        val result = SubscriptionInputValidator.validate(
            SubscriptionInput(
                name = state.name,
                amountText = state.amountText,
                cycle = state.cycle,
                billingDate = state.billingDate,
                paymentMethodLabel = state.paymentMethodLabel,
                memo = state.memo,
            ),
        )
        when (result) {
            is ValidationResult.Invalid -> _uiState.update { it.copy(errors = result.errors) }
            is ValidationResult.Valid -> {
                _uiState.update { it.copy(errors = emptySet(), isSaving = true) }
                viewModelScope.launch {
                    val draft = result.draft
                    val existing = original
                    if (existing == null) {
                        repository.add(draft)
                    } else {
                        // 날짜와 주기를 그대로 두었다면 원래 기준일을 유지한다. 그래야 31일 결제가
                        // 짧은 달에 말일로 보였다고 해서 다음 달부터 그 날짜로 바뀌지 않는다.
                        val keepAnchor = draft.cycle == existing.cycle &&
                            draft.billingAnchorDate == originalShownDate
                        repository.update(
                            existing.copy(
                                name = draft.name,
                                amountWon = draft.amountWon,
                                cycle = draft.cycle,
                                billingAnchorDate = if (keepAnchor) existing.billingAnchorDate else draft.billingAnchorDate,
                                paymentMethodLabel = draft.paymentMethodLabel,
                                memo = draft.memo,
                            ),
                        )
                    }
                    _uiState.update { it.copy(isSaving = false, isFinished = true) }
                }
            }
        }
    }

    private companion object {
        val AMOUNT_ERRORS = setOf(
            InputError.AMOUNT_BLANK,
            InputError.AMOUNT_HAS_DECIMAL,
            InputError.AMOUNT_NOT_NUMBER,
            InputError.AMOUNT_NOT_POSITIVE,
            InputError.AMOUNT_TOO_LARGE,
        )
    }
}
