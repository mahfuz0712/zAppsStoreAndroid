package com.zapps.store

import android.app.Application
import com.zapps.store.core.Downloads
import com.zapps.store.core.Notifications
import com.zapps.store.core.Push
import com.zapps.store.core.Session
import com.zapps.store.core.UpdateWorker
import com.zapps.store.data.Api

class StoreApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Api.initialize(this)
        Session.initialize(this)
        Push.initialize(this)
        Notifications.createChannels(this)
        Downloads.cleanUp(this)
        UpdateWorker.schedule(this)
    }
}
