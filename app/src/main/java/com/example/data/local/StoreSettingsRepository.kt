package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import com.example.data.model.CurrencyConfig
import com.example.data.model.ReceiptTemplate
import com.example.data.model.StoreSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.proSalesSettingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "prosales_store_settings"
)

class StoreSettingsRepository(private val context: Context) {

    val settingsFlow: Flow<StoreSettings> = context.proSalesSettingsStore.data.map { prefs ->
        val rawName = prefs[KEY_STORE_NAME]?.trim().orEmpty()
        val cleanName = if (rawName == LEGACY_TEMPLATE_NAME) "" else rawName
        StoreSettings(
            storeName = cleanName,
            storeSubtitleOrAddress = prefs[KEY_STORE_SUBTITLE] ?: "",
            storeLogoPath = prefs[KEY_STORE_LOGO_PATH]?.takeIf { it.isNotBlank() },
            currency = CurrencyConfig.fromCode(prefs[KEY_CURRENCY_CODE]),
            taxRatePercent = (prefs[KEY_TAX_RATE] ?: 0.0).coerceIn(0.0, 50.0),
            themeMode = AppThemeMode.fromRaw(prefs[KEY_THEME_MODE]),
            receiptTemplate = ReceiptTemplate.fromRaw(prefs[KEY_RECEIPT_TEMPLATE]),
            showLogoOnReceipt = prefs[KEY_SHOW_LOGO] ?: true,
            showOrderNumberOnReceipt = prefs[KEY_SHOW_ORDER_NUMBER] ?: true,
            showBarcodeOnReceipt = prefs[KEY_SHOW_BARCODE] ?: true,
            receiptFooterText = prefs[KEY_RECEIPT_FOOTER]?.takeIf { it.isNotBlank() }
                ?: "شكراً لزيارتكم • نتشرف بخدمتكم",
            updateRepoSlug = prefs[KEY_UPDATE_REPO_SLUG] ?: "",
            hasSkippedSignIn = prefs[KEY_SKIPPED_SIGN_IN] ?: false,
            hasCompletedOnboarding = prefs[KEY_ONBOARDING_DONE] ?: false
        )
    }

    suspend fun updateCurrency(currency: CurrencyConfig) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_CURRENCY_CODE] = currency.code
        }
    }

    suspend fun updateStoreName(name: String) {
        val cleaned = name.trim().take(50)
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

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun updateReceiptTemplate(template: ReceiptTemplate) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_RECEIPT_TEMPLATE] = template.name
        }
    }

    suspend fun updateReceiptDesign(
        storeName: String,
        subtitleOrAddress: String,
        storeLogoPath: String?,
        template: ReceiptTemplate,
        showLogo: Boolean,
        showOrderNumber: Boolean,
        showBarcode: Boolean,
        footerText: String
    ) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_STORE_NAME] = storeName.trim().take(50)
            prefs[KEY_STORE_SUBTITLE] = subtitleOrAddress.trim().take(90)
            if (storeLogoPath.isNullOrBlank()) {
                prefs.remove(KEY_STORE_LOGO_PATH)
            } else {
                prefs[KEY_STORE_LOGO_PATH] = storeLogoPath
            }
            prefs[KEY_RECEIPT_TEMPLATE] = template.name
            prefs[KEY_SHOW_LOGO] = showLogo
            prefs[KEY_SHOW_ORDER_NUMBER] = showOrderNumber
            prefs[KEY_SHOW_BARCODE] = showBarcode
            prefs[KEY_RECEIPT_FOOTER] = footerText.trim().take(120)
                .ifEmpty { "شكراً لزيارتكم • نتشرف بخدمتكم" }
        }
    }

    suspend fun updateRepoSlug(slug: String) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_UPDATE_REPO_SLUG] = slug.trim().take(120)
        }
    }

    suspend fun setSkippedSignIn(skipped: Boolean) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_SKIPPED_SIGN_IN] = skipped
        }
    }

    suspend fun completeOnboarding(
        storeName: String,
        subtitleOrAddress: String,
        storeLogoPath: String?,
        currency: CurrencyConfig,
        taxRatePercent: Double,
        themeMode: AppThemeMode
    ) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_STORE_NAME] = storeName.trim().take(50)
            prefs[KEY_STORE_SUBTITLE] = subtitleOrAddress.trim().take(90)
            if (storeLogoPath.isNullOrBlank()) {
                prefs.remove(KEY_STORE_LOGO_PATH)
            } else {
                prefs[KEY_STORE_LOGO_PATH] = storeLogoPath
            }
            prefs[KEY_CURRENCY_CODE] = currency.code
            prefs[KEY_TAX_RATE] = taxRatePercent.coerceIn(0.0, 50.0)
            prefs[KEY_THEME_MODE] = themeMode.name
            prefs[KEY_ONBOARDING_DONE] = true
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_ONBOARDING_DONE] = completed
        }
    }

    suspend fun applySyncedSettings(
        storeName: String,
        storeSubtitleOrAddress: String,
        currency: CurrencyConfig,
        taxRatePercent: Double,
        receiptTemplate: ReceiptTemplate,
        showLogo: Boolean,
        showOrderNumber: Boolean,
        showBarcode: Boolean,
        footerText: String,
        existingLogoPath: String?
    ) {
        val rawName = storeName.trim().take(50)
        val cleanName = if (rawName == LEGACY_TEMPLATE_NAME) "" else rawName
        context.proSalesSettingsStore.edit { prefs ->
            prefs[KEY_STORE_NAME] = cleanName
            prefs[KEY_STORE_SUBTITLE] = storeSubtitleOrAddress.trim().take(90)
            prefs[KEY_CURRENCY_CODE] = currency.code
            prefs[KEY_TAX_RATE] = taxRatePercent.coerceIn(0.0, 50.0)
            prefs[KEY_RECEIPT_TEMPLATE] = receiptTemplate.name
            prefs[KEY_SHOW_LOGO] = showLogo
            prefs[KEY_SHOW_ORDER_NUMBER] = showOrderNumber
            prefs[KEY_SHOW_BARCODE] = showBarcode
            prefs[KEY_RECEIPT_FOOTER] = footerText.trim().take(120)
                .ifEmpty { "شكراً لزيارتكم • نتشرف بخدمتكم" }
            if (!existingLogoPath.isNullOrBlank()) {
                prefs[KEY_STORE_LOGO_PATH] = existingLogoPath
            }
        }
    }

    private companion object {
        const val LEGACY_TEMPLATE_NAME = "مطعم ومتجر الخير"
        val KEY_STORE_NAME = stringPreferencesKey("store_name")
        val KEY_STORE_SUBTITLE = stringPreferencesKey("store_subtitle")
        val KEY_STORE_LOGO_PATH = stringPreferencesKey("store_logo_path")
        val KEY_CURRENCY_CODE = stringPreferencesKey("currency_code")
        val KEY_TAX_RATE = doublePreferencesKey("tax_rate_percent")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_RECEIPT_TEMPLATE = stringPreferencesKey("receipt_template")
        val KEY_SHOW_LOGO = booleanPreferencesKey("show_logo_on_receipt")
        val KEY_SHOW_ORDER_NUMBER = booleanPreferencesKey("show_order_number_on_receipt")
        val KEY_SHOW_BARCODE = booleanPreferencesKey("show_barcode_on_receipt")
        val KEY_RECEIPT_FOOTER = stringPreferencesKey("receipt_footer_text")
        val KEY_UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
        val KEY_SKIPPED_SIGN_IN = booleanPreferencesKey("skipped_sign_in")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }
}
