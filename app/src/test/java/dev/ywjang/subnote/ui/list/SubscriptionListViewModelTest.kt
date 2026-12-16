package dev.ywjang.subnote.ui.list

import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.model.Subscription
import dev.ywjang.subnote.domain.model.SubscriptionDraft
import dev.ywjang.subnote.testing.FakeReminderStore
import dev.ywjang.subnote.testing.FakeSubscriptionRepository
import dev.ywjang.subnote.testing.MainDispatcherRule
import dev.ywjang.subnote.testing.MutableClock
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class SubscriptionListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = MutableClock(LocalDate.of(2026, 12, 16))
    private val reminderStore = FakeReminderStore()

    private fun sub(id: Long, name: String, amount: Long, anchor: LocalDate, cycle: BillingCycle = BillingCycle.MONTHLY) =
        Subscription(id, name, amount, cycle, anchor, null, null)

    private fun TestScope.createViewModel(repo: FakeSubscriptionRepository): SubscriptionListViewModel {
        val viewModel = SubscriptionListViewModel(repo, reminderStore, clock)
        // stateIn(WhileSubscribed)이 동작하도록 구독자를 붙인다.
        viewModel.uiState.launchIn(backgroundScope)
        return viewModel
    }

    @Test
    fun `구독이 없으면 빈 목록과 총액 0`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(FakeSubscriptionRepository())
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.items.isEmpty())
        assertEquals(0L, state.dueTotalThisMonthWon)
    }

    @Test
    fun `목록은 다음 결제일이 가까운 순`() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeSubscriptionRepository(
            listOf(
                sub(1, "C", 1_000, LocalDate.of(2026, 11, 25)), // 다음 12-25
                sub(2, "A", 1_000, LocalDate.of(2026, 11, 17)), // 다음 12-17
                sub(3, "B", 1_000, LocalDate.of(2026, 11, 10)), // 다음 2027-01-10
            ),
        )
        val viewModel = createViewModel(repo)
        assertEquals(listOf(2L, 1L, 3L), viewModel.uiState.value.items.map { it.id })
        assertEquals(LocalDate.of(2026, 12, 17), viewModel.uiState.value.items.first().nextBillingDate)
    }

    @Test
    fun `저장된 31일 결제는 짧은 달에 말일로 보인다`() = runTest(UnconfinedTestDispatcher()) {
        clock.today = LocalDate.of(2027, 2, 10)
        val repo = FakeSubscriptionRepository(listOf(sub(1, "A", 1_000, LocalDate.of(2027, 1, 31))))
        val viewModel = createViewModel(repo)
        assertEquals(LocalDate.of(2027, 2, 28), viewModel.uiState.value.items.single().nextBillingDate)
    }

    @Test
    fun `추가 수정 삭제하면 총액이 즉시 다시 계산된다`() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeSubscriptionRepository()
        val viewModel = createViewModel(repo)

        val id = repo.add(SubscriptionDraft("넷플릭스", 17_000, BillingCycle.MONTHLY, LocalDate.of(2026, 12, 20), null, null))
        assertEquals(17_000L, viewModel.uiState.value.dueTotalThisMonthWon)

        repo.update(repo.get(id)!!.copy(amountWon = 13_500))
        assertEquals(13_500L, viewModel.uiState.value.dueTotalThisMonthWon)

        viewModel.requestDelete(id)
        viewModel.confirmDelete()
        assertEquals(0L, viewModel.uiState.value.dueTotalThisMonthWon)
        assertTrue(viewModel.uiState.value.items.isEmpty())
    }

    @Test
    fun `삭제 요청만으로는 지워지지 않고 확인 창이 뜬다`() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeSubscriptionRepository(listOf(sub(1, "넷플릭스", 17_000, LocalDate.of(2026, 12, 20))))
        val viewModel = createViewModel(repo)

        viewModel.requestDelete(1)

        assertEquals("넷플릭스", viewModel.uiState.value.pendingDelete?.name)
        assertEquals(1, repo.items.value.size)
        assertEquals(1, viewModel.uiState.value.items.size)
    }

    @Test
    fun `삭제를 취소하면 아무것도 지워지지 않는다`() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeSubscriptionRepository(listOf(sub(1, "넷플릭스", 17_000, LocalDate.of(2026, 12, 20))))
        val viewModel = createViewModel(repo)

        viewModel.requestDelete(1)
        viewModel.cancelDelete()

        assertNull(viewModel.uiState.value.pendingDelete)
        assertEquals(1, repo.items.value.size)
    }

    @Test
    fun `삭제를 확인하면 목록과 총액에서 사라진다`() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeSubscriptionRepository(
            listOf(
                sub(1, "넷플릭스", 17_000, LocalDate.of(2026, 12, 20)),
                sub(2, "유튜브", 14_900, LocalDate.of(2026, 12, 25)),
            ),
        )
        val viewModel = createViewModel(repo)

        viewModel.requestDelete(1)
        viewModel.confirmDelete()

        val state = viewModel.uiState.value
        assertNull(state.pendingDelete)
        assertEquals(listOf(2L), state.items.map { it.id })
        assertEquals(14_900L, state.dueTotalThisMonthWon)
    }

    @Test
    fun `날짜가 바뀐 뒤 새로고침하면 그 달 기준으로 다시 계산된다`() = runTest(UnconfinedTestDispatcher()) {
        clock.today = LocalDate.of(2026, 12, 31)
        val repo = FakeSubscriptionRepository(listOf(sub(1, "A", 10_000, LocalDate.of(2027, 1, 5))))
        val viewModel = createViewModel(repo)
        assertEquals(0L, viewModel.uiState.value.dueTotalThisMonthWon)

        clock.today = LocalDate.of(2027, 1, 1)
        viewModel.refresh()

        assertEquals(10_000L, viewModel.uiState.value.dueTotalThisMonthWon)
    }

    // --- 명세 003: 알림 허락 요청 ---

    @Test
    fun `허락 요청 상태면 목록 화면에 요청을 띄운다`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(FakeSubscriptionRepository())
        viewModel.showPermissionPrompt.launchIn(backgroundScope)
        assertFalse(viewModel.showPermissionPrompt.value)

        reminderStore.setPermissionPromptPending(true)

        assertTrue(viewModel.showPermissionPrompt.value)
    }

    @Test
    fun `허락 요청이 끝나면 다시 요청하지 않는다`() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(FakeSubscriptionRepository())
        viewModel.showPermissionPrompt.launchIn(backgroundScope)
        reminderStore.setPermissionPromptPending(true)

        viewModel.onPermissionPromptDone()

        assertFalse(viewModel.showPermissionPrompt.value)
        assertTrue(reminderStore.permissionRequested)
    }
}
