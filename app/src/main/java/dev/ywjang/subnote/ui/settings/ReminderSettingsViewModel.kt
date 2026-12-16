package dev.ywjang.subnote.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.ywjang.subnote.domain.reminder.ReminderCoordinator
import dev.ywjang.subnote.domain.reminder.ReminderLead
import dev.ywjang.subnote.domain.reminder.ReminderSettings
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ReminderSettingsViewModel(
    private val reminders: ReminderCoordinator,
) : ViewModel() {

    val settings: StateFlow<ReminderSettings> = reminders.settings

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch { reminders.setEnabled(enabled) }
    }

    fun setLead(lead: ReminderLead) {
        viewModelScope.launch { reminders.setLead(lead) }
    }
}
