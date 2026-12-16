package dev.ywjang.subnote.ui.settings

import dev.ywjang.subnote.domain.reminder.ReminderCoordinator
import dev.ywjang.subnote.domain.reminder.ReminderLead
import dev.ywjang.subnote.domain.reminder.ReminderSettings
import dev.ywjang.subnote.testing.FakeReminderNotifier
import dev.ywjang.subnote.testing.FakeReminderScheduler
import dev.ywjang.subnote.testing.FakeReminderStore
import dev.ywjang.subnote.testing.FakeSubscriptionRepository
import dev.ywjang.subnote.testing.MainDispatcherRule
import dev.ywjang.subnote.testing.MutableClock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class ReminderSettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val store = FakeReminderStore()
    private val viewModel = ReminderSettingsViewModel(
        ReminderCoordinator(
            FakeSubscriptionRepository(),
            store,
            FakeReminderNotifier(),
            FakeReminderScheduler(),
            MutableClock(LocalDate.of(2026, 12, 16)),
        ),
    )

    @Test
    fun `기본값은 켜짐 1일 전`() {
        assertEquals(ReminderSettings(enabled = true, lead = ReminderLead.ONE_DAY), viewModel.settings.value)
    }

    @Test
    fun `켜기 끄기와 시점을 바꾸면 저장된다`() {
        viewModel.setEnabled(false)
        viewModel.setLead(ReminderLead.THREE_DAYS)

        assertEquals(ReminderSettings(enabled = false, lead = ReminderLead.THREE_DAYS), store.settings.value)
        assertEquals(store.settings.value, viewModel.settings.value)
    }
}
