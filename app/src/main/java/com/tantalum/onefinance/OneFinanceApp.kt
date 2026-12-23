package com.tantalum.onefinance

import android.app.Application
import com.tantalum.onefinance.di.appModule
import com.tantalum.onefinance.di.dataModule
import com.tantalum.onefinance.di.viewModelModule
import com.tantalum.onefinance.notifications.Channels
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin

class OneFinanceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@OneFinanceApp)
            workManagerFactory()
            modules(appModule, dataModule, viewModelModule)
        }
        Channels.create(this)
        com.tantalum.onefinance.widget.BalanceWidget.keepUpdated(this, get(), get(), get())
    }
}
