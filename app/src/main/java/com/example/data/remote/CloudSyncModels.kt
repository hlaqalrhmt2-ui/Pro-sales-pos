package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.CategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.model.CurrencyConfig
import com.example.data.model.OrderType
import com.example.data.model.PaymentMethod
import com.example.data.model.ReceiptTemplate
import com.example.data.model.StoreSettings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorHex: String = "#2563EB",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): CategoryEntity = CategoryEntity(
        id = id,
        name = name.ifBlank { "عام" },
        colorHex = colorHex.ifBlank { "#2563EB" },
        createdAtMillis = createdAtMillis
    )

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(50).ifEmpty { "عام" },
        "colorHex" to colorHex.trim().take(9).ifEmpty { "#2563EB" },
        "createdAtMillis" to createdAtMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(50).ifEmpty { "عام" },
        "colorHex" to colorHex.trim().take(9).ifEmpty { "#2563EB" },
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudProduct(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String? = null,
    val categoryId: String = "",
    val categoryName: String = "",
    val unit: String = "قطعة",
    val price: Double = 0.0,
    val costPrice: Double = 0.0,
    val quantity: Long = 0L,
    val minStockThreshold: Long = 5L,
    val totalSold: Long = 0L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(existingLocalImagePath: String?): ProductEntity = ProductEntity(
        id = id,
        name = name,
        sku = sku,
        categoryId = categoryId,
        categoryName = categoryName.ifBlank { "عام" },
        unit = unit.ifBlank { "قطعة" },
        price = price.coerceAtLeast(0.0),
        costPrice = costPrice.coerceAtLeast(0.0),
        quantity = quantity.coerceAtLeast(0L),
        minStockThreshold = minStockThreshold.coerceAtLeast(0L),
        totalSold = totalSold.coerceAtLeast(0L),
        imagePath = existingLocalImagePath,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(100),
        "sku" to sku?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
        "categoryId" to categoryId.trim().take(128),
        "categoryName" to categoryName.trim().take(50).ifEmpty { "عام" },
        "unit" to unit.trim().take(20).ifEmpty { "قطعة" },
        "price" to price.coerceIn(0.0, 10_000_000.0),
        "costPrice" to costPrice.coerceIn(0.0, 10_000_000.0),
        "quantity" to quantity.coerceIn(0L, 1_000_000L),
        "minStockThreshold" to minStockThreshold.coerceIn(0L, 1_000_000L),
        "totalSold" to totalSold.coerceIn(0L, 100_000_000L),
        "createdAtMillis" to createdAtMillis.coerceAtLeast(0L),
        "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>

    @Suppress("UNCHECKED_CAST")
    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(100),
        "sku" to sku?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
        "categoryId" to categoryId.trim().take(128),
        "categoryName" to categoryName.trim().take(50).ifEmpty { "عام" },
        "unit" to unit.trim().take(20).ifEmpty { "قطعة" },
        "price" to price.coerceIn(0.0, 10_000_000.0),
        "costPrice" to costPrice.coerceIn(0.0, 10_000_000.0),
        "quantity" to quantity.coerceIn(0L, 1_000_000L),
        "minStockThreshold" to minStockThreshold.coerceIn(0L, 1_000_000L),
        "totalSold" to totalSold.coerceIn(0L, 100_000_000L),
        "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class CloudSale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val orderNumber: String = "",
    val orderType: String = OrderType.TAKEAWAY.name,
    val customerName: String? = null,
    val subtotalAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val estimatedProfit: Double = 0.0,
    val currencyCode: String = CurrencyConfig.JOD.code,
    val itemCount: Long = 0L,
    val totalUnits: Long = 0L,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val note: String? = null,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): SaleEntity = SaleEntity(
        id = id,
        invoiceNumber = invoiceNumber,
        orderNumber = orderNumber,
        orderType = OrderType.fromRaw(orderType).name,
        customerName = customerName,
        subtotalAmount = subtotalAmount.coerceAtLeast(0.0),
        discountAmount = discountAmount.coerceAtLeast(0.0),
        taxAmount = taxAmount.coerceAtLeast(0.0),
        totalAmount = totalAmount.coerceAtLeast(0.0),
        estimatedProfit = estimatedProfit,
        currencyCode = CurrencyConfig.fromCode(currencyCode).code,
        itemCount = itemCount.coerceAtLeast(0L),
        totalUnits = totalUnits.coerceAtLeast(0L),
        paymentMethod = PaymentMethod.fromRaw(paymentMethod).name,
        note = note,
        createdAtMillis = createdAtMillis
    )

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "invoiceNumber" to invoiceNumber.trim().take(60),
        "orderNumber" to orderNumber.trim().take(30),
        "orderType" to OrderType.fromRaw(orderType).name,
        "customerName" to customerName?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
        "subtotalAmount" to subtotalAmount.coerceAtLeast(0.0),
        "discountAmount" to discountAmount.coerceAtLeast(0.0),
        "taxAmount" to taxAmount.coerceAtLeast(0.0),
        "totalAmount" to totalAmount.coerceAtLeast(0.0),
        "estimatedProfit" to estimatedProfit,
        "currencyCode" to CurrencyConfig.fromCode(currencyCode).code,
        "itemCount" to itemCount.coerceAtLeast(0L),
        "totalUnits" to totalUnits.coerceAtLeast(0L),
        "paymentMethod" to PaymentMethod.fromRaw(paymentMethod).name,
        "note" to note?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
        "createdAtMillis" to createdAtMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class CloudSaleItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val saleId: String = "",
    val productId: String = "",
    val productName: String = "",
    val unitPrice: Double = 0.0,
    val costPrice: Double = 0.0,
    val quantity: Long = 1L,
    val lineTotal: Double = 0.0,
    val addOns: String? = null,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): SaleItemEntity = SaleItemEntity(
        id = id,
        saleId = saleId,
        productId = productId,
        productName = productName,
        unitPrice = unitPrice.coerceAtLeast(0.0),
        costPrice = costPrice.coerceAtLeast(0.0),
        quantity = quantity.coerceAtLeast(1L),
        lineTotal = lineTotal.coerceAtLeast(0.0),
        addOns = addOns,
        createdAtMillis = createdAtMillis
    )

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "saleId" to saleId.trim().take(128),
        "productId" to productId.trim().take(128),
        "productName" to productName.trim().take(100),
        "unitPrice" to unitPrice.coerceAtLeast(0.0),
        "costPrice" to costPrice.coerceAtLeast(0.0),
        "quantity" to quantity.coerceAtLeast(1L),
        "lineTotal" to lineTotal.coerceAtLeast(0.0),
        "addOns" to addOns?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
        "createdAtMillis" to createdAtMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class CloudStoreSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storeName: String = "مطعم ومتجر الخير",
    val storeSubtitleOrAddress: String = "",
    val currencyCode: String = CurrencyConfig.JOD.code,
    val taxRatePercent: Double = 0.0,
    val receiptTemplate: String = ReceiptTemplate.RESTAURANT_TICKET.name,
    val showLogoOnReceipt: Boolean = true,
    val showOrderNumberOnReceipt: Boolean = true,
    val showBarcodeOnReceipt: Boolean = true,
    val receiptFooterText: String = "شكراً لزيارتكم • نتشرف بخدمتكم",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun createMap(uid: String, settings: StoreSettings): Map<String, Any> = mapOf(
            "userId" to uid,
            "storeName" to settings.storeName.trim().take(50).ifEmpty { "مطعم ومتجر الخير" },
            "storeSubtitleOrAddress" to settings.storeSubtitleOrAddress.trim().take(90),
            "currencyCode" to settings.currency.code,
            "taxRatePercent" to settings.taxRatePercent.coerceIn(0.0, 50.0),
            "receiptTemplate" to settings.receiptTemplate.name,
            "showLogoOnReceipt" to settings.showLogoOnReceipt,
            "showOrderNumberOnReceipt" to settings.showOrderNumberOnReceipt,
            "showBarcodeOnReceipt" to settings.showBarcodeOnReceipt,
            "receiptFooterText" to settings.receiptFooterText.trim().take(120)
                .ifEmpty { "شكراً لزيارتكم • نتشرف بخدمتكم" },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun updateMap(settings: StoreSettings): Map<String, Any> = mapOf(
            "storeName" to settings.storeName.trim().take(50).ifEmpty { "مطعم ومتجر الخير" },
            "storeSubtitleOrAddress" to settings.storeSubtitleOrAddress.trim().take(90),
            "currencyCode" to settings.currency.code,
            "taxRatePercent" to settings.taxRatePercent.coerceIn(0.0, 50.0),
            "receiptTemplate" to settings.receiptTemplate.name,
            "showLogoOnReceipt" to settings.showLogoOnReceipt,
            "showOrderNumberOnReceipt" to settings.showOrderNumberOnReceipt,
            "showBarcodeOnReceipt" to settings.showBarcodeOnReceipt,
            "receiptFooterText" to settings.receiptFooterText.trim().take(120)
                .ifEmpty { "شكراً لزيارتكم • نتشرف بخدمتكم" },
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

fun CategoryEntity.toCloud(): CloudCategory = CloudCategory(
    id = id,
    name = name,
    colorHex = colorHex,
    createdAtMillis = createdAtMillis
)

fun ProductEntity.toCloud(): CloudProduct = CloudProduct(
    id = id,
    name = name,
    sku = sku,
    categoryId = categoryId,
    categoryName = categoryName,
    unit = unit,
    price = price,
    costPrice = costPrice,
    quantity = quantity,
    minStockThreshold = minStockThreshold,
    totalSold = totalSold,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun SaleEntity.toCloud(): CloudSale = CloudSale(
    id = id,
    invoiceNumber = invoiceNumber,
    orderNumber = orderNumber,
    orderType = orderType,
    customerName = customerName,
    subtotalAmount = subtotalAmount,
    discountAmount = discountAmount,
    taxAmount = taxAmount,
    totalAmount = totalAmount,
    estimatedProfit = estimatedProfit,
    currencyCode = currencyCode,
    itemCount = itemCount,
    totalUnits = totalUnits,
    paymentMethod = paymentMethod,
    note = note,
    createdAtMillis = createdAtMillis
)

fun SaleItemEntity.toCloud(): CloudSaleItem = CloudSaleItem(
    id = id,
    saleId = saleId,
    productId = productId,
    productName = productName,
    unitPrice = unitPrice,
    costPrice = costPrice,
    quantity = quantity,
    lineTotal = lineTotal,
    addOns = addOns,
    createdAtMillis = createdAtMillis
)
