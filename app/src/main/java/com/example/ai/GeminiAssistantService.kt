package com.example.ai

import android.util.Log
import com.example.data.model.AppThemeMode
import com.example.data.model.CartLineItem
import com.example.data.model.Category
import com.example.data.model.CurrencyConfig
import com.example.data.model.Product
import com.example.data.model.ReceiptTemplate
import com.example.data.model.Sale
import com.example.data.model.StoreSettings
import com.example.ui.state.DashboardMetrics
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

sealed interface GeminiAppAction {
    data class Navigate(val targetRoute: String) : GeminiAppAction
    data class AddToCart(val productQuery: String, val quantity: Long, val addOns: String?) : GeminiAppAction
    data class RemoveFromCart(val productQuery: String) : GeminiAppAction
    data class SetCartItemAddOns(val productQuery: String, val addOns: String) : GeminiAppAction
    data object ClearCart : GeminiAppAction
    data class AddProduct(
        val productName: String,
        val price: Double,
        val costPrice: Double,
        val quantity: Long,
        val unit: String,
        val categoryName: String
    ) : GeminiAppAction
    data class RestockProduct(val productQuery: String, val addedQuantity: Long) : GeminiAppAction
    data class SetTheme(val themeMode: AppThemeMode) : GeminiAppAction
    data class SetCurrency(val currency: CurrencyConfig) : GeminiAppAction
    data class SetReceiptTemplate(val template: ReceiptTemplate) : GeminiAppAction
    data class SetTaxRate(val taxRatePercent: Double) : GeminiAppAction
    data class SetStoreName(val storeName: String) : GeminiAppAction
    data object OpenSettings : GeminiAppAction
    data object OpenReceiptDesign : GeminiAppAction
}

data class GeminiAssistantParsedResponse(
    val replyArabic: String,
    val actions: List<GeminiAppAction>,
    val followUpPrompts: List<String>,
    val rawJson: String
)

data class GeminiChatTurn(
    val userText: String,
    val modelRawResponse: String
)

class GeminiAssistantService {

    private val actionSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = listOf(
                    "NAVIGATE",
                    "ADD_TO_CART",
                    "REMOVE_FROM_CART",
                    "SET_CART_ITEM_ADDONS",
                    "CLEAR_CART",
                    "ADD_PRODUCT",
                    "RESTOCK_PRODUCT",
                    "SET_THEME",
                    "SET_CURRENCY",
                    "SET_RECEIPT_TEMPLATE",
                    "SET_TAX_RATE",
                    "SET_STORE_NAME",
                    "OPEN_SETTINGS",
                    "OPEN_RECEIPT_DESIGN"
                ),
                description = "Type of control action to perform in the POS app"
            ),
            "targetRoute" to Schema.string(description = "Screen route for NAVIGATE: dashboard, pos, checkout, inventory, or sales"),
            "productQuery" to Schema.string(description = "Product ID or Arabic/English name to match in inventory or cart"),
            "quantity" to Schema.integer(description = "Positive integer quantity for ADD_TO_CART, ADD_PRODUCT, or RESTOCK_PRODUCT"),
            "addOns" to Schema.string(description = "Customer add-ons or modifications in Arabic for ADD_TO_CART or SET_CART_ITEM_ADDONS"),
            "productName" to Schema.string(description = "Product name for ADD_PRODUCT"),
            "price" to Schema.double(description = "Selling price for ADD_PRODUCT"),
            "costPrice" to Schema.double(description = "Optional cost price for ADD_PRODUCT (defaults to 0.0)"),
            "unit" to Schema.string(description = "Arabic unit name for ADD_PRODUCT such as قطعة or وجبة or كوب"),
            "categoryName" to Schema.string(description = "Category name in Arabic for ADD_PRODUCT"),
            "themeMode" to Schema.enumeration(
                values = listOf("DARK", "LIGHT", "SYSTEM"),
                description = "Theme mode for SET_THEME"
            ),
            "currencyCode" to Schema.enumeration(
                values = listOf("JOD", "SAR", "AED", "KWD", "QAR", "BHD", "OMR", "EGP", "IQD", "USD", "EUR"),
                description = "ISO currency code for SET_CURRENCY"
            ),
            "templateName" to Schema.enumeration(
                values = listOf(
                    "RESTAURANT_TICKET",
                    "CLASSIC_THERMAL",
                    "MODERN_GRADIENT",
                    "LUXURY_DARK",
                    "MINIMAL_COMPACT",
                    "BUSINESS_GRID",
                    "FRESH_EMERALD",
                    "ROYAL_FRAME"
                ),
                description = "Receipt template enum name for SET_RECEIPT_TEMPLATE"
            ),
            "taxRatePercent" to Schema.double(description = "Tax rate percent 0.0..50.0 for SET_TAX_RATE"),
            "storeName" to Schema.string(description = "Store or restaurant name for SET_STORE_NAME")
        ),
        optionalProperties = listOf(
            "targetRoute",
            "productQuery",
            "quantity",
            "addOns",
            "productName",
            "price",
            "costPrice",
            "unit",
            "categoryName",
            "themeMode",
            "currencyCode",
            "templateName",
            "taxRatePercent",
            "storeName"
        )
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "replyArabic" to Schema.string(
                description = "Friendly, concise Arabic reply answering the user or confirming executed app actions"
            ),
            "actions" to Schema.array(
                items = actionSchema,
                description = "App control commands to execute immediately. Return empty array [] if no app action is needed."
            ),
            "followUpPrompts" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 short Arabic follow-up questions or action suggestions"
            )
        ),
        optionalProperties = listOf("followUpPrompts")
    )

    private val systemPromptContent: Content by lazy {
        content {
            text(
                """
                أنت المساعد الذكي المدمج داخل تطبيق نقاط البيع والمطاعم والمخزون (ProSales).
                مهمتك مساعدة صاحب المتجر أو الكاشير باللغة العربية الواضحة، والإجابة بدقة من واقع بيانات المتجر الحية المرفقة في الرسالة، وكذلك التحكم المباشر في التطبيق عبر مصفوفة actions.

                القواعد الصارمة:
                1. أجب دائماً باللغة العربية الطبيعية والواضحة دون خلط كلمات إنجليزية داخل replyArabic.
                2. اعتمد فقط على الأرقام والمنتجات والمبيعات الفعلية الموجودة في سياق المتجر الحي المرفق؛ وإذا كانت السلة أو المبيعات أو المخزون فارغة فاذكر ذلك بوضوح.
                3. عند طلب المستخدم تنفيذ أي عملية داخل التطبيق (مثل: التنقل بين الشاشات، إضافة منتج للسلة مع إضافات الزبون، تعديل إضافات صنف، تفريغ السلة، إضافة منتج جديد للمخزون، تزويد كمية منتج، تفعيل الوضع الليلي أو النهاري، تغيير العملة، تغيير قالب الفاتورة، تغيير الضريبة أو اسم المتجر، فتح الإعدادات أو مصمم الفواتير) — أدرج الأوامر المناسبة بالترتيب داخل actions.
                4. مسارات التنقل المسموحة لـ NAVIGATE هي: dashboard (الرئيسية)، pos (نقطة البيع)، checkout (تشيك أوت / طلب جديد)، inventory (المخزون)، sales (سجل المبيعات).
                5. عند إضافة أصناف لطلب جديد عبر جيميناي (ADD_TO_CART)، يمكنك أيضاً إضافة NAVIGATE إلى "checkout" أو "pos" إذا طلب المستخدم فتح الطلب أو التجهيز للطباعة.
                6. عند عدم وجود منتج يطابق اسم الطلب في ADD_TO_CART أو RESTOCK_PRODUCT، لا تخترع منتجاً غير موجود وأخبر المستخدم بالمنتجات القريبة المتوفرة.
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                this.responseSchema = this@GeminiAssistantService.responseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPromptContent
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun askAssistant(
        userMessage: String,
        history: List<GeminiChatTurn>,
        appContextSnapshot: String,
        onFirstOutputToken: () -> Unit = {}
    ): GeminiAssistantParsedResponse {
        val sdkHistory = history.takeLast(8).flatMap { turn ->
            listOf(
                content("user") { text(turn.userText) },
                content("model") { text(turn.modelRawResponse) }
            )
        }

        val enrichedPrompt = buildString {
            appendLine("=== سياق المتجر الحي الآن ===")
            appendLine(appContextSnapshot)
            appendLine("=== طلب المستخدم ===")
            append(userMessage.trim())
        }

        var notifiedFirstToken = false
        val jsonString = runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!notifiedFirstToken) {
                        notifiedFirstToken = true
                        onFirstOutputToken()
                    }
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("لم يرجع المساعد أي استجابة. حاول مرة أخرى.")
        }

        return parseAssistantJson(jsonString)
    }

    private fun parseAssistantJson(jsonString: String): GeminiAssistantParsedResponse {
        val root = JSONObject(jsonString)
        val replyArabic = root.optString("replyArabic").trim()
            .ifEmpty { "تمت معالجة طلبك." }

        val actionsList = parseActions(root.optJSONArray("actions"))
        val followUps = parseStringArray(root.optJSONArray("followUpPrompts")).take(3)

        return GeminiAssistantParsedResponse(
            replyArabic = replyArabic,
            actions = actionsList,
            followUpPrompts = followUps,
            rawJson = jsonString
        )
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private fun parseActions(arr: JSONArray?): List<GeminiAppAction> {
        if (arr == null) return emptyList()
        val parsed = mutableListOf<GeminiAppAction>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val type = obj.optString("type").trim()
            when (type) {
                "NAVIGATE" -> {
                    val route = obj.optString("targetRoute").trim().lowercase()
                    if (route in setOf("dashboard", "pos", "checkout", "inventory", "sales")) {
                        parsed.add(GeminiAppAction.Navigate(route))
                    }
                }

                "ADD_TO_CART" -> {
                    val query = obj.optString("productQuery").trim()
                    val qty = obj.optLong("quantity", 1L).coerceAtLeast(1L)
                    val addOns = obj.optString("addOns").trim().takeIf { it.isNotEmpty() }
                    if (query.isNotEmpty()) {
                        parsed.add(GeminiAppAction.AddToCart(query, qty, addOns))
                    }
                }

                "REMOVE_FROM_CART" -> {
                    val query = obj.optString("productQuery").trim()
                    if (query.isNotEmpty()) {
                        parsed.add(GeminiAppAction.RemoveFromCart(query))
                    }
                }

                "SET_CART_ITEM_ADDONS" -> {
                    val query = obj.optString("productQuery").trim()
                    val addOns = obj.optString("addOns").trim()
                    if (query.isNotEmpty()) {
                        parsed.add(GeminiAppAction.SetCartItemAddOns(query, addOns))
                    }
                }

                "CLEAR_CART" -> {
                    parsed.add(GeminiAppAction.ClearCart)
                }

                "ADD_PRODUCT" -> {
                    val name = obj.optString("productName").trim()
                    val price = obj.optDouble("price", 0.0).coerceAtLeast(0.0)
                    val costPrice = obj.optDouble("costPrice", 0.0).coerceAtLeast(0.0)
                    val qty = obj.optLong("quantity", 10L).coerceAtLeast(0L)
                    val unit = obj.optString("unit").trim().ifEmpty { "قطعة" }
                    val categoryName = obj.optString("categoryName").trim().ifEmpty { "عام" }
                    if (name.isNotEmpty()) {
                        parsed.add(
                            GeminiAppAction.AddProduct(
                                productName = name,
                                price = price,
                                costPrice = costPrice,
                                quantity = qty,
                                unit = unit,
                                categoryName = categoryName
                            )
                        )
                    }
                }

                "RESTOCK_PRODUCT" -> {
                    val query = obj.optString("productQuery").trim()
                    val qty = obj.optLong("quantity", 10L).coerceAtLeast(1L)
                    if (query.isNotEmpty()) {
                        parsed.add(GeminiAppAction.RestockProduct(query, qty))
                    }
                }

                "SET_THEME" -> {
                    val mode = AppThemeMode.fromRaw(obj.optString("themeMode").trim())
                    parsed.add(GeminiAppAction.SetTheme(mode))
                }

                "SET_CURRENCY" -> {
                    val code = obj.optString("currencyCode").trim()
                    val currency = CurrencyConfig.entries.firstOrNull { it.code == code }
                    if (currency != null) {
                        parsed.add(GeminiAppAction.SetCurrency(currency))
                    }
                }

                "SET_RECEIPT_TEMPLATE" -> {
                    val raw = obj.optString("templateName").trim()
                    val template = ReceiptTemplate.entries.firstOrNull { it.name == raw }
                    if (template != null) {
                        parsed.add(GeminiAppAction.SetReceiptTemplate(template))
                    }
                }

                "SET_TAX_RATE" -> {
                    val rate = obj.optDouble("taxRatePercent", 0.0).coerceIn(0.0, 50.0)
                    parsed.add(GeminiAppAction.SetTaxRate(rate))
                }

                "SET_STORE_NAME" -> {
                    val name = obj.optString("storeName").trim()
                    if (name.isNotEmpty()) {
                        parsed.add(GeminiAppAction.SetStoreName(name))
                    }
                }

                "OPEN_SETTINGS" -> {
                    parsed.add(GeminiAppAction.OpenSettings)
                }

                "OPEN_RECEIPT_DESIGN" -> {
                    parsed.add(GeminiAppAction.OpenReceiptDesign)
                }
            }
        }
        return parsed
    }

    companion object {
        fun buildAppContextSnapshot(
            currentRoute: String,
            settings: StoreSettings,
            metrics: DashboardMetrics,
            products: List<Product>,
            categories: List<Category>,
            cartItems: List<CartLineItem>,
            recentSales: List<Sale>
        ): String {
            return buildString {
                appendLine("الشاشة الحالية: $currentRoute")
                appendLine(
                    "إعدادات المتجر: الاسم='${settings.storeName}', العملة=${settings.currency.arabicName}(${settings.currency.code}), " +
                        "الضريبة=${settings.taxRatePercent}%, المظهر=${settings.themeMode.arabicLabel}, " +
                        "قالب الفاتورة=${settings.receiptTemplate.arabicName}(${settings.receiptTemplate.name})"
                )
                appendLine(
                    "ملخص اليوم: المبيعات=${"%.2f".format(metrics.todaySalesTotal)} ${settings.currency.symbol}, " +
                        "الربح=${"%.2f".format(metrics.todayProfitTotal)}, الفواتير=${metrics.todayInvoicesCount}, " +
                        "القطع المباعة=${metrics.todayUnitsSold}"
                )
                appendLine(
                    "الملخص الكلي: إجمالي المبيعات=${"%.2f".format(metrics.allTimeSalesTotal)}, " +
                        "إجمالي الفواتير=${metrics.allTimeInvoicesCount}, عدد المنتجات=${products.size}, " +
                        "نواقص المخزون=${metrics.lowStockProducts.size}"
                )
                appendLine(
                    "التصنيفات المتاحة: " +
                        if (categories.isEmpty()) "لا يوجد" else categories.joinToString("، ") { it.name }
                )
                appendLine("السلة / الطلب الحالي (${cartItems.size} أصناف):")
                if (cartItems.isEmpty()) {
                    appendLine("- السلة فارغة")
                } else {
                    cartItems.forEach { item ->
                        val addOnStr = if (item.addOns.isNotBlank()) " | إضافات: ${item.addOns}" else ""
                        appendLine("- ${item.product.name} × ${item.quantity} (سعر=${item.product.price}, إجمالي=${item.lineTotal}$addOnStr)")
                    }
                }
                appendLine("قائمة المنتجات (أحدث/أهم ${products.take(40).size} من ${products.size}):")
                if (products.isEmpty()) {
                    appendLine("- لا توجد منتجات مسجلة")
                } else {
                    products.take(40).forEach { p ->
                        val lowTag = if (p.needsRestock()) " [نقص مخزون]" else ""
                        appendLine(
                            "- [${p.id.take(8)}] ${p.name} | تصنيف=${p.categoryName} | السعر=${p.price} | التكلفة=${p.costPrice} | " +
                                "المخزون=${p.quantity} ${p.unit} (حد=${p.minStockThreshold}) | مباع=${p.totalSold}$lowTag"
                        )
                    }
                }
                appendLine("آخر الفواتير (${recentSales.take(10).size}):")
                if (recentSales.isEmpty()) {
                    appendLine("- لا توجد مبيعات مسجلة")
                } else {
                    recentSales.take(10).forEach { s ->
                        appendLine(
                            "- ${s.displayOrderNumber()} (${s.invoiceNumber}): المبلغ=${s.totalAmount} ${s.resolvedCurrency().symbol}, " +
                                "النوع=${s.resolvedOrderType().arabicLabel}, الدفع=${s.resolvedPaymentMethod().arabicLabel}"
                        )
                    }
                }
            }
        }
    }
}
