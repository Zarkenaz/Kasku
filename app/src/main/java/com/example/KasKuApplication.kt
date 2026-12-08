package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.FinanceRepository
import com.example.sync.BudgetAlertNotifier
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KasKuApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set

    lateinit var userPreferences: UserPreferences
        private set

    lateinit var notifier: BudgetAlertNotifier
        private set

    lateinit var repository: FinanceRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        userPreferences = UserPreferences(this)
        notifier = BudgetAlertNotifier(this).also { it.ensureChannels() }
        repository = FinanceRepository(database, userPreferences, notifier)

        // Initialize Google Mobile Ads SDK off the main thread
        appScope.launch {
            runCatching { MobileAds.initialize(this@KasKuApplication) {} }
        }
    }
}
