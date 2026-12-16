package dev.ywjang.subnote

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SubNoteApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 날짜가 바뀌었거나 시간대가 바뀐 경우를 위해 시작할 때마다 다음 알림을 다시 맞춘다.
        applicationScope.launch { container.reminderCoordinator.onAppStart() }
    }
}
