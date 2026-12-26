package com.example

import android.app.Application
import com.example.billing.BillingManager
import com.example.data.local.AppDatabase
import com.example.data.repository.DocumentRepository
import com.example.data.settings.SettingsRepository

class AppContainer(application: Application) {
    private val database: AppDatabase = AppDatabase.getInstance(application)
    val settingsRepository: SettingsRepository = SettingsRepository(application)
    val billingManager: BillingManager = BillingManager(
        context = application,
        settingsRepository = settingsRepository
    )
    val documentRepository: DocumentRepository = DocumentRepository(
        context = application,
        dao = database.documentDao(),
        settingsRepository = settingsRepository
    )
}

class SmartScanApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
