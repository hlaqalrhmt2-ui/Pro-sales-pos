package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CartLineItem
import com.example.data.model.Category
import com.example.data.model.CheckoutReceipt
import com.example.data.model.CurrencyConfig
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
import com.example.ui.components.StockStatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.components.parseDecimalInput
import com.example.ui.components.toPrintable
import com.example.ui.state.UiState
import com.example.ui.theme.LocalProSalesColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    storeSettings: StoreSettings,
    productsState: UiState<List<Product>>,
    categoriesState: UiState<List<Category>>,
    cartItems: List<CartLineItem>,
    isBusy: Boolean,
    latestReceipt: CheckoutReceipt?,
    onAddToCart: (Product) -> Unit,
    onDecrementFromCart: (String) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onClearCart: () -> Unit,
    onCompleteSale: (PaymentMethod, Double, String?) -> Unit,
    onDismissReceipt: () -> Unit,
    onSelectTemplate: (ReceiptTemplate) -> Unit,
    onOpenDesignStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGemini: () -> Unit,
    onQrScanned: (String) -> Unit,
    onNavigateToInventory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var showCartSheet by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var selectedPaymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var discountStr by remember { mutableStateOf("") }
    var invoiceNote by remember { mutableStateOf("") }

    val currency = storeSettings.currency
    val taxRate = storeSettings.taxRatePercent
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val cartQuantitiesMap = remember(cartItems) {
        cartItems.associate { it.product.id to it.quantity }
    }
    val totalUnits = remember(cartItems) { cartItems.sumOf { it.quantity } }
    val subtotalAmount = remember(cartItems) { cartItems.sumOf { it.lineTotal } }
    val discountValue = remember(discountStr, subtotalAmount) {
        (parseDecimalInput(discountStr) ?: 0.0).coerceIn(0.0, subtotalAmount)
    }
    val taxableBase = (subtotalAmount - discountValue).coerceAtLeast(0.0)
    val taxAmount = taxableBase * (taxRate / 100.0)
    val finalTotal = taxableBase + taxAmount

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(if (isWideScreen) 1.55f else 1f)
                    .fillMaxHeight()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header + Active Currency Pill + Search
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "نقطة البيع",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GeminiTriggerChip(
                                    onClick = onOpenGemini,
                                    compact = true
                                )
                                Surface(
                                    onClick = onOpenSettings,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CurrencyExchange,
                                            contentDescription = "العملة الحالية",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = currency.symbol,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث بالاسم أو رمز المنتج...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "بحث"
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "مسح البحث"
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { showQrScanner = true },
                                        modifier = Modifier.testTag("pos_qr_scan_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCodeScanner,
                                            contentDescription = "تصوير QR المنتج لتفعيله",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pos_search_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PrinterStatusPreCheckBar(storeSettings = storeSettings)
                    }

                    // Category Filter Chips
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null },
                                label = { Text("الكل") }
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = {
                                    selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                },
                                label = { Text(cat.name) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when (productsState) {
                        is UiState.Loading -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            ) {
                                Text(
                                    text = productsState.message,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        is UiState.Success -> {
                            val filtered = remember(productsState.data, searchQuery, selectedCategoryId) {
                                val q = searchQuery.trim().lowercase()
                                productsState.data.filter { prod ->
                                    val matchesCat = selectedCategoryId == null || prod.categoryId == selectedCategoryId
                                    val matchesQuery = q.isEmpty() ||
                                        prod.name.lowercase().contains(q) ||
                                        (prod.sku?.lowercase()?.contains(q) == true)
                                    matchesCat && matchesQuery
                                }
                            }

                            if (filtered.isEmpty()) {
                                ProSalesEmptyState(
                                    icon = Icons.Rounded.Inventory2,
                                    title = if (productsState.data.isEmpty()) "المخزون فارغ" else "لا توجد نتائج مطابقة",
                                    description = if (productsState.data.isEmpty()) {
                                        "أضف منتجاتك في تبويب المخزون لتظهر هنا للبيع الفوري."
                                    } else {
                                        "جرّب تغيير كلمة البحث أو التصنيف المختار."
                                    },
                                    actionLabel = if (productsState.data.isEmpty()) "الانتقال للمخزون" else null,
                                    onAction = if (productsState.data.isEmpty()) onNavigateToInventory else null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 156.dp),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = if (!isWideScreen && cartItems.isNotEmpty()) 96.dp else 16.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filtered, key = { it.id }) { product ->
                                        PosProductTile(
                                            product = product,
                                            currency = currency,
                                            inCartQty = cartQuantitiesMap[product.id] ?: 0L,
                                            onAdd = { onAddToCart(product) },
                                            onDecrement = { onDecrementFromCart(product.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact/Medium Docked Cart Bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isWideScreen && cartItems.isNotEmpty(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Surface(
                        onClick = { showCartSheet = true },
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.medium,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_checkout_bar")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "$totalUnits",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "عرض السلة وإتمام البيع",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = formatCurrency(finalTotal, currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (isWideScreen) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    CartCheckoutContent(
                        cartItems = cartItems,
                        currency = currency,
                        subtotalAmount = subtotalAmount,
                        discountStr = discountStr,
                        discountValue = discountValue,
                        taxRatePercent = taxRate,
                        taxAmount = taxAmount,
                        totalAmount = finalTotal,
                        selectedPaymentMethod = selectedPaymentMethod,
                        invoiceNote = invoiceNote,
                        isBusy = isBusy,
                        onDiscountChange = { discountStr = it },
                        onPaymentMethodChange = { selectedPaymentMethod = it },
                        onNoteChange = { invoiceNote = it },
                        onIncrement = onAddToCart,
                        onDecrement = onDecrementFromCart,
                        onRemove = onRemoveFromCart,
                        onClearCart = {
                            discountStr = ""
                            invoiceNote = ""
                            onClearCart()
                        },
                        onConfirmSale = {
                            onCompleteSale(selectedPaymentMethod, discountValue, invoiceNote.ifBlank { null })
                            discountStr = ""
                            invoiceNote = ""
                        }
                    )
                }
            }
        }
    }

    if (showCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = sheetState
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 340.dp, max = 600.dp)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                CartCheckoutContent(
                    cartItems = cartItems,
                    currency = currency,
                    subtotalAmount = subtotalAmount,
                    discountStr = discountStr,
                    discountValue = discountValue,
                    taxRatePercent = taxRate,
                    taxAmount = taxAmount,
                    totalAmount = finalTotal,
                    selectedPaymentMethod = selectedPaymentMethod,
                    invoiceNote = invoiceNote,
                    isBusy = isBusy,
                    onDiscountChange = { discountStr = it },
                    onPaymentMethodChange = { selectedPaymentMethod = it },
                    onNoteChange = { invoiceNote = it },
                    onIncrement = onAddToCart,
                    onDecrement = onDecrementFromCart,
                    onRemove = onRemoveFromCart,
                    onClearCart = {
                        discountStr = ""
                        invoiceNote = ""
                        onClearCart()
                        showCartSheet = false
                    },
                    onConfirmSale = {
                        onCompleteSale(selectedPaymentMethod, discountValue, invoiceNote.ifBlank { null })
                        discountStr = ""
                        invoiceNote = ""
                        showCartSheet = false
                    }
                )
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
            title = "مسح رمز QR لتفعيل المنتج",
            subtitle = "سيتم البحث عن المنتج وإضافته تلقائياً إلى السلة",
            onCodeScanned = { code ->
                showQrScanner = false
                onQrScanned(code)
            },
            onDismiss = { showQrScanner = false }
        )
    }
}

@Composable
private fun PosProductTile(
    product: Product,
    currency: CurrencyConfig,
    inCartQty: Long,
    onAdd: () -> Unit,
    onDecrement: () -> Unit
) {
    val isAvailable = !product.outOfStock()
    Card(
        onClick = onAdd,
        enabled = isAvailable,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (inCartQty > 0L) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (inCartQty > 0L) 1.5.dp else 1.dp,
            color = if (inCartQty > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isAvailable) 1f else 0.55f)
            .testTag("pos_product_tile_${product.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = product.categoryName.ifBlank { "عام" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (inCartQty > 0L) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            text = "$inCartQty",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (!product.imagePath.isNullOrBlank()) {
                ProductThumbnail(
                    imagePath = product.imagePath,
                    contentDescription = product.name,
                    size = 64.dp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatCurrency(product.price, currency),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (inCartQty > 0L) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = onDecrement) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "إنقاص كمية ${product.name}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "$inCartQty ${product.unit}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = onAdd,
                            enabled = inCartQty < product.quantity
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "زيادة كمية ${product.name}",
                                tint = if (inCartQty < product.quantity) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }
                    }
                }
            } else {
                StockStatusPill(product = product)
            }
        }
    }
}

@Composable
private fun CartCheckoutContent(
    cartItems: List<CartLineItem>,
    currency: CurrencyConfig,
    subtotalAmount: Double,
    discountStr: String,
    discountValue: Double,
    taxRatePercent: Double,
    taxAmount: Double,
    totalAmount: Double,
    selectedPaymentMethod: PaymentMethod,
    invoiceNote: String,
    isBusy: Boolean,
    onDiscountChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onNoteChange: (String) -> Unit,
    onIncrement: (Product) -> Unit,
    onDecrement: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearCart: () -> Unit,
    onConfirmSale: () -> Unit
) {
    val semantic = LocalProSalesColors.current
    var cashReceivedStr by remember(cartItems.isEmpty()) { mutableStateOf("") }
    val cashReceived = parseDecimalInput(cashReceivedStr)
    val totalUnits = remember(cartItems) { cartItems.sumOf { it.quantity } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "سلة المشتريات والفاتورة",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (cartItems.isNotEmpty()) {
                TextButton(
                    onClick = {
                        cashReceivedStr = ""
                        onClearCart()
                    },
                    modifier = Modifier.testTag("clear_cart_button")
                ) {
                    Text("إفراغ السلة")
                }
            }
        }

        if (cartItems.isEmpty()) {
            ProSalesEmptyState(
                icon = Icons.Rounded.PointOfSale,
                title = "السلة فارغة",
                description = "اضغط على أي منتج لإضافته إلى سلة المشتريات وحساب الإجمالي تلقائياً.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(cartItems, key = { it.product.id }) { line ->
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = line.product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatCurrency(line.product.price, currency)} × ${line.quantity} = ${formatCurrency(line.lineTotal, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDecrement(line.product.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "إنقاص الكمية"
                                )
                            }
                            Text(
                                text = "${line.quantity}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { onIncrement(line.product) },
                                enabled = line.quantity < line.product.quantity
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "زيادة الكمية"
                                )
                            }
                            IconButton(onClick = { onRemove(line.product.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "إزالة الصنف",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PaymentMethod.entries) { method ->
                    FilterChip(
                        selected = selectedPaymentMethod == method,
                        onClick = { onPaymentMethodChange(method) },
                        label = { Text(method.arabicLabel) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = discountStr,
                    onValueChange = onDiscountChange,
                    label = { Text("خصم (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
                if (selectedPaymentMethod == PaymentMethod.CASH) {
                    OutlinedTextField(
                        value = cashReceivedStr,
                        onValueChange = { cashReceivedStr = it },
                        label = { Text("المدفوع (${currency.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = invoiceNote,
                onValueChange = { if (it.length <= 200) onNoteChange(it) },
                label = { Text("ملاحظة على الفاتورة (اختياري)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "المجموع الفرعي (${cartItems.size} صنف • $totalUnits وحدة)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(subtotalAmount, currency),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (discountValue > 0.0) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("الخصم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            Text("-${formatCurrency(discountValue, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    if (taxAmount > 0.0) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("الضريبة (${taxRatePercent.toInt()}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatCurrency(taxAmount, currency), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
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
                            text = formatCurrency(totalAmount, currency),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (selectedPaymentMethod == PaymentMethod.CASH && cashReceived != null && cashReceived > 0.0) {
                        val change = cashReceived - totalAmount
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (change >= 0.0) "الباقي للعميل" else "المتبقي على العميل",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (change >= 0.0) semantic.success else semantic.danger,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatCurrency(kotlin.math.abs(change), currency),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (change >= 0.0) semantic.success else semantic.danger,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    cashReceivedStr = ""
                    onConfirmSale()
                },
                enabled = !isBusy,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_sale_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingCartCheckout,
                        contentDescription = "إتمام البيع"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تأكيد وإصدار الفاتورة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

