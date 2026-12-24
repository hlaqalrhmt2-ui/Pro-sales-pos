package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CartLineItem
import com.example.data.model.CheckoutReceipt
import com.example.data.model.CurrencyConfig
import com.example.data.model.OrderType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ReceiptTemplate
import com.example.data.model.StoreSettings
import com.example.ui.components.GeminiTriggerChip
import com.example.ui.components.PrinterStatusPreCheckBar
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.ProSalesEmptyState
import com.example.ui.components.ProfessionalReceiptPreviewModal
import com.example.ui.components.QrBarcodeScannerDialog
import com.example.ui.components.formatCurrency
import com.example.ui.components.parseDecimalInput
import com.example.ui.components.printReceiptOnDevice
import com.example.ui.components.toPrintable
import com.example.ui.state.UiState
import com.example.ui.theme.LocalProSalesColors
import kotlin.math.abs

@Composable
fun CheckoutScreen(
    storeSettings: StoreSettings,
    nextOrderNumber: String,
    productsState: UiState<List<Product>>,
    cartItems: List<CartLineItem>,
    isBusy: Boolean,
    latestReceipt: CheckoutReceipt?,
    onAddToCart: (Product) -> Unit,
    onDecrementFromCart: (String) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onUpdateItemAddOns: (String, String) -> Unit,
    onClearCart: () -> Unit,
    onCompleteOrder: (
        paymentMethod: PaymentMethod,
        discountAmount: Double,
        note: String?,
        orderType: OrderType,
        customerName: String?,
        onReceiptIssued: ((CheckoutReceipt) -> Unit)?
    ) -> Unit,
    onDismissReceipt: () -> Unit,
    onSelectTemplate: (ReceiptTemplate) -> Unit,
    onOpenDesignStudio: () -> Unit,
    onOpenGemini: () -> Unit,
    onQrScanned: (String) -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToPos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalProSalesColors.current
    val currency = storeSettings.currency
    val taxRate = storeSettings.taxRatePercent

    var productSearch by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }
    var orderType by remember { mutableStateOf(OrderType.TAKEAWAY) }
    var customerName by remember { mutableStateOf("") }
    var orderGeneralExtras by remember { mutableStateOf("") }
    var selectedPaymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var discountStr by remember { mutableStateOf("") }
    var cashReceivedStr by remember { mutableStateOf("") }

    val availableProducts = remember(productsState, productSearch) {
        val list = (productsState as? UiState.Success)?.data.orEmpty().filter { !it.outOfStock() }
        val q = productSearch.trim().lowercase()
        if (q.isEmpty()) list else list.filter {
            it.name.lowercase().contains(q) || (it.sku?.lowercase()?.contains(q) == true)
        }
    }
    val cartQtyMap = remember(cartItems) { cartItems.associate { it.product.id to it.quantity } }

    val totalUnits = remember(cartItems) { cartItems.sumOf { it.quantity } }
    val subtotalAmount = remember(cartItems) { cartItems.sumOf { it.lineTotal } }
    val discountValue = remember(discountStr, subtotalAmount) {
        (parseDecimalInput(discountStr) ?: 0.0).coerceIn(0.0, subtotalAmount)
    }
    val taxableBase = (subtotalAmount - discountValue).coerceAtLeast(0.0)
    val taxAmount = taxableBase * (taxRate / 100.0)
    val finalTotal = taxableBase + taxAmount
    val cashReceived = parseDecimalInput(cashReceivedStr)

    fun resetOrderInputs() {
        customerName = ""
        orderGeneralExtras = ""
        discountStr = ""
        cashReceivedStr = ""
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
        ) {
            // Order Header Banner
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(semantic.heroStart, semantic.heroMid, semantic.heroEnd)
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.ShoppingBag,
                                            contentDescription = "طلب جديد",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "طلب جديد • تشيك أوت",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "اختر المنتجات وأضف رغبات الزبون ثم اطبع الإيصال مباشرة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "رقم الطلب",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        )
                                        Text(
                                            text = nextOrderNumber,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GeminiTriggerChip(
                                    onClick = onOpenGemini,
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }

            // Pre-sale Device Printer Auto-Detection Bar
            item {
                PrinterStatusPreCheckBar(storeSettings = storeSettings)
            }

            // Order Type & Customer / Table Input
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "تفاصيل الطلب",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (cartItems.isNotEmpty() || customerName.isNotEmpty() || orderGeneralExtras.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        resetOrderInputs()
                                        onClearCart()
                                    },
                                    modifier = Modifier.testTag("checkout_clear_order_button")
                                ) {
                                    Text("طلب جديد فارغ")
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OrderType.entries.forEach { type ->
                                FilterChip(
                                    selected = orderType == type,
                                    onClick = { orderType = type },
                                    label = { Text(type.arabicLabel) },
                                    modifier = Modifier.testTag("order_type_${type.name.lowercase()}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { if (it.length <= 60) customerName = it },
                            label = { Text("اسم الزبون أو رقم الطلب / الطاولة (اختياري)") },
                            placeholder = { Text("أدخل الاسم أو الرقم عند الحاجة") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_customer_input")
                        )
                    }
                }
            }

            // Quick Product Picker Strip
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "إضافة منتجات للطلب",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = onNavigateToPos) {
                                Text("شاشة نقطة البيع")
                            }
                        }

                        OutlinedTextField(
                            value = productSearch,
                            onValueChange = { productSearch = it },
                            placeholder = { Text("ابحث عن منتج لإضافته...") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Search, contentDescription = "بحث")
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (productSearch.isNotEmpty()) {
                                        IconButton(onClick = { productSearch = "" }) {
                                            Icon(imageVector = Icons.Rounded.Close, contentDescription = "مسح")
                                        }
                                    }
                                    IconButton(
                                        onClick = { showQrScanner = true },
                                        modifier = Modifier.testTag("checkout_qr_scan_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCodeScanner,
                                            contentDescription = "تصوير QR المنتج لإضافته للطلب",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_product_search")
                        )

                        if (availableProducts.isEmpty()) {
                            OutlinedButton(
                                onClick = onNavigateToInventory,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = "إضافة منتجات",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("أضف منتجات من المخزون أولاً")
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(availableProducts, key = { it.id }) { prod ->
                                    val qtyInCart = cartQtyMap[prod.id] ?: 0L
                                    QuickAddProductPill(
                                        product = prod,
                                        currency = currency,
                                        inCartQty = qtyInCart,
                                        onAdd = { onAddToCart(prod) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Order Line Items with Per-Item Customer Add-ons
            if (cartItems.isEmpty()) {
                item {
                    ProSalesEmptyState(
                        icon = Icons.Rounded.Receipt,
                        title = "لا توجد أصناف في هذا الطلب بعد",
                        description = "اضغط على أي منتج بالأعلى لإضافته إلى الطلب وتخصيص إضافات الزبون.",
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                item {
                    Text(
                        text = "أصناف الطلب وإضافات الزبون ($totalUnits)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(cartItems, key = { it.product.id }) { line ->
                    CheckoutOrderItemCard(
                        line = line,
                        currency = currency,
                        onIncrement = { onAddToCart(line.product) },
                        onDecrement = { onDecrementFromCart(line.product.id) },
                        onRemove = { onRemoveFromCart(line.product.id) },
                        onAddOnsChange = { text -> onUpdateItemAddOns(line.product.id, text) }
                    )
                }

                // General Order Add-ons & Payment / Totals
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            OutlinedTextField(
                                value = orderGeneralExtras,
                                onValueChange = { if (it.length <= 200) orderGeneralExtras = it },
                                label = { Text("إضافات وملاحظات عامة للطلب (اختياري)") },
                                placeholder = { Text("أضف أي ملاحظات أو طلبات خاصة بالطلب...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.EditNote,
                                        contentDescription = "إضافات الطلب"
                                    )
                                },
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_general_extras_input")
                            )

                            Text(
                                text = "طريقة الدفع",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PaymentMethod.entries) { method ->
                                    FilterChip(
                                        selected = selectedPaymentMethod == method,
                                        onClick = { selectedPaymentMethod = method },
                                        label = { Text(method.arabicLabel) }
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = discountStr,
                                    onValueChange = { discountStr = it },
                                    label = { Text("خصم (${currency.symbol})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selectedPaymentMethod == PaymentMethod.CASH) {
                                    OutlinedTextField(
                                        value = cashReceivedStr,
                                        onValueChange = { cashReceivedStr = it },
                                        label = { Text("المبلغ المدفوع (${currency.symbol})") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1.2f)
                                    )
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    SummaryRow("المجموع الفرعي", formatCurrency(subtotalAmount, currency))
                                    if (discountValue > 0.0) {
                                        SummaryRow("الخصم", "-${formatCurrency(discountValue, currency)}")
                                    }
                                    if (taxAmount > 0.0) {
                                        SummaryRow("الضريبة (${taxRate.toInt()}%)", formatCurrency(taxAmount, currency))
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "الإجمالي المستحق",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = formatCurrency(finalTotal, currency),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (selectedPaymentMethod == PaymentMethod.CASH && cashReceived != null && cashReceived > 0.0) {
                                        val change = cashReceived - finalTotal
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (change >= 0.0) "الباقي للزبون" else "المتبقي على الزبون",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (change >= 0.0) semantic.success else semantic.danger,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = formatCurrency(abs(change), currency),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (change >= 0.0) semantic.success else semantic.danger,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            // Primary Print + Save & Preview Actions
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val noteCopy = orderGeneralExtras.ifBlank { null }
                                        val customerCopy = customerName.ifBlank { null }
                                        val discountCopy = discountValue
                                        val methodCopy = selectedPaymentMethod
                                        val typeCopy = orderType
                                        resetOrderInputs()
                                        onCompleteOrder(
                                            methodCopy,
                                            discountCopy,
                                            noteCopy,
                                            typeCopy,
                                            customerCopy
                                        ) { issued ->
                                            printReceiptOnDevice(
                                                context = context,
                                                receipt = issued.toPrintable(storeSettings),
                                                settings = storeSettings
                                            )
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("checkout_print_order_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Print,
                                            contentDescription = "إتمام وطباعة الإيصال"
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "إتمام الطلب وطباعة الإيصال ($nextOrderNumber)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                FilledTonalButton(
                                    onClick = {
                                        val noteCopy = orderGeneralExtras.ifBlank { null }
                                        val customerCopy = customerName.ifBlank { null }
                                        val discountCopy = discountValue
                                        val methodCopy = selectedPaymentMethod
                                        val typeCopy = orderType
                                        resetOrderInputs()
                                        onCompleteOrder(
                                            methodCopy,
                                            discountCopy,
                                            noteCopy,
                                            typeCopy,
                                            customerCopy,
                                            null
                                        )
                                    },
                                    enabled = !isBusy,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("checkout_preview_order_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Receipt,
                                        contentDescription = "حفظ ومعاينة الإيصال",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("حفظ الطلب ومعاينة الإيصال أولاً")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    latestReceipt?.let { receipt ->
        ProfessionalReceiptPreviewModal(
            receipt = receipt.toPrintable(storeSettings),
            storeSettings = storeSettings,
            onSelectTemplate = onSelectTemplate,
            onOpenDesignStudio = onOpenDesignStudio,
            onDismiss = onDismissReceipt
        )
    }

    if (showQrScanner) {
        QrBarcodeScannerDialog(
            title = "مسح رمز QR للطلب",
            subtitle = "صوّر رمز المنتج ليُضاف تلقائياً إلى تفاصيل الطلب",
            onCodeScanned = { code ->
                showQrScanner = false
                onQrScanned(code)
            },
            onDismiss = { showQrScanner = false }
        )
    }
}

@Composable
private fun QuickAddProductPill(
    product: Product,
    currency: CurrencyConfig,
    inCartQty: Long,
    onAdd: () -> Unit
) {
    Card(
        onClick = onAdd,
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = if (inCartQty > 0L) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        border = BorderStroke(
            width = if (inCartQty > 0L) 1.5.dp else 1.dp,
            color = if (inCartQty > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .width(142.dp)
            .testTag("checkout_quick_add_${product.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            if (!product.imagePath.isNullOrBlank()) {
                ProductThumbnail(
                    imagePath = product.imagePath,
                    contentDescription = product.name,
                    size = 44.dp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (inCartQty > 0L) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            text = "$inCartQty",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = formatCurrency(product.price, currency),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "إضافة ${product.name}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckoutOrderItemCard(
    line: CartLineItem,
    currency: CurrencyConfig,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit,
    onAddOnsChange: (String) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                ProductThumbnail(
                    imagePath = line.product.imagePath,
                    contentDescription = line.product.name,
                    size = 46.dp,
                    cornerRadius = 10.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.product.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatCurrency(line.product.price, currency)} × ${line.quantity} = ${formatCurrency(line.lineTotal, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف ${line.product.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "الكمية المطلوبة",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDecrement) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "إنقاص ${line.product.name}"
                            )
                        }
                        Text(
                            text = "${line.quantity}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = onIncrement,
                            enabled = line.quantity < line.product.quantity
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "زيادة ${line.product.name}"
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = line.addOns,
                onValueChange = onAddOnsChange,
                label = { Text("إضافات أو ملاحظات الزبون لهذا الصنف") },
                placeholder = { Text("اكتب أي إضافة أو تعديل يرغبه الزبون...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_item_addons_${line.product.id}")
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
