package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.CategoryEntity
import com.example.data.local.ProSalesDatabase
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StoreSettingsRepository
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
import com.example.data.remote.CloudCategory
import com.example.data.remote.CloudProduct
import com.example.data.remote.CloudSale
import com.example.data.remote.CloudSaleItem
import com.example.data.remote.CloudStoreSettings
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.toCloud
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class PosRepository(
    private val db: ProSalesDatabase,
    private val cloudSync: CloudSyncRepository? = null
) {
    private val dao = db.posDao()
    private val cloudScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastSyncedCategoryIds: Set<String> = emptySet()
    private var lastSyncedProductIds: Set<String> = emptySet()
    private var lastSyncedSaleIds: Set<String> = emptySet()

    fun observeCategories(): Flow<List<Category>> =
        dao.observeCategories().map { list -> list.map { it.toDomain() } }

    fun observeProducts(): Flow<List<Product>> =
        dao.observeProducts().map { list -> list.map { it.toDomain() } }

    fun observeSales(): Flow<List<Sale>> =
        dao.observeSales().map { list -> list.map { it.toDomain() } }

    fun observeTodaySales(startOfDayMillis: Long): Flow<List<Sale>> =
        dao.observeSalesSince(startOfDayMillis).map { list -> list.map { it.toDomain() } }

    suspend fun addCategory(name: String, colorHex: String = "#2563EB"): Result<String> {
        return try {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty() && trimmed.length <= 50) {
                "اسم التصنيف يجب أن يكون بين ١ و٥٠ حرفاً"
            }
            val id = UUID.randomUUID().toString()
            val safeColor = colorHex.trim().takeIf { it.length in 4..9 } ?: "#2563EB"
            val entity = CategoryEntity(
                id = id,
                name = trimmed,
                colorHex = safeColor,
                createdAtMillis = System.currentTimeMillis()
            )
            dao.insertCategory(entity)
            cloudSync?.let { sync ->
                cloudScope.launch { sync.upsertCategory(entity.toCloud()) }
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addSuggestedCategories(): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val presets = listOf(
                "مشروبات" to "#2563EB",
                "مخبوزات" to "#F59E0B",
                "إلكترونيات" to "#0D9488",
                "مستلزمات يومية" to "#7C3AED"
            ).mapIndexed { index, (name, hex) ->
                CategoryEntity(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    colorHex = hex,
                    createdAtMillis = now + index
                )
            }
            dao.insertCategories(presets)
            cloudSync?.let { sync ->
                cloudScope.launch { presets.forEach { sync.upsertCategory(it.toCloud()) } }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        return try {
            require(categoryId.isNotBlank()) { "معرف التصنيف غير صالح" }
            dao.deleteCategoryById(categoryId)
            cloudSync?.let { sync ->
                cloudScope.launch { sync.deleteCategory(categoryId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addProduct(
        name: String,
        sku: String?,
        categoryId: String,
        categoryName: String,
        unit: String,
        price: Double,
        costPrice: Double,
        quantity: Long,
        minStockThreshold: Long,
        imagePath: String? = null
    ): Result<Unit> {
        return try {
            val cleanName = name.trim()
            val cleanSku = sku?.trim()?.takeIf { it.isNotEmpty() }
            val cleanCategoryName = categoryName.trim().ifEmpty { "عام" }.take(50)
            val cleanUnit = unit.trim().ifEmpty { "قطعة" }.take(20)
            require(cleanName.isNotEmpty() && cleanName.length <= 100) {
                "اسم المنتج يجب أن يكون بين ١ و١٠٠ حرف"
            }
            require(price in 0.0..10_000_000.0) { "السعر غير صالح" }
            require(costPrice in 0.0..10_000_000.0) { "سعر التكلفة غير صالح" }
            require(quantity in 0L..1_000_000L) { "الكمية غير صالحة" }
            require(minStockThreshold in 0L..1_000_000L) { "حد التنبيه غير صالح" }

            val now = System.currentTimeMillis()
            val entity = ProductEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                sku = cleanSku,
                categoryId = categoryId.trim(),
                categoryName = cleanCategoryName,
                unit = cleanUnit,
                price = price,
                costPrice = costPrice,
                quantity = quantity,
                minStockThreshold = minStockThreshold,
                totalSold = 0L,
                imagePath = imagePath?.trim()?.takeIf { it.isNotEmpty() },
                createdAtMillis = now,
                updatedAtMillis = now
            )
            dao.insertProduct(entity)
            cloudSync?.let { sync ->
                cloudScope.launch { sync.upsertProduct(entity.toCloud()) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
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
        imagePath: String? = null
    ): Result<Unit> {
        return try {
            require(productId.isNotBlank()) { "معرف المنتج غير صالح" }
            val cleanName = name.trim()
            val cleanSku = sku?.trim()?.takeIf { it.isNotEmpty() }
            val cleanCategoryName = categoryName.trim().ifEmpty { "عام" }.take(50)
            val cleanUnit = unit.trim().ifEmpty { "قطعة" }.take(20)
            require(cleanName.isNotEmpty() && cleanName.length <= 100) {
                "اسم المنتج يجب أن يكون بين ١ و١٠٠ حرف"
            }
            require(price in 0.0..10_000_000.0) { "السعر غير صالح" }
            require(costPrice in 0.0..10_000_000.0) { "سعر التكلفة غير صالح" }
            require(quantity in 0L..1_000_000L) { "الكمية غير صالحة" }
            require(minStockThreshold in 0L..1_000_000L) { "حد التنبيه غير صالح" }

            dao.updateProductDetails(
                productId = productId,
                name = cleanName,
                sku = cleanSku,
                categoryId = categoryId.trim(),
                categoryName = cleanCategoryName,
                unit = cleanUnit,
                price = price,
                costPrice = costPrice,
                quantity = quantity,
                minStockThreshold = minStockThreshold,
                imagePath = imagePath?.trim()?.takeIf { it.isNotEmpty() },
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.getProductById(productId)?.let { updated ->
                cloudSync?.let { sync ->
                    cloudScope.launch { sync.upsertProduct(updated.toCloud()) }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restockProduct(productId: String, newQuantity: Long): Result<Unit> {
        return try {
            require(productId.isNotBlank()) { "معرف المنتج غير صالح" }
            require(newQuantity in 0L..1_000_000L) { "الكمية غير صالحة" }
            dao.updateProductQuantity(
                productId = productId,
                quantity = newQuantity,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.getProductById(productId)?.let { updated ->
                cloudSync?.let { sync ->
                    cloudScope.launch { sync.upsertProduct(updated.toCloud()) }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        return try {
            require(productId.isNotBlank()) { "معرف المنتج غير صالح" }
            dao.deleteProductById(productId)
            cloudSync?.let { sync ->
                cloudScope.launch { sync.deleteProduct(productId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeSale(
        cartItems: List<CartLineItem>,
        paymentMethod: PaymentMethod,
        discountAmount: Double,
        taxRatePercent: Double,
        currency: CurrencyConfig,
        note: String?,
        orderType: OrderType = OrderType.TAKEAWAY,
        customerName: String? = null
    ): Result<CheckoutReceipt> {
        return try {
            require(cartItems.isNotEmpty()) { "السلة فارغة" }
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val cleanCustomerName = customerName?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
            val saleId = UUID.randomUUID().toString()
            val invoiceNumber = generateInvoiceNumber()
            val now = System.currentTimeMillis()
            val startOfToday = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            lateinit var savedSaleEntity: SaleEntity
            val updatedProductEntities = mutableListOf<ProductEntity>()
            val saleItemsToSync = mutableListOf<SaleItemEntity>()

            val receipt = db.withTransaction {
                val todayOrderCount = dao.countSalesSince(startOfToday)
                val resolvedOrderNum = "#${101 + todayOrderCount}"
                val lowStockAfterSale = mutableListOf<Product>()
                var subtotal = 0.0
                var grossProfitBeforeDiscount = 0.0
                var totalUnits = 0L

                cartItems.forEach { line ->
                    val current = dao.getProductById(line.product.id)
                        ?: throw IllegalStateException("المنتج غير موجود: ${line.product.name}")
                    if (current.quantity < line.quantity) {
                        throw IllegalStateException(
                            "الكمية المتوفرة غير كافية للمنتج \"${current.name}\" (المتاح: ${current.quantity})"
                        )
                    }

                    val newQty = current.quantity - line.quantity
                    val newSold = current.totalSold + line.quantity
                    val lineTotal = current.price * line.quantity
                    subtotal += lineTotal
                    totalUnits += line.quantity

                    if (current.costPrice > 0.0) {
                        grossProfitBeforeDiscount += (current.price - current.costPrice) * line.quantity
                    }

                    dao.updateStockAfterSale(
                        productId = current.id,
                        quantity = newQty,
                        totalSold = newSold,
                        updatedAtMillis = now
                    )

                    val updatedEntity = current.copy(
                        quantity = newQty,
                        totalSold = newSold,
                        updatedAtMillis = now
                    )
                    updatedProductEntities += updatedEntity
                    val updatedDomain = updatedEntity.toDomain()

                    if (updatedDomain.needsRestock()) {
                        lowStockAfterSale += updatedDomain
                    }

                    val cleanAddOns = line.addOns.trim().takeIf { it.isNotEmpty() }?.take(160)
                    saleItemsToSync += SaleItemEntity(
                        id = UUID.randomUUID().toString(),
                        saleId = saleId,
                        productId = current.id,
                        productName = current.name,
                        unitPrice = current.price,
                        costPrice = current.costPrice,
                        quantity = line.quantity,
                        lineTotal = lineTotal,
                        addOns = cleanAddOns,
                        createdAtMillis = now
                    )
                }

                val safeDiscount = discountAmount.coerceIn(0.0, subtotal)
                val taxableBase = (subtotal - safeDiscount).coerceAtLeast(0.0)
                val taxAmount = taxableBase * (taxRatePercent.coerceIn(0.0, 50.0) / 100.0)
                val totalAmount = taxableBase + taxAmount
                val estimatedProfit = (grossProfitBeforeDiscount - safeDiscount).coerceAtLeast(0.0)

                savedSaleEntity = SaleEntity(
                    id = saleId,
                    invoiceNumber = invoiceNumber,
                    orderNumber = resolvedOrderNum,
                    orderType = orderType.name,
                    customerName = cleanCustomerName,
                    subtotalAmount = subtotal,
                    discountAmount = safeDiscount,
                    taxAmount = taxAmount,
                    totalAmount = totalAmount,
                    estimatedProfit = estimatedProfit,
                    currencyCode = currency.code,
                    itemCount = cartItems.size.toLong(),
                    totalUnits = totalUnits,
                    paymentMethod = paymentMethod.name,
                    note = cleanNote,
                    createdAtMillis = now
                )

                dao.insertSale(savedSaleEntity)
                dao.insertSaleItems(saleItemsToSync)

                CheckoutReceipt(
                    saleId = saleId,
                    invoiceNumber = invoiceNumber,
                    orderNumber = resolvedOrderNum,
                    orderType = orderType,
                    customerName = cleanCustomerName,
                    subtotalAmount = subtotal,
                    discountAmount = safeDiscount,
                    taxAmount = taxAmount,
                    totalAmount = totalAmount,
                    currency = currency,
                    totalUnits = totalUnits,
                    paymentMethod = paymentMethod,
                    items = cartItems,
                    lowStockAlerts = lowStockAfterSale,
                    note = cleanNote
                )
            }

            cloudSync?.let { sync ->
                cloudScope.launch {
                    sync.recordSaleWithItemsAndStock(
                        sale = savedSaleEntity.toCloud(),
                        items = saleItemsToSync.map { it.toCloud() },
                        updatedProducts = updatedProductEntities.map { it.toCloud() }
                    )
                }
            }

            Result.success(receipt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSaleItems(saleId: String): Result<List<SaleItem>> {
        return try {
            require(saleId.isNotBlank()) { "معرف الفاتورة غير صالح" }
            val items = dao.getSaleItems(saleId).map { it.toDomain() }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSale(saleId: String, restoreStock: Boolean = true): Result<Unit> {
        return try {
            require(saleId.isNotBlank()) { "معرف الفاتورة غير صالح" }
            val now = System.currentTimeMillis()
            val deletedItemIds = mutableListOf<String>()
            val restoredProducts = mutableListOf<ProductEntity>()
            db.withTransaction {
                val items = dao.getSaleItems(saleId)
                items.forEach { item -> deletedItemIds += item.id }
                if (restoreStock) {
                    items.forEach { item ->
                        if (item.quantity > 0L) {
                            dao.restoreStockAfterSaleDelete(
                                productId = item.productId,
                                qtyDelta = item.quantity,
                                updatedAtMillis = now
                            )
                            dao.getProductById(item.productId)?.let { restoredProducts += it }
                        }
                    }
                }
                dao.deleteSaleById(saleId)
            }
            cloudSync?.let { sync ->
                cloudScope.launch {
                    sync.deleteSaleWithItemsAndStock(
                        saleId = saleId,
                        saleItemIds = deletedItemIds,
                        restoredProducts = restoredProducts.map { it.toCloud() }
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun performInitialCloudMerge(
        userId: String,
        settingsRepo: StoreSettingsRepository
    ): Result<Unit> {
        val sync = cloudSync ?: return Result.success(Unit)
        return try {
            val cloudSnapshot = sync.fetchAllCloudIdsSnapshot(userId)
                ?: return Result.failure(IllegalStateException("تعذر الاتصال بالسحابة حالياً"))

            val cloudCatIds = cloudSnapshot.categories.map { it.id }.toSet()
            val cloudProdMap = cloudSnapshot.products.associateBy { it.id }
            val cloudSaleIds = cloudSnapshot.sales.map { it.id }.toSet()
            val cloudItemIds = cloudSnapshot.saleItems.map { it.id }.toSet()

            // Push local records missing from cloud (e.g. created offline before sign-in)
            dao.getAllCategoriesOnce().filter { it.id !in cloudCatIds }.forEach { localCat ->
                sync.upsertCategory(localCat.toCloud())
            }
            dao.getAllProductsOnce().forEach { localProd ->
                val remoteProd = cloudProdMap[localProd.id]
                if (remoteProd == null || localProd.updatedAtMillis > remoteProd.updatedAtMillis) {
                    sync.upsertProduct(localProd.toCloud())
                }
            }
            val missingSales = dao.getAllSalesOnce().filter { it.id !in cloudSaleIds }
            val allLocalItems = dao.getAllSaleItemsOnce()
            missingSales.forEach { localSale ->
                val items = allLocalItems.filter { it.saleId == localSale.id && it.id !in cloudItemIds }
                sync.recordSaleWithItemsAndStock(
                    sale = localSale.toCloud(),
                    items = items.map { it.toCloud() },
                    updatedProducts = emptyList()
                )
            }

            if (cloudSnapshot.storeSettings == null) {
                val localSettings = settingsRepo.settingsFlow.first()
                sync.upsertStoreSettings(localSettings)
            }

            // Pull cloud records down into Room
            applyRemoteCategories(cloudSnapshot.categories)
            applyRemoteProducts(cloudSnapshot.products)
            applyRemoteSales(cloudSnapshot.sales)
            applyRemoteSaleItems(cloudSnapshot.saleItems)
            cloudSnapshot.storeSettings?.let { applyRemoteStoreSettings(it, settingsRepo) }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun applyRemoteCategories(remote: List<CloudCategory>) {
        val remoteIds = remote.map { it.id }.toSet()
        val deletedRemoteIds = lastSyncedCategoryIds - remoteIds
        lastSyncedCategoryIds = remoteIds
        db.withTransaction {
            if (remote.isNotEmpty()) {
                dao.insertCategories(remote.map { it.toEntity() })
            }
            deletedRemoteIds.forEach { dao.deleteCategoryById(it) }
        }
    }

    suspend fun applyRemoteProducts(remote: List<CloudProduct>) {
        val remoteIds = remote.map { it.id }.toSet()
        val deletedRemoteIds = lastSyncedProductIds - remoteIds
        lastSyncedProductIds = remoteIds
        db.withTransaction {
            val localById = dao.getAllProductsOnce().associateBy { it.id }
            val toUpsert = remote.mapNotNull { cloudProd ->
                val local = localById[cloudProd.id]
                if (local == null || cloudProd.updatedAtMillis >= local.updatedAtMillis) {
                    cloudProd.toEntity(existingLocalImagePath = local?.imagePath)
                } else {
                    null
                }
            }
            if (toUpsert.isNotEmpty()) {
                dao.insertProducts(toUpsert)
            }
            deletedRemoteIds.forEach { dao.deleteProductById(it) }
        }
    }

    suspend fun applyRemoteSales(remote: List<CloudSale>) {
        val remoteIds = remote.map { it.id }.toSet()
        val deletedRemoteIds = lastSyncedSaleIds - remoteIds
        lastSyncedSaleIds = remoteIds
        db.withTransaction {
            if (remote.isNotEmpty()) {
                dao.insertSales(remote.map { it.toEntity() })
            }
            deletedRemoteIds.forEach { dao.deleteSaleById(it) }
        }
    }

    suspend fun applyRemoteSaleItems(remote: List<CloudSaleItem>) {
        if (remote.isEmpty()) return
        dao.insertSaleItems(remote.map { it.toEntity() })
    }

    suspend fun applyRemoteStoreSettings(
        cloud: CloudStoreSettings,
        settingsRepo: StoreSettingsRepository
    ) {
        val current = settingsRepo.settingsFlow.first()
        settingsRepo.applySyncedSettings(
            storeName = cloud.storeName,
            storeSubtitleOrAddress = cloud.storeSubtitleOrAddress,
            currency = CurrencyConfig.fromCode(cloud.currencyCode),
            taxRatePercent = cloud.taxRatePercent,
            receiptTemplate = ReceiptTemplate.fromRaw(cloud.receiptTemplate),
            showLogo = cloud.showLogoOnReceipt,
            showOrderNumber = cloud.showOrderNumberOnReceipt,
            showBarcode = cloud.showBarcodeOnReceipt,
            footerText = cloud.receiptFooterText,
            existingLogoPath = current.storeLogoPath
        )
    }

    fun pushStoreSettingsToCloud(settings: StoreSettings) {
        cloudSync?.let { sync ->
            cloudScope.launch { sync.upsertStoreSettings(settings) }
        }
    }

    private fun generateInvoiceNumber(): String {
        val stamp = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date())
        val suffix = (10..99).random()
        return "PS-$stamp-$suffix"
    }
}
