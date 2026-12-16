package dev.ywjang.subnote.data.reminder

import android.content.Context
import androidx.core.content.edit
import dev.ywjang.subnote.domain.reminder.ReminderKey
import dev.ywjang.subnote.domain.reminder.ReminderLead
import dev.ywjang.subnote.domain.reminder.ReminderSettings
import dev.ywjang.subnote.domain.reminder.ReminderStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * 알림 설정과 처리 기록을 기기 안에 저장한다. 구독 내용(이름·금액 등)은 저장하지 않고
 * 구독 id와 결제일만 둔다.
 */
class SharedPreferencesReminderStore(context: Context) : ReminderStore {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    override val settings: StateFlow<ReminderSettings> = _settings.asStateFlow()

    private val _permissionPromptPending = MutableStateFlow(prefs.getBoolean(KEY_PROMPT_PENDING, false))
    override val permissionPromptPending: Flow<Boolean> = _permissionPromptPending.asStateFlow()

    override fun saveSettings(settings: ReminderSettings) {
        prefs.edit {
            putBoolean(KEY_ENABLED, settings.enabled)
            putString(KEY_LEAD, settings.lead.name)
        }
        _settings.value = settings
    }

    override fun handledKeys(): Set<ReminderKey> = readKeys(KEY_HANDLED)
    override fun saveHandledKeys(keys: Set<ReminderKey>) = writeKeys(KEY_HANDLED, keys)

    override fun shownKeys(): Set<ReminderKey> = readKeys(KEY_SHOWN)
    override fun saveShownKeys(keys: Set<ReminderKey>) = writeKeys(KEY_SHOWN, keys)

    override var isInitialized: Boolean
        get() = prefs.getBoolean(KEY_INITIALIZED, false)
        set(value) = prefs.edit { putBoolean(KEY_INITIALIZED, value) }

    override var permissionRequested: Boolean
        get() = prefs.getBoolean(KEY_PERMISSION_REQUESTED, false)
        set(value) = prefs.edit { putBoolean(KEY_PERMISSION_REQUESTED, value) }

    override fun setPermissionPromptPending(pending: Boolean) {
        prefs.edit { putBoolean(KEY_PROMPT_PENDING, pending) }
        _permissionPromptPending.value = pending
    }

    private fun readSettings(): ReminderSettings {
        val defaults = ReminderSettings()
        val lead = prefs.getString(KEY_LEAD, null)
            ?.let { name -> ReminderLead.entries.firstOrNull { it.name == name } }
            ?: defaults.lead
        return ReminderSettings(enabled = prefs.getBoolean(KEY_ENABLED, defaults.enabled), lead = lead)
    }

    private fun readKeys(key: String): Set<ReminderKey> =
        prefs.getStringSet(key, emptySet()).orEmpty().mapNotNullTo(mutableSetOf()) { encoded ->
            val parts = encoded.split(':')
            val id = parts.getOrNull(0)?.toLongOrNull()
            val epochDay = parts.getOrNull(1)?.toLongOrNull()
            if (id == null || epochDay == null) null else ReminderKey(id, LocalDate.ofEpochDay(epochDay))
        }

    private fun writeKeys(key: String, keys: Set<ReminderKey>) {
        prefs.edit { putStringSet(key, keys.mapTo(mutableSetOf()) { "${it.subscriptionId}:${it.billingDate.toEpochDay()}" }) }
    }

    private companion object {
        const val FILE_NAME = "billing_reminder"
        const val KEY_ENABLED = "enabled"
        const val KEY_LEAD = "lead"
        const val KEY_HANDLED = "handled_keys"
        const val KEY_SHOWN = "shown_keys"
        const val KEY_INITIALIZED = "initialized"
        const val KEY_PERMISSION_REQUESTED = "permission_requested"
        const val KEY_PROMPT_PENDING = "permission_prompt_pending"
    }
}
