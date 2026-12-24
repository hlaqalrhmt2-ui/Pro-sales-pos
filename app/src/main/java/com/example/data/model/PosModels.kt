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

enum class AppThemeMode(val arabicLabel: String) {
    SYSTEM("تلقائي"),
    LIGHT("نهاري"),
    DARK("ليلي");

    companion object {
        fun fromRaw(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class ReceiptTemplate(
    val arabicName: String,
    val subtitle: String,
    val accentHex: String
) {
    RESTAURANT_TICKET(
        arabicName = "تذكرة مطاعم وكافيهات",
        subtitle = "رقم طلب بارز وتنسيق مثالي لإضافات الزبائن",
        accentHex = "#0F172A"
    ),
    CLASSIC_THERMAL(
        arabicName = "حراري كلاسيكي",
        subtitle = "أبيض وأسود عالي التباين لطابعات الكاشير",
        accentHex = "#1E293B"
    ),
    MODERN_GRADIENT(
        arabicName = "عصري متدرج",
        subtitle = "شريط لوني عصري وبطاقات مريحة للعين",
        accentHex = "#1D4ED8"
    ),
    LUXURY_DARK(
        arabicName = "فاخر داكن",
        subtitle = "ترويسة داكنة فخمة مع لمسات ذهبية أنيقة",
        accentHex = "#B45309"
    ),
    MINIMAL_COMPACT(
        arabicName = "بسيط وموفّر للورق",
        subtitle = "مضغوط وواضح لتقليل طول الإيصال",
        accentHex = "#475569"
    ),
    BUSINESS_GRID(
        arabicName = "تجاري مفصّل",
        subtitle = "جداول مؤطرة واضحة للفواتير الضريبية",
        accentHex = "#0369A1"
    ),
    FRESH_EMERALD(
        arabicName = "أخضر عصري",
        subtitle = "ألوان نضرة مناسبة للمخابز والمطاعم الصحية",
        accentHex = "#0F766E"
    ),
    ROYAL_FRAME(
        arabicName = "إطار ملكي",
        subtitle = "إطار كامل وشعار متوسط بطابع رسمي",
        accentHex = "#6D28D9"
    );

    companion object {
        fun fromRaw(raw: String?): ReceiptTemplate =
            entries.firstOrNull { it.name == raw } ?: RESTAURANT_TICKET
    }
}

data class StoreSettings(
    val storeName: String = "",
    val storeSubtitleOrAddress: String = "",
    val storeLogoPath: String? = null,
    val currency: CurrencyConfig = CurrencyConfig.JOD,
    val taxRatePercent: Double = 0.0,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val receiptTemplate: ReceiptTemplate = ReceiptTemplate.RESTAURANT_TICKET,
    val showLogoOnReceipt: Boolean = true,
    val showOrderNumberOnReceipt: Boolean = true,
    val showBarcodeOnReceipt: Boolean = true,
    val receiptFooterText: String = "شكراً لزيارتكم • نتشرف بخدمتكم",
    val updateRepoSlug: String = "",
    val hasSkippedSignIn: Boolean = false,
    val hasCompletedOnboarding: Boolean = false
) {
    fun displayStoreName(): String = storeName.trim().ifEmpty { "متجري" }
}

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
    val imagePath: String? = null,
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
