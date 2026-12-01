package com.sujanix.wallet

import android.app.Application
import com.sujanix.wallet.di.AppContainer

class SujanixApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
