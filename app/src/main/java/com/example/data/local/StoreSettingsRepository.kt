package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CurrencyConfig
import com.example.data.model.StoreSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.proSalesSettingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "prosales_store_settings"
)

class StoreSettingsRepository(private val context: Context) {

    val settingsFlow: Flow<StoreSettings> = context.proSalesSettingsStore.data.map { prefs ->
        StoreSettings(
            storeName = prefs[KEY_STORE_NAME]?.takeIf { it.isNotBlank() } ?: "ProSales",
            currency = CurrencyConfig.fromCode(prefs[KEY_CURRENCY_CODE]),
            taxRatePercent = (prefs[KEY_TAX_RATE] ?: 0.0).coerceIn(0.0, 50.0)
        )
    }

    suspend fun updateCurrency(currency: CurrencyConfig) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_CURRENCY_CODE] = currency.code
        }
    }

    suspend fun updateStoreName(name: String) {
        val cleaned = name.trim().take(50).ifEmpty { "ProSales" }
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_STORE_NAME] = cleaned
        }
    }

    suspend fun updateTaxRate(percent: Double) {
        val safeRate = percent.coerceIn(0.0, 50.0)
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_TAX_RATE] = safeRate
        }
    }

    private companion object {
        val KEY_STORE_NAME = stringPreferencesKey("store_name")
        val KEY_CURRENCY_CODE = stringPreferencesKey("currency_code")
        val KEY_TAX_RATE = doublePreferencesKey("tax_rate_percent")
    }
}
