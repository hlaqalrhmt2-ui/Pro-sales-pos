package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.repository.AppUpdateCheckState
import com.example.data.repository.AppUpdateHelper
import com.example.data.repository.PosRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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

class ProSalesViewModel(
    private val repository: PosRepository,
    private val settingsRepository: StoreSettingsRepository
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
            val todayCount = sales.count { it.createdAtMillis >= startOfToday }
            "#${101 + todayCount}"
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

    fun updateCurrency(currency: CurrencyConfig) {
        viewModelScope.launch {
            settingsRepository.updateCurrency(currency)
            _snackbarMessage.value = "تم تغيير العملة إلى ${currency.arabicName} (${currency.symbol})"
        }
    }

    fun updateStoreSettings(storeName: String, currency: CurrencyConfig, taxRatePercent: Double) {
        viewModelScope.launch {
            settingsRepository.updateStoreName(storeName)
            settingsRepository.updateCurrency(currency)
            settingsRepository.updateTaxRate(taxRatePercent)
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

    fun toggleCartItemAddOnChip(productId: String, addOnTag: String) {
        val existing = _cartAddOns.value[productId].orEmpty()
        val tokens = existing.split("،")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableList()
        if (tokens.contains(addOnTag)) {
            tokens.remove(addOnTag)
        } else {
            tokens.add(addOnTag)
        }
        updateCartItemAddOns(productId, tokens.joinToString("، "))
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

    fun addSuggestedCategories() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addSuggestedCategories()
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "تمت إضافة التصنيفات المقترحة"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "تعذر إضافة التصنيفات"
            }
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
