package es.chalkin.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import es.chalkin.app.data.AuthStore
import es.chalkin.app.data.SyncRepository
import es.chalkin.app.sync.SyncScheduler
import javax.inject.Inject

@HiltAndroidApp
class ChalkinApplication : Application() {
    @Inject lateinit var authStore: AuthStore
    @Inject lateinit var syncRepository: SyncRepository
    @Inject lateinit var syncScheduler: SyncScheduler

    override fun onCreate() {
        super.onCreate()
        if (authStore.hasSession()) {
            syncScheduler.enqueue()
        }
    }
}
