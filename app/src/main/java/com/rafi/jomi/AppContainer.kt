package com.rafi.jomi

import android.content.Context
import com.rafi.jomi.data.db.AppDatabase
import com.rafi.jomi.data.db.HistoryRepository
import com.rafi.jomi.data.db.LandCardRepository
import com.rafi.jomi.data.settings.SettingsRepository

/**
 * Manual dependency container holding application-scoped repositories.
 */
object AppContainer {

    private lateinit var appContext: Context

    val settingsRepository: SettingsRepository by lazy {
        check(::appContext.isInitialized) { "AppContainer.init(context) must be called first" }
        SettingsRepository(appContext)
    }

    val database: AppDatabase by lazy {
        check(::appContext.isInitialized) { "AppContainer.init(context) must be called first" }
        AppDatabase.create(appContext)
    }

    val historyRepository: HistoryRepository by lazy {
        HistoryRepository(database.historyDao())
    }

    val landCardRepository: LandCardRepository by lazy {
        check(::appContext.isInitialized) { "AppContainer.init(context) must be called first" }
        LandCardRepository(database.landCardDao(), appContext)
    }

    fun init(context: Context) {
        if (!::appContext.isInitialized) {
            appContext = context.applicationContext
        }
    }
}
