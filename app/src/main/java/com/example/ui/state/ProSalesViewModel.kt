package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAppAction
import com.example.ai.GeminiAssistantService
import com.example.ai.GeminiChatTurn
import com.example.data.local.ImageStorageHelper
import com.example.data.local.StoreSettingsRepository
import com.example.data.model.AppThemeMode
import com.example.data.model.CartLineItem
import com.example.data.model.Category
import com.example.data.model.CheckoutReceipt
import com.example.data.model.CurrencyConfig
import com.example.data.model.OrderType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ReceiptTemplate
import com.example.data.model.Sale
import com.example.data.model.SaleItem
import com.example.data.model.StoreSettings
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.AppUpdateCheckState
import com.example.data.repository.AppUpdateHelper
import com.example.data.repository.PosRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DailySalesBar(
    val dayLabel: String,
    val totalAmount: Double,
    val isToday: Boolean
)

data class DashboardMetrics(
    val todaySalesTotal: Double = 0.0,
    val todayProfitTotal: Double = 0.0,
    val todayInvoicesCount: Int = 0,
    val todayUnitsSold: Long = 0L,
    val todayAverageBasket: Double = 0.0,
    val allTimeSalesTotal: Double = 0.0,
    val allTimeProfitTotal: Double = 0.0,
    val allTimeInvoicesCount: Int = 0,
    val allTimeUnitsSold: Long = 0L,
    val totalProductsCount: Int = 0,
    val totalInventoryValue: Double = 0.0,
    val lowStockProducts: List<Product> = emptyList(),
    val outOfStockCount: Int = 0,
    val topSellingProducts: List<Product> = emptyList(),
    val last7DaysSales: List<DailySalesBar> = emptyList()
)

sealed interface GeminiRequestState {
    data object Idle : GeminiRequestState
    data object Loading : GeminiRequestState
    data class Streaming(val statusLabel: String) : GeminiRequestState
    data class Error(val message: String) : GeminiRequestState
}

data class GeminiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isFromUser: Boolean,
    val text: String,
    val executedActions: List<String> = emptyList(),
    val followUps: List<String> = emptyList()
)

sealed interface GeminiUiCommand {
    data class NavigateTo(val route: String) : GeminiUiCommand
    data object OpenSettings : GeminiUiCommand
    data object OpenReceiptDesign : GeminiUiCommand
}

sealed interface CloudSyncStatus {
    data object Idle : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data object Synced : CloudSyncStatus
    data class OfflineOrError(val message: String) : CloudSyncStatus
}

class ProSalesViewModel(
    private val repository: PosRepository,
    private val settingsRepository: StoreSettingsRepository,
    private val currentUserId: String? = null,
    private val cloudSync: CloudSyncRepository? = null,
    private val geminiAssistantService: GeminiAssistantService = GeminiAssistantService()
) : ViewModel() {

    val storeSettings: StateFlow<StoreSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = StoreSettings()
        )

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing products", error)
            emit(UiState.Error(error.localizedMessage ?: "تعذر تحميل المنتجات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val categoriesState: StateFlow<UiState<List<Category>>> = repository.observeCategories()
        .map<List<Category>, UiState<List<Category>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing categories", error)
            emit(UiState.Error(error.localizedMessage ?: "تعذر تحميل التصنيفات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val salesState: StateFlow<UiState<List<Sale>>> = repository.observeSales()
        .map<List<Sale>, UiState<List<Sale>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing sales", error)
            emit(UiState.Error(error.localizedMessage ?: "تعذر تحميل سجل المبيعات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _cartQuantities = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val _cartAddOns = MutableStateFlow<Map<String, String>>(emptyMap())

    val cartItems: StateFlow<List<CartLineItem>> = combine(
        productsState,
        _cartQuantities,
        _cartAddOns
    ) { prodState, cartMap, addOnsMap ->
        val products = (prodState as? UiState.Success)?.data.orEmpty().associateBy { it.id }
        cartMap.mapNotNull { (productId, requestedQty) ->
            val product = products[productId] ?: return@mapNotNull null
            if (product.quantity <= 0L || requestedQty <= 0L) return@mapNotNull null
            val safeQty = requestedQty.coerceAtMost(product.quantity)
            CartLineItem(
                product = product,
                quantity = safeQty,
                addOns = addOnsMap[productId].orEmpty()
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val nextOrderNumber: StateFlow<String> = salesState
        .map { state ->
            val sales = (state as? UiState.Success)?.data.orEmpty()
            val startOfToday = startOfDayMillis(Date())
            val maxTodayNum = sales
                .filter { it.createdAtMillis >= startOfToday }
                .mapNotNull { it.orderNumber.removePrefix("#").trim().toIntOrNull() }
                .maxOrNull()
            val todayCount = sales.count { it.createdAtMillis >= startOfToday }
            val nextNum = maxOf(101 + todayCount, (maxTodayNum ?: 100) + 1)
            "#$nextNum"
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = "#101"
        )

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        productsState,
        salesState
    ) { prodState, saleState ->
        val products = (prodState as? UiState.Success)?.data.orEmpty()
        val sales = (saleState as? UiState.Success)?.data.orEmpty()
        computeDashboardMetrics(products, sales)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics()
    )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _latestReceipt = MutableStateFlow<CheckoutReceipt?>(null)
    val latestReceipt: StateFlow<CheckoutReceipt?> = _latestReceipt.asStateFlow()

    private val _saleItemsState = MutableStateFlow<UiState<List<SaleItem>>?>(null)
    val saleItemsState: StateFlow<UiState<List<SaleItem>>?> = _saleItemsState.asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateCheckState>(AppUpdateCheckState.Idle)
    val appUpdateState: StateFlow<AppUpdateCheckState> = _appUpdateState.asStateFlow()

    private val _geminiMessages = MutableStateFlow<List<GeminiChatMessage>>(emptyList())
    val geminiMessages: StateFlow<List<GeminiChatMessage>> = _geminiMessages.asStateFlow()

    private val _geminiRequestState = MutableStateFlow<GeminiRequestState>(GeminiRequestState.Idle)
    val geminiRequestState: StateFlow<GeminiRequestState> = _geminiRequestState.asStateFlow()

    private val _geminiUiCommands = MutableSharedFlow<GeminiUiCommand>(extraBufferCapacity = 8)
    val geminiUiCommands: SharedFlow<GeminiUiCommand> = _geminiUiCommands.asSharedFlow()

    private val geminiChatHistory = mutableListOf<GeminiChatTurn>()

    private val _cloudSyncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Idle)
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = _cloudSyncStatus.asStateFlow()

    private var syncJob: Job? = null

    init {
        if (!currentUserId.isNullOrBlank() && cloudSync != null) {
            startCloudSync()
        }
    }

    fun startCloudSync() {
        val uid = currentUserId ?: return
        val sync = cloudSync ?: return
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _cloudSyncStatus.value = CloudSyncStatus.Syncing
            val mergeResult = repository.performInitialCloudMerge(uid, settingsRepository)
            mergeResult.onSuccess {
                _cloudSyncStatus.value = CloudSyncStatus.Synced
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _cloudSyncStatus.value = CloudSyncStatus.OfflineOrError(
                    "يعمل أوفلاين • ستتم المزامنة تلقائياً عند توفر الإنترنت"
                )
            }

            coroutineScope {
                launch {
                    sync.observeCategories(uid)
                        .catch { error -> handleSyncFlowError(error) }
                        .collect { remote ->
                            repository.applyRemoteCategories(remote)
                            _cloudSyncStatus.value = CloudSyncStatus.Synced
                        }
                }
                launch {
                    sync.observeProducts(uid)
                        .catch { error -> handleSyncFlowError(error) }
                        .collect { remote ->
                            repository.applyRemoteProducts(remote)
                            _cloudSyncStatus.value = CloudSyncStatus.Synced
                        }
                }
                launch {
                    sync.observeSales(uid)
                        .catch { error -> handleSyncFlowError(error) }
                        .collect { remote ->
                            repository.applyRemoteSales(remote)
                            _cloudSyncStatus.value = CloudSyncStatus.Synced
                        }
                }
                launch {
                    sync.observeSaleItems(uid)
                        .catch { error -> handleSyncFlowError(error) }
                        .collect { remote ->
                            repository.applyRemoteSaleItems(remote)
                        }
                }
                launch {
                    sync.observeStoreSettings(uid)
                        .catch { error -> handleSyncFlowError(error) }
                        .collect { remoteSettings ->
                            if (remoteSettings != null) {
                                repository.applyRemoteStoreSettings(remoteSettings, settingsRepository)
                            }
                        }
                }
            }
        }
    }

    fun syncNow() {
        val uid = currentUserId
        if (uid.isNullOrBlank()) {
            _snackbarMessage.value = "اربط حساب جوجل من الإعدادات لتفعيل المزامنة السحابية"
            return
        }
        viewModelScope.launch {
            _cloudSyncStatus.value = CloudSyncStatus.Syncing
            val res = repository.performInitialCloudMerge(uid, settingsRepository)
            res.onSuccess {
                _cloudSyncStatus.value = CloudSyncStatus.Synced
                _snackbarMessage.value = "تمت مزامنة الحساب والبيانات بنجاح"
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _cloudSyncStatus.value = CloudSyncStatus.OfflineOrError(
                    "يعمل أوفلاين • تعذر الوصول للسحابة حالياً"
                )
                _snackbarMessage.value = "التطبيق يعمل أوفلاين الآن وستُحفظ المزامنة فور توفر الإنترنت"
            }
        }
    }

    fun stopCloudSync() {
        syncJob?.cancel()
        syncJob = null
    }

    override fun onCleared() {
        stopCloudSync()
        super.onCleared()
    }

    private fun handleSyncFlowError(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Cloud sync stream interrupted: ${error.localizedMessage}", error)
        _cloudSyncStatus.value = CloudSyncStatus.OfflineOrError(
            "يعمل بالوضع المحلي أوفلاين • ستعود المزامنة تلقائياً"
        )
    }

    fun updateCurrency(currency: CurrencyConfig) {
        viewModelScope.launch {
            settingsRepository.updateCurrency(currency)
            repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
            _snackbarMessage.value = "تم تغيير العملة إلى ${currency.arabicName} (${currency.symbol})"
        }
    }

    fun updateStoreSettings(storeName: String, currency: CurrencyConfig, taxRatePercent: Double) {
        viewModelScope.launch {
            settingsRepository.updateStoreName(storeName)
            settingsRepository.updateCurrency(currency)
            settingsRepository.updateTaxRate(taxRatePercent)
            repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
            _snackbarMessage.value = "تم حفظ إعدادات المتجر والعملة"
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.updateThemeMode(mode)
        }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val next = if (currentlyDark) AppThemeMode.LIGHT else AppThemeMode.DARK
        updateThemeMode(next)
        _snackbarMessage.value = if (next == AppThemeMode.DARK) {
            "تم تفعيل الوضع الليلي"
        } else {
            "تم تفعيل الوضع النهاري"
        }
    }

    fun updateReceiptTemplate(template: ReceiptTemplate) {
        viewModelScope.launch {
            settingsRepository.updateReceiptTemplate(template)
            repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
            _snackbarMessage.value = "تم تطبيق قالب الفاتورة: ${template.arabicName}"
        }
    }

    fun updateReceiptDesign(
        storeName: String,
        subtitleOrAddress: String,
        storeLogoPath: String?,
        template: ReceiptTemplate,
        showLogo: Boolean,
        showOrderNumber: Boolean,
        showBarcode: Boolean,
        footerText: String
    ) {
        val previousLogo = storeSettings.value.storeLogoPath
        if (previousLogo != null && previousLogo != storeLogoPath) {
            ImageStorageHelper.deleteImageFile(previousLogo)
        }
        viewModelScope.launch {
            settingsRepository.updateReceiptDesign(
                storeName = storeName,
                subtitleOrAddress = subtitleOrAddress,
                storeLogoPath = storeLogoPath,
                template = template,
                showLogo = showLogo,
                showOrderNumber = showOrderNumber,
                showBarcode = showBarcode,
                footerText = footerText
            )
            repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
            _snackbarMessage.value = "تم حفظ تصميم الفاتورة والشعار بنجاح"
        }
    }

    fun checkForAppUpdate(repoSlugInput: String) {
        viewModelScope.launch {
            settingsRepository.updateRepoSlug(repoSlugInput)
            _appUpdateState.value = AppUpdateCheckState.Checking
            _appUpdateState.value = AppUpdateHelper.checkGitHubRelease(repoSlugInput)
        }
    }

    fun deleteSale(sale: Sale, restoreStock: Boolean = true) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteSale(sale.id, restoreStock)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = if (restoreStock) {
                    "تم حذف الطلب ${sale.displayOrderNumber()} وإرجاع الكمية للمخزون"
                } else {
                    "تم حذف الطلب ${sale.displayOrderNumber()}"
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر حذف عملية البيع"
            }
        }
    }

    fun addToCart(product: Product) {
        if (product.quantity <= 0L) {
            _snackbarMessage.value = "المنتج \"${product.name}\" غير متوفر في المخزون"
            return
        }
        _cartQuantities.update { current ->
            val existingQty = current[product.id] ?: 0L
            if (existingQty >= product.quantity) {
                _snackbarMessage.value = "بلغت الحد الأقصى المتوفر من \"${product.name}\""
                current
            } else {
                current + (product.id to (existingQty + 1L))
            }
        }
    }

    fun decrementFromCart(productId: String) {
        val currentQty = _cartQuantities.value[productId] ?: return
        if (currentQty <= 1L) {
            _cartQuantities.update { it - productId }
            _cartAddOns.update { it - productId }
        } else {
            _cartQuantities.update { it + (productId to (currentQty - 1L)) }
        }
    }

    fun removeFromCart(productId: String) {
        _cartQuantities.update { it - productId }
        _cartAddOns.update { it - productId }
    }

    fun updateCartItemAddOns(productId: String, addOns: String) {
        val clipped = addOns.take(160)
        _cartAddOns.update { current ->
            if (clipped.isEmpty()) current - productId else current + (productId to clipped)
        }
    }

    fun clearCart() {
        _cartQuantities.value = emptyMap()
        _cartAddOns.value = emptyMap()
    }

    fun completeSale(
        paymentMethod: PaymentMethod,
        discountAmount: Double,
        note: String?,
        orderType: OrderType = OrderType.TAKEAWAY,
        customerName: String? = null,
        onReceiptIssued: ((CheckoutReceipt) -> Unit)? = null
    ) {
        val currentItems = cartItems.value
        if (currentItems.isEmpty()) {
            _snackbarMessage.value = "أضف منتجات إلى الطلب أولاً"
            return
        }
        val settings = storeSettings.value
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.completeSale(
                cartItems = currentItems,
                paymentMethod = paymentMethod,
                discountAmount = discountAmount,
                taxRatePercent = settings.taxRatePercent,
                currency = settings.currency,
                note = note,
                orderType = orderType,
                customerName = customerName
            )
            _isBusy.value = false
            result.onSuccess { receipt ->
                _cartQuantities.value = emptyMap()
                _cartAddOns.value = emptyMap()
                _latestReceipt.value = receipt
                onReceiptIssued?.invoke(receipt)
                if (receipt.lowStockAlerts.isNotEmpty()) {
                    val names = receipt.lowStockAlerts.joinToString("، ") { it.name }
                    _snackbarMessage.value = "تنبيه مخزون منخفض: $names"
                }
            }.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "تعذر إتمام الطلب"
            }
        }
    }

    fun dismissReceipt() {
        _latestReceipt.value = null
    }

    fun loadSaleItems(saleId: String) {
        viewModelScope.launch {
            _saleItemsState.value = UiState.Loading
            repository.getSaleItems(saleId)
                .onSuccess { items ->
                    _saleItemsState.value = UiState.Success(items)
                }
                .onFailure { err ->
                    _saleItemsState.value = UiState.Error(err.localizedMessage ?: "تعذر تحميل تفاصيل الفاتورة")
                }
        }
    }

    fun clearSaleItems() {
        _saleItemsState.value = null
    }

    fun addProduct(
        name: String,
        sku: String?,
        categoryId: String,
        categoryName: String,
        unit: String,
        price: Double,
        costPrice: Double,
        quantity: Long,
        minStockThreshold: Long,
        imagePath: String? = null,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addProduct(
                name = name,
                sku = sku,
                categoryId = categoryId,
                categoryName = categoryName,
                unit = unit,
                price = price,
                costPrice = costPrice,
                quantity = quantity,
                minStockThreshold = minStockThreshold,
                imagePath = imagePath
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "تمت إضافة المنتج \"$name\" بنجاح"
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر إضافة المنتج"
            }
        }
    }

    fun updateProduct(
        productId: String,
        name: String,
        sku: String?,
        categoryId: String,
        categoryName: String,
        unit: String,
        price: Double,
        costPrice: Double,
        quantity: Long,
        minStockThreshold: Long,
        imagePath: String? = null,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProduct(
                productId = productId,
                name = name,
                sku = sku,
                categoryId = categoryId,
                categoryName = categoryName,
                unit = unit,
                price = price,
                costPrice = costPrice,
                quantity = quantity,
                minStockThreshold = minStockThreshold,
                imagePath = imagePath
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "تم تحديث بيانات \"$name\""
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر تحديث المنتج"
            }
        }
    }

    fun restockProduct(product: Product, addedQuantity: Long) {
        if (addedQuantity <= 0L) return
        val newQty = (product.quantity + addedQuantity).coerceAtMost(1_000_000L)
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.restockProduct(product.id, newQty)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "تم تزويد \"${product.name}\" (+$addedQuantity ${product.unit})"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر تحديث الكمية"
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProduct(product.id)
            _isBusy.value = false
            result.onSuccess {
                _cartQuantities.update { it - product.id }
                _cartAddOns.update { it - product.id }
                _snackbarMessage.value = "تم حذف \"${product.name}\""
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر حذف المنتج"
            }
        }
    }

    fun addCategory(name: String, colorHex: String = "#2563EB", onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addCategory(name, colorHex)
            _isBusy.value = false
            result.onSuccess { id ->
                _snackbarMessage.value = "تمت إضافة تصنيف \"$name\""
                onCreated(id)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر إضافة التصنيف"
            }
        }
    }

    fun completeOnboarding(
        storeName: String,
        subtitleOrAddress: String,
        storeLogoPath: String?,
        currency: CurrencyConfig,
        taxRatePercent: Double,
        themeMode: AppThemeMode,
        customCategories: List<String>,
        onFinished: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            settingsRepository.completeOnboarding(
                storeName = storeName,
                subtitleOrAddress = subtitleOrAddress,
                storeLogoPath = storeLogoPath,
                currency = currency,
                taxRatePercent = taxRatePercent,
                themeMode = themeMode
            )
            val palette = listOf("#2563EB", "#0D9488", "#7C3AED", "#D97706", "#DC2626", "#059669")
            customCategories
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .forEachIndexed { idx, catName ->
                    repository.addCategory(catName, palette[idx % palette.size])
                }
            repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
            _isBusy.value = false
            onFinished()
        }
    }

    fun reopenTutorial() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(false)
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteCategory(category.id)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "تم حذف تصنيف \"${category.name}\""
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر حذف التصنيف"
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun dismissGeminiError() {
        if (_geminiRequestState.value is GeminiRequestState.Error) {
            _geminiRequestState.value = GeminiRequestState.Idle
        }
    }

    fun clearGeminiChat() {
        geminiChatHistory.clear()
        _geminiMessages.value = emptyList()
        _geminiRequestState.value = GeminiRequestState.Idle
    }

    fun askGemini(userMessage: String, currentRoute: String) {
        val cleanInput = userMessage.trim()
        if (cleanInput.isEmpty()) return
        val currentState = _geminiRequestState.value
        if (currentState is GeminiRequestState.Loading || currentState is GeminiRequestState.Streaming) {
            return
        }

        _geminiMessages.update {
            it + GeminiChatMessage(isFromUser = true, text = cleanInput)
        }
        _geminiRequestState.value = GeminiRequestState.Loading

        viewModelScope.launch {
            try {
                val snapshot = GeminiAssistantService.buildAppContextSnapshot(
                    currentRoute = currentRoute,
                    settings = storeSettings.value,
                    metrics = dashboardMetrics.value,
                    products = (productsState.value as? UiState.Success)?.data.orEmpty(),
                    categories = (categoriesState.value as? UiState.Success)?.data.orEmpty(),
                    cartItems = cartItems.value,
                    recentSales = (salesState.value as? UiState.Success)?.data.orEmpty()
                )

                val parsed = geminiAssistantService.askAssistant(
                    userMessage = cleanInput,
                    history = geminiChatHistory.toList(),
                    appContextSnapshot = snapshot,
                    onFirstOutputToken = {
                        _geminiRequestState.value = GeminiRequestState.Streaming(
                            "جاري تجهيز الرد وتنفيذ الأوامر..."
                        )
                    }
                )

                val actionBadges = mutableListOf<String>()
                for (action in parsed.actions) {
                    val label = executeGeminiAction(action)
                    if (label != null) {
                        actionBadges.add(label)
                    }
                }

                geminiChatHistory.add(
                    GeminiChatTurn(
                        userText = cleanInput,
                        modelRawResponse = parsed.rawJson
                    )
                )
                if (geminiChatHistory.size > 10) {
                    geminiChatHistory.removeAt(0)
                }

                _geminiMessages.update {
                    it + GeminiChatMessage(
                        isFromUser = false,
                        text = parsed.replyArabic,
                        executedActions = actionBadges,
                        followUps = parsed.followUpPrompts
                    )
                }
                _geminiRequestState.value = GeminiRequestState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out", e)
                _geminiRequestState.value = GeminiRequestState.Error(
                    "انتهت مهلة الاتصال بمساعد جيميناي. يرجى المحاولة مرة أخرى."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini request failed", e)
                _geminiRequestState.value = GeminiRequestState.Error(
                    e.localizedMessage ?: "تعذر الاتصال بمساعد جيميناي حالياً."
                )
            }
        }
    }

    private suspend fun executeGeminiAction(action: GeminiAppAction): String? {
        return when (action) {
            is GeminiAppAction.Navigate -> {
                _geminiUiCommands.emit(GeminiUiCommand.NavigateTo(action.targetRoute))
                "انتقال إلى: ${routeArabicLabel(action.targetRoute)}"
            }

            is GeminiAppAction.AddToCart -> {
                val products = (productsState.value as? UiState.Success)?.data.orEmpty()
                val match = findBestProductMatch(action.productQuery, products)
                if (match == null) {
                    "لم يتم العثور على المنتج: ${action.productQuery}"
                } else if (match.quantity <= 0L) {
                    "المنتج نفد من المخزون: ${match.name}"
                } else {
                    val existing = _cartQuantities.value[match.id] ?: 0L
                    val targetTotal = (existing + action.quantity).coerceAtMost(match.quantity)
                    val added = (targetTotal - existing).coerceAtLeast(0L)
                    if (added > 0L) {
                        _cartQuantities.update { it + (match.id to targetTotal) }
                    }
                    if (!action.addOns.isNullOrBlank()) {
                        updateCartItemAddOns(match.id, action.addOns)
                    }
                    val addOnSuffix = if (!action.addOns.isNullOrBlank()) " (${action.addOns})" else ""
                    if (added > 0L) {
                        "أُضيف $added × ${match.name}$addOnSuffix"
                    } else {
                        "تحديث إضافات ${match.name}$addOnSuffix"
                    }
                }
            }

            is GeminiAppAction.RemoveFromCart -> {
                val currentCart = cartItems.value
                val match = findBestProductMatch(action.productQuery, currentCart.map { it.product })
                if (match != null) {
                    removeFromCart(match.id)
                    "أُزيل من السلة: ${match.name}"
                } else {
                    null
                }
            }

            is GeminiAppAction.SetCartItemAddOns -> {
                val currentCart = cartItems.value
                val match = findBestProductMatch(action.productQuery, currentCart.map { it.product })
                if (match != null) {
                    updateCartItemAddOns(match.id, action.addOns)
                    "إضافات ${match.name}: ${action.addOns}"
                } else {
                    null
                }
            }

            GeminiAppAction.ClearCart -> {
                clearCart()
                "تم تفريغ السلة"
            }

            is GeminiAppAction.AddProduct -> {
                val categories = (categoriesState.value as? UiState.Success)?.data.orEmpty()
                val existingCat = categories.firstOrNull {
                    it.name.equals(action.categoryName, ignoreCase = true)
                }
                val resolvedCategoryId: String
                val resolvedCategoryName: String
                if (existingCat != null) {
                    resolvedCategoryId = existingCat.id
                    resolvedCategoryName = existingCat.name
                } else if (action.categoryName.isNotBlank() && action.categoryName != "عام") {
                    val created = repository.addCategory(action.categoryName)
                    resolvedCategoryId = created.getOrDefault("")
                    resolvedCategoryName = action.categoryName
                } else {
                    resolvedCategoryId = categories.firstOrNull()?.id.orEmpty()
                    resolvedCategoryName = categories.firstOrNull()?.name ?: "عام"
                }

                val res = repository.addProduct(
                    name = action.productName,
                    sku = null,
                    categoryId = resolvedCategoryId,
                    categoryName = resolvedCategoryName,
                    unit = action.unit,
                    price = action.price,
                    costPrice = action.costPrice,
                    quantity = action.quantity,
                    minStockThreshold = 5L,
                    imagePath = null
                )
                if (res.isSuccess) {
                    "أُضيف منتج جديد: ${action.productName}"
                } else {
                    "تعذرت إضافة: ${action.productName}"
                }
            }

            is GeminiAppAction.RestockProduct -> {
                val products = (productsState.value as? UiState.Success)?.data.orEmpty()
                val match = findBestProductMatch(action.productQuery, products)
                if (match == null) {
                    "لم يتم العثور على: ${action.productQuery}"
                } else {
                    val newQty = (match.quantity + action.addedQuantity).coerceAtMost(1_000_000L)
                    val res = repository.restockProduct(match.id, newQty)
                    if (res.isSuccess) {
                        "تم تزويد ${match.name} (+${action.addedQuantity})"
                    } else {
                        "تعذر تزويد ${match.name}"
                    }
                }
            }

            is GeminiAppAction.SetTheme -> {
                settingsRepository.updateThemeMode(action.themeMode)
                "المظهر: ${action.themeMode.arabicLabel}"
            }

            is GeminiAppAction.SetCurrency -> {
                settingsRepository.updateCurrency(action.currency)
                repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
                "العملة: ${action.currency.arabicName}"
            }

            is GeminiAppAction.SetReceiptTemplate -> {
                settingsRepository.updateReceiptTemplate(action.template)
                repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
                "القالب: ${action.template.arabicName}"
            }

            is GeminiAppAction.SetTaxRate -> {
                settingsRepository.updateTaxRate(action.taxRatePercent)
                repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
                "الضريبة: ${action.taxRatePercent}%"
            }

            is GeminiAppAction.SetStoreName -> {
                settingsRepository.updateStoreName(action.storeName)
                repository.pushStoreSettingsToCloud(settingsRepository.settingsFlow.first())
                "اسم المتجر: ${action.storeName}"
            }

            GeminiAppAction.OpenSettings -> {
                _geminiUiCommands.emit(GeminiUiCommand.OpenSettings)
                "فتح الإعدادات"
            }

            GeminiAppAction.OpenReceiptDesign -> {
                _geminiUiCommands.emit(GeminiUiCommand.OpenReceiptDesign)
                "فتح مصمم الفواتير"
            }
        }
    }

    fun handleScannedProductCode(rawCode: String): Boolean {
        val clean = extractScanToken(rawCode)
        val products = (productsState.value as? UiState.Success)?.data.orEmpty()
        if (clean.isEmpty()) {
            _snackbarMessage.value = "رمز QR غير مقروء"
            return false
        }
        val normalized = normalizeArabicForMatch(clean)
        val match = products.firstOrNull { it.id.equals(clean, ignoreCase = true) }
            ?: products.firstOrNull { !it.sku.isNullOrBlank() && it.sku.equals(clean, ignoreCase = true) }
            ?: products.firstOrNull { normalizeArabicForMatch(it.name) == normalized }
            ?: products.firstOrNull { !it.sku.isNullOrBlank() && it.sku.contains(clean, ignoreCase = true) }

        if (match == null) {
            _snackbarMessage.value = "لم يتم العثور على منتج مطابق للرمز: $clean"
            return false
        }
        if (match.quantity <= 0L) {
            _snackbarMessage.value = "المنتج \"${match.name}\" نفد من المخزون"
            return false
        }
        val existingQty = _cartQuantities.value[match.id] ?: 0L
        if (existingQty >= match.quantity) {
            _snackbarMessage.value = "بلغت الحد الأقصى المتوفر من \"${match.name}\""
            return false
        }
        _cartQuantities.update { it + (match.id to (existingQty + 1L)) }
        _snackbarMessage.value = "تم تفعيل وإضافة \"${match.name}\" تلقائياً إلى الطلب"
        return true
    }

    private fun extractScanToken(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("PROSALES:", ignoreCase = true)) {
            return trimmed.substringAfter(":").trim()
        }
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val extracted = runCatching {
                val obj = JSONObject(trimmed)
                listOf("sku", "id", "code", "barcode", "name")
                    .firstNotNullOfOrNull { key ->
                        obj.optString(key).takeIf { it.isNotBlank() }
                    }
            }.getOrNull()
            if (!extracted.isNullOrBlank()) return extracted.trim()
        }
        return trimmed
    }

    private fun findBestProductMatch(query: String, products: List<Product>): Product? {
        val normalizedQuery = normalizeArabicForMatch(query)
        if (normalizedQuery.isEmpty() || products.isEmpty()) return null
        return products.firstOrNull { it.id == query }
            ?: products.firstOrNull { it.id.startsWith(query, ignoreCase = true) }
            ?: products.firstOrNull { !it.sku.isNullOrBlank() && it.sku.equals(query, ignoreCase = true) }
            ?: products.firstOrNull { normalizeArabicForMatch(it.name) == normalizedQuery }
            ?: products.firstOrNull { normalizeArabicForMatch(it.name).contains(normalizedQuery) }
            ?: products.firstOrNull { normalizedQuery.contains(normalizeArabicForMatch(it.name)) }
    }

    private fun normalizeArabicForMatch(text: String): String {
        val mapped = buildString(text.length) {
            text.forEach { ch ->
                when (ch) {
                    in '٠'..'٩' -> append((ch - '٠' + '0'.code).toChar())
                    in '۰'..'۹' -> append((ch - '۰' + '0'.code).toChar())
                    else -> append(ch)
                }
            }
        }
        return mapped.trim().lowercase()
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
    }

    private fun routeArabicLabel(route: String): String = when (route) {
        "dashboard" -> "الرئيسية"
        "pos" -> "نقطة البيع"
        "checkout" -> "تشيك أوت"
        "inventory" -> "المخزون"
        "sales" -> "المبيعات"
        else -> route
    }

    private fun computeDashboardMetrics(
        products: List<Product>,
        sales: List<Sale>
    ): DashboardMetrics {
        val startOfToday = startOfDayMillis(Date())
        val todaySales = sales.filter { it.createdAtMillis >= startOfToday }
        val todayTotal = todaySales.sumOf { it.totalAmount }
        val todayProfit = todaySales.sumOf { it.estimatedProfit }
        val todayInvoices = todaySales.size
        val todayUnits = todaySales.sumOf { it.totalUnits }
        val avgBasket = if (todayInvoices > 0) todayTotal / todayInvoices else 0.0

        val lowStock = products
            .filter { it.needsRestock() }
            .sortedWith(compareBy<Product> { it.quantity }.thenBy { it.name })
        val outOfStock = products.count { it.outOfStock() }

        val topProducts = products
            .sortedWith(compareByDescending<Product> { it.totalSold }.thenBy { it.quantity })
            .take(5)

        val inventoryValue = products.sumOf { it.price * it.quantity }

        val dayFmt = SimpleDateFormat("EEE", Locale("ar"))
        val cal = Calendar.getInstance()
        val dayBuckets = (6 downTo 0).map { daysAgo ->
            cal.time = Date()
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val dayStart = startOfDayMillis(cal.time)
            val dayEnd = dayStart + 86_400_000L
            val sum = sales.filter { it.createdAtMillis in dayStart until dayEnd }
                .sumOf { it.totalAmount }
            DailySalesBar(
                dayLabel = if (daysAgo == 0) "اليوم" else dayFmt.format(cal.time),
                totalAmount = sum,
                isToday = daysAgo == 0
            )
        }

        val allTimeTotal = sales.sumOf { it.totalAmount }
        val allTimeProfit = sales.sumOf { it.estimatedProfit }
        val allTimeInvoices = sales.size
        val allTimeUnits = sales.sumOf { it.totalUnits }

        return DashboardMetrics(
            todaySalesTotal = todayTotal,
            todayProfitTotal = todayProfit,
            todayInvoicesCount = todayInvoices,
            todayUnitsSold = todayUnits,
            todayAverageBasket = avgBasket,
            allTimeSalesTotal = allTimeTotal,
            allTimeProfitTotal = allTimeProfit,
            allTimeInvoicesCount = allTimeInvoices,
            allTimeUnitsSold = allTimeUnits,
            totalProductsCount = products.size,
            totalInventoryValue = inventoryValue,
            lowStockProducts = lowStock,
            outOfStockCount = outOfStock,
            topSellingProducts = topProducts,
            last7DaysSales = dayBuckets
        )
    }

    private fun startOfDayMillis(date: Date): Long {
        val cal = Calendar.getInstance()
        cal.time = date
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private companion object {
        const val TAG = "ProSalesVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
