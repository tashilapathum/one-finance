package com.tantalum.onefinance

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class OneFinanceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@OneFinanceApp)
            modules(com.tantalum.onefinance.di.dataModule)
        }
    }
}
