package dev.ywjang.subnote.ui.edit

import dev.ywjang.subnote.domain.catalog.CatalogService
import dev.ywjang.subnote.domain.catalog.ServiceCatalog
import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.subscription.InputError
import dev.ywjang.subnote.testing.FakeServiceCatalog
import dev.ywjang.subnote.testing.FakeSubscriptionRepository
import dev.ywjang.subnote.testing.MainDispatcherRule
import dev.ywjang.subnote.testing.MutableClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class SubscriptionEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = MutableClock(LocalDate.of(2026, 12, 16))

    private val catalog = FakeServiceCatalog(
        listOf(
            CatalogService("넷플릭스", listOf("Netflix")),
            CatalogService("유튜브 프리미엄", listOf("YouTube Premium")),
            CatalogService("유튜브 뮤직", listOf("YouTube Music")),
        ),
    )

    private fun newViewModel(
        repo: FakeSubscriptionRepository,
        subscriptionId: Long?,
        serviceCatalog: ServiceCatalog = catalog,
    ) = SubscriptionEditViewModel(repo, serviceCatalog, clock, subscriptionId)

    private val netflix = Subscription(
        id = 7,
        name = "넷플릭스",
        amountWon = 17_000,
        cycle = BillingCycle.MONTHLY,
        billingAnchorDate = LocalDate.of(2026, 12, 20),
        paymentMethodLabel = "신한카드",
        memo = "가족 공유",
    )

    private fun SubscriptionEditViewModel.fillValid() {
        onNameChange("유튜브 프리미엄")
        onAmountChange("14900")
        onCycleChange(BillingCycle.MONTHLY)
        onBillingDateChange(LocalDate.of(2026, 12, 25))
    }

    @Test
    fun `필수 항목을 채워 저장하면 새 구독이 추가되고 화면이 닫힌다`() {
        val repo = FakeSubscriptionRepository()
        val viewModel = newViewModel(repo, subscriptionId = null)

        viewModel.fillValid()
        viewModel.save()

        val saved = repo.items.value.single()
        assertEquals("유튜브 프리미엄", saved.name)
        assertEquals(14_900L, saved.amountWon)
        assertEquals(LocalDate.of(2026, 12, 25), saved.billingAnchorDate)
        assertTrue(viewModel.uiState.value.isFinished)
    }

    @Test
    fun `빈 입력으로 저장하면 저장되지 않고 오류를 알려준다`() {
        val repo = FakeSubscriptionRepository()
        val viewModel = newViewModel(repo, subscriptionId = null)

        viewModel.save()

        assertTrue(repo.items.value.isEmpty())
        val state = viewModel.uiState.value
        assertFalse(state.isFinished)
        assertEquals(
            setOf(InputError.NAME_BLANK, InputError.AMOUNT_BLANK, InputError.CYCLE_MISSING, InputError.DATE_MISSING),
            state.errors,
        )
    }

    @Test
    fun `금액에 소수점이 있으면 저장되지 않는다`() {
        val repo = FakeSubscriptionRepository()
        val viewModel = newViewModel(repo, subscriptionId = null)

        viewModel.fillValid()
        viewModel.onAmountChange("14900.5")
        viewModel.save()

        assertTrue(repo.items.value.isEmpty())
        assertEquals(setOf(InputError.AMOUNT_HAS_DECIMAL), viewModel.uiState.value.errors)
    }

    @Test
    fun `항목을 고치면 그 항목의 오류가 사라진다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(), subscriptionId = null)
        viewModel.save()

        viewModel.onNameChange("넷플릭스")

        assertFalse(InputError.NAME_BLANK in viewModel.uiState.value.errors)
        assertTrue(InputError.AMOUNT_BLANK in viewModel.uiState.value.errors)
    }

    @Test
    fun `수정 화면은 기존 값으로 채워진다`() {
        val repo = FakeSubscriptionRepository(listOf(netflix))
        val viewModel = newViewModel(repo, subscriptionId = 7)

        val state = viewModel.uiState.value
        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertEquals("넷플릭스", state.name)
        assertEquals("17000", state.amountText)
        assertEquals(BillingCycle.MONTHLY, state.cycle)
        assertEquals(LocalDate.of(2026, 12, 20), state.billingDate)
        assertEquals("신한카드", state.paymentMethodLabel)
        assertEquals("가족 공유", state.memo)
    }

    @Test
    fun `수정 화면의 결제일은 오늘 기준 다음 결제일`() {
        val old = netflix.copy(billingAnchorDate = LocalDate.of(2026, 1, 20))
        val viewModel = newViewModel(FakeSubscriptionRepository(listOf(old)), subscriptionId = 7)
        assertEquals(LocalDate.of(2026, 12, 20), viewModel.uiState.value.billingDate)
    }

    @Test
    fun `수정 후 저장하면 같은 항목이 갱신되고 중복이 생기지 않는다`() {
        val repo = FakeSubscriptionRepository(listOf(netflix))
        val viewModel = newViewModel(repo, subscriptionId = 7)

        viewModel.onAmountChange("13500")
        viewModel.onPaymentMethodLabelChange("")
        viewModel.save()

        val saved = repo.items.value.single()
        assertEquals(7L, saved.id)
        assertEquals(13_500L, saved.amountWon)
        assertEquals(null, saved.paymentMethodLabel)
        assertTrue(viewModel.uiState.value.isFinished)
    }

    @Test
    fun `날짜와 주기를 그대로 두고 수정하면 31일 결제 기준일이 유지된다`() {
        clock.today = LocalDate.of(2027, 2, 10)
        val day31 = netflix.copy(billingAnchorDate = LocalDate.of(2027, 1, 31))
        val repo = FakeSubscriptionRepository(listOf(day31))
        val viewModel = newViewModel(repo, subscriptionId = 7)
        assertEquals(LocalDate.of(2027, 2, 28), viewModel.uiState.value.billingDate)

        viewModel.onAmountChange("20000")
        viewModel.save()

        assertEquals(LocalDate.of(2027, 1, 31), repo.items.value.single().billingAnchorDate)
    }

    @Test
    fun `날짜를 바꾸면 새 날짜가 기준일이 된다`() {
        val repo = FakeSubscriptionRepository(listOf(netflix))
        val viewModel = newViewModel(repo, subscriptionId = 7)

        viewModel.onBillingDateChange(LocalDate.of(2026, 12, 28))
        viewModel.save()

        assertEquals(LocalDate.of(2026, 12, 28), repo.items.value.single().billingAnchorDate)
    }

    @Test
    fun `주기를 바꾸면 화면에 보인 날짜가 새 기준일이 된다`() {
        clock.today = LocalDate.of(2027, 2, 10)
        val day31 = netflix.copy(billingAnchorDate = LocalDate.of(2027, 1, 31))
        val repo = FakeSubscriptionRepository(listOf(day31))
        val viewModel = newViewModel(repo, subscriptionId = 7)

        viewModel.onCycleChange(BillingCycle.WEEKLY)
        viewModel.save()

        val saved = repo.items.value.single()
        assertEquals(BillingCycle.WEEKLY, saved.cycle)
        assertEquals(LocalDate.of(2027, 2, 28), saved.billingAnchorDate)
    }

    @Test
    fun `수정할 구독이 없으면 화면을 닫는다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(), subscriptionId = 99)
        assertTrue(viewModel.uiState.value.isFinished)
    }

    // --- 명세 002: 서비스 카탈로그 ---

    @Test
    fun `서비스명을 입력하면 일치하는 카탈로그 후보가 보인다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(), subscriptionId = null)

        viewModel.onNameChange("유튜")

        assertEquals(listOf("유튜브 프리미엄", "유튜브 뮤직"), viewModel.uiState.value.nameSuggestions)
    }

    @Test
    fun `서비스명을 지우면 후보가 사라진다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(), subscriptionId = null)
        viewModel.onNameChange("유튜")

        viewModel.onNameChange("")

        assertTrue(viewModel.uiState.value.nameSuggestions.isEmpty())
    }

    @Test
    fun `후보를 고르면 서비스명만 채워지고 금액과 주기는 채워지지 않는다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(), subscriptionId = null)
        viewModel.onNameChange("net")

        viewModel.onNameSuggestionSelect("넷플릭스")

        val state = viewModel.uiState.value
        assertEquals("넷플릭스", state.name)
        assertTrue(state.nameSuggestions.isEmpty())
        assertEquals("", state.amountText)
        assertEquals(null, state.cycle)
        assertEquals(null, state.billingDate)
    }

    @Test
    fun `후보를 골라도 이미 입력한 금액과 주기는 그대로다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(), subscriptionId = null)
        viewModel.onAmountChange("9900")
        viewModel.onCycleChange(BillingCycle.YEARLY)
        viewModel.onNameChange("넷")

        viewModel.onNameSuggestionSelect("넷플릭스")

        assertEquals("9900", viewModel.uiState.value.amountText)
        assertEquals(BillingCycle.YEARLY, viewModel.uiState.value.cycle)
    }

    @Test
    fun `후보를 골라 등록하면 그 이름으로 저장된다`() {
        val repo = FakeSubscriptionRepository()
        val viewModel = newViewModel(repo, subscriptionId = null)
        viewModel.fillValid()
        viewModel.onNameChange("넷")
        viewModel.onNameSuggestionSelect("넷플릭스")

        viewModel.save()

        assertEquals("넷플릭스", repo.items.value.single().name)
    }

    @Test
    fun `후보를 고르지 않으면 입력한 글자 그대로 등록된다`() {
        val repo = FakeSubscriptionRepository()
        val viewModel = newViewModel(repo, subscriptionId = null)
        viewModel.fillValid()
        viewModel.onNameChange("넷플")

        viewModel.save()

        assertEquals("넷플", repo.items.value.single().name)
    }

    @Test
    fun `카탈로그에 없는 이름도 등록된다`() {
        val repo = FakeSubscriptionRepository()
        val viewModel = newViewModel(repo, subscriptionId = null)
        viewModel.fillValid()
        viewModel.onNameChange("동네 헬스장")

        assertTrue(viewModel.uiState.value.nameSuggestions.isEmpty())
        viewModel.save()

        assertEquals("동네 헬스장", repo.items.value.single().name)
    }

    @Test
    fun `후보 목록을 닫으면 사라지고 입력값은 유지된다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(), subscriptionId = null)
        viewModel.onNameChange("유튜")

        viewModel.dismissNameSuggestions()

        assertTrue(viewModel.uiState.value.nameSuggestions.isEmpty())
        assertEquals("유튜", viewModel.uiState.value.name)
    }

    @Test
    fun `수정 화면을 열기만 해서는 후보가 보이지 않는다`() {
        val viewModel = newViewModel(FakeSubscriptionRepository(listOf(netflix.copy(name = "유튜"))), subscriptionId = 7)
        assertTrue(viewModel.uiState.value.nameSuggestions.isEmpty())
    }

    @Test
    fun `수정 화면에서도 후보를 고를 수 있다`() {
        val repo = FakeSubscriptionRepository(listOf(netflix))
        val viewModel = newViewModel(repo, subscriptionId = 7)

        viewModel.onNameChange("유튜브 프")
        viewModel.onNameSuggestionSelect("유튜브 프리미엄")
        viewModel.save()

        val saved = repo.items.value.single()
        assertEquals("유튜브 프리미엄", saved.name)
        assertEquals(17_000L, saved.amountWon)
    }

    @Test
    fun `카탈로그를 읽지 못해도 직접 입력으로 등록된다`() {
        val repo = FakeSubscriptionRepository()
        val viewModel = newViewModel(repo, subscriptionId = null, serviceCatalog = FakeServiceCatalog(failure = IllegalStateException()))
        viewModel.fillValid()
        viewModel.onNameChange("넷플릭스")

        assertTrue(viewModel.uiState.value.nameSuggestions.isEmpty())
        viewModel.save()

        assertEquals("넷플릭스", repo.items.value.single().name)
    }
}
