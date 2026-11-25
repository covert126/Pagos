package com.pagos.gastos.data.repository

import android.app.NotificationManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pagos.gastos.data.local.AppDatabase
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.DataWiper
import com.pagos.gastos.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepositoryImpl
@Inject
constructor(@param:ApplicationContext private val context: Context) : SettingsRepository {
    private val store get() = context.settingsDataStore

    override val onboardingDone: Flow<Boolean> = store.data.map { it[ONBOARDING_DONE] ?: false }
    override val consentAccepted: Flow<Boolean> = store.data.map { it[CONSENT] ?: false }
    override val pinHash: Flow<String?> = store.data.map { it[PIN_HASH] }
    override val biometricEnabled: Flow<Boolean> = store.data.map { it[BIOMETRIC] ?: false }

    override suspend fun setOnboardingDone(done: Boolean) {
        store.edit { it[ONBOARDING_DONE] = done }
    }

    override suspend fun setConsentAccepted(accepted: Boolean) {
        store.edit { it[CONSENT] = accepted }
    }

    override suspend fun setPinHash(hash: String?) {
        store.edit { if (hash == null) it.remove(PIN_HASH) else it[PIN_HASH] = hash }
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        store.edit { it[BIOMETRIC] = enabled }
    }

    override suspend fun clear() {
        store.edit { it.clear() }
    }

    private companion object {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val CONSENT = booleanPreferencesKey("consent_accepted")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
    }
}

/** Settings → "Borrar todos los datos": clears tables, preferences and pending notifications. */
@Singleton
class DataWiperImpl
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val settings: SettingsRepository,
    private val categories: CategoryRepository
) : DataWiper {
    override suspend fun wipeAll() {
        withContext(Dispatchers.IO) { database.clearAllTables() }
        settings.clear()
        categories.ensureDefaults()
        context.getSystemService(NotificationManager::class.java)?.cancelAll()
    }
}
