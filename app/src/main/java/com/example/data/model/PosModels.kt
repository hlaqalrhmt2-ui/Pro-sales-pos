package com.example.data.model

enum class CurrencyConfig(
    val code: String,
    val arabicName: String,
    val symbol: String,
    val decimals: Int
) {
    JOD("JOD", "دينار أردني", "د.أ", 3),
    SAR("SAR", "ريال سعودي", "ر.س", 2),
    AED("AED", "درهم إماراتي", "د.إ", 2),
    KWD("KWD", "دينار كويتي", "د.ك", 3),
    QAR("QAR", "ريال قطري", "ر.ق", 2),
    BHD("BHD", "دينار بحريني", "د.ب", 3),
    OMR("OMR", "ريال عماني", "ر.ع", 3),
    EGP("EGP", "جنيه مصري", "ج.م", 2),
    IQD("IQD", "دينار عراقي", "د.ع", 0),
    USD("USD", "دولار أمريكي", "$", 2),
    EUR("EUR", "يورو", "€", 2);

    companion object {
        fun fromCode(code: String?): CurrencyConfig =
            entries.firstOrNull { it.code == code } ?: JOD
    }
}

data class StoreSettings(
    val storeName: String = "ProSales",
    val currency: CurrencyConfig = CurrencyConfig.JOD,
    val taxRatePercent: Double = 0.0
)

enum class PaymentMethod(val arabicLabel: String) {
    CASH("نقداً"),
    CARD("بطاقة مدى / ائتمان"),
    TRANSFER("تحويل بنكي");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class OrderType(val arabicLabel: String) {
    TAKEAWAY("سفري"),
    DINE_IN("محلي"),
    DELIVERY("توصيل");

    companion object {
        fun fromRaw(raw: String?): OrderType =
            entries.firstOrNull { it.name == raw } ?: TAKEAWAY
    }
}

data class Category(
    val id: String = "",
    val name: String = "",
    val colorHex: String = "#2563EB",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class Product(
    val id: String = "",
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
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun needsRestock(): Boolean = quantity <= minStockThreshold
    fun outOfStock(): Boolean = quantity <= 0L
    fun unitProfit(): Double = if (costPrice > 0.0) (price - costPrice) else 0.0
}

data class Sale(
    val id: String = "",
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
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun resolvedPaymentMethod(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
    fun resolvedCurrency(): CurrencyConfig = CurrencyConfig.fromCode(currencyCode)
    fun resolvedOrderType(): OrderType = OrderType.fromRaw(orderType)
    fun displayOrderNumber(): String = orderNumber.ifBlank { "#${invoiceNumber.takeLast(4)}" }
}

data class SaleItem(
    val id: String = "",
    val saleId: String = "",
    val productId: String = "",
    val productName: String = "",
    val unitPrice: Double = 0.0,
    val costPrice: Double = 0.0,
    val quantity: Long = 0L,
    val lineTotal: Double = 0.0,
    val addOns: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class CartLineItem(
    val product: Product,
    val quantity: Long,
    val addOns: String = ""
) {
    val lineTotal: Double get() = product.price * quantity
}

data class CheckoutReceipt(
    val saleId: String,
    val invoiceNumber: String,
    val orderNumber: String,
    val orderType: OrderType = OrderType.TAKEAWAY,
    val customerName: String? = null,
    val subtotalAmount: Double,
    val discountAmount: Double,
    val taxAmount: Double,
    val totalAmount: Double,
    val currency: CurrencyConfig,
    val totalUnits: Long,
    val paymentMethod: PaymentMethod,
    val items: List<CartLineItem>,
    val lowStockAlerts: List<Product>,
    val note: String? = null
)
