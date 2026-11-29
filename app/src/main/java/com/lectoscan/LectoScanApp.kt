package com.lectoscan

import android.app.Application
import com.lectoscan.data.SessionRepository
import com.lectoscan.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LectoScanApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
        appScope.launch {
            container.repository.purgeTrashOlderThan(SessionRepository.TRASH_TTL_MILLIS)
        }
    }
}
