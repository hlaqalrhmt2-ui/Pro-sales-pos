package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ImageStorageHelper
import com.example.data.model.Category
import com.example.data.model.CurrencyConfig
import com.example.data.model.Product
import com.example.ui.components.GeminiTriggerChip
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.ProSalesEmptyState
import com.example.ui.components.QrBarcodeScannerDialog
import com.example.ui.components.StockStatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.state.UiState
import com.example.ui.theme.LocalProSalesColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    currency: CurrencyConfig,
    productsState: UiState<List<Product>>,
    categoriesState: UiState<List<Category>>,
    initialLowStockOnly: Boolean,
    isBusy: Boolean,
    onAddProduct: (String, String?, String, String, String, Double, Double, Long, Long, String?, () -> Unit) -> Unit,
    onUpdateProduct: (String, String, String?, String, String, String, Double, Double, Long, Long, String?, () -> Unit) -> Unit,
    onRestockProduct: (Product, Long) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onAddCategory: (String, String, (String) -> Unit) -> Unit,
    onAddSuggestedCategories: () -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onOpenGemini: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var lowStockOnly by remember(initialLowStockOnly) { mutableStateOf(initialLowStockOnly) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductEditor by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showSearchQrScanner by remember { mutableStateOf(false) }
    var restockTarget by remember { mutableStateOf<Product?>(null) }
    var deleteTarget by remember { mutableStateOf<Product?>(null) }

    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val lowStockCount = remember(products) { products.count { it.needsRestock() } }
    val semantic = LocalProSalesColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showProductEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "إضافة منتج جديد"
                )
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxSize()
            ) {
                // Header & Category Manager Trigger
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column {
                        Text(
                            text = "إدارة المخزون",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${products.size} منتج مسجل • ${categories.size} تصنيف",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GeminiTriggerChip(
                            onClick = onOpenGemini,
                            compact = true
                        )
                        FilledTonalButton(
                            onClick = { showCategorySheet = true },
                            modifier = Modifier.testTag("manage_categories_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = "إدارة التصنيفات",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("التصنيفات")
                        }
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث عن منتج أو رمز SKU...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = "بحث")
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "مسح")
                                }
                            }
                            IconButton(
                                onClick = { showSearchQrScanner = true },
                                modifier = Modifier.testTag("inventory_search_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = "مسح QR للبحث عن منتج",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Filter Chips: All, Low Stock Alert Filter, Categories
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = !lowStockOnly && selectedCategoryId == null,
                            onClick = {
                                lowStockOnly = false
                                selectedCategoryId = null
                            },
                            label = { Text("الكل (${products.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = lowStockOnly,
                            onClick = { lowStockOnly = !lowStockOnly },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "نواقص المخزون",
                                    tint = if (lowStockCount > 0) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("نواقص المخزون ($lowStockCount)") }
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
                            Text(text = productsState.message, color = semantic.danger)
                        }
                    }

                    is UiState.Success -> {
                        val filtered = remember(products, searchQuery, lowStockOnly, selectedCategoryId) {
                            val q = searchQuery.trim().lowercase()
                            products.filter { prod ->
                                val matchesStock = !lowStockOnly || prod.needsRestock()
                                val matchesCat = selectedCategoryId == null || prod.categoryId == selectedCategoryId
                                val matchesQuery = q.isEmpty() ||
                                    prod.name.lowercase().contains(q) ||
                                    (prod.sku?.lowercase()?.contains(q) == true) ||
                                    prod.categoryName.lowercase().contains(q)
                                matchesStock && matchesCat && matchesQuery
                            }
                        }

                        if (filtered.isEmpty()) {
                            ProSalesEmptyState(
                                icon = Icons.Rounded.Inventory2,
                                title = if (products.isEmpty()) "ابدأ ببناء مخزون متجرك" else "لا توجد منتجات مطابقة",
                                description = if (products.isEmpty()) {
                                    "أضف منتجاتك مع السعر والكمية وحد التنبيه الأدنى لتتم متابعتها تلقائياً."
                                } else {
                                    "لا توجد عناصر تطابق خيارات التصفية الحالية."
                                },
                                actionLabel = if (products.isEmpty()) "إضافة منتج جديد" else null,
                                onAction = if (products.isEmpty()) {
                                    {
                                        editingProduct = null
                                        showProductEditor = true
                                    }
                                } else null,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 6.dp,
                                    bottom = 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filtered, key = { it.id }) { product ->
                                    InventoryProductCard(
                                        product = product,
                                        currency = currency,
                                        onRestock = { restockTarget = product },
                                        onEdit = {
                                            editingProduct = product
                                            showProductEditor = true
                                        },
                                        onDelete = { deleteTarget = product }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductEditor) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProductEditor = false },
            sheetState = sheetState
        ) {
            ProductEditorSheetContent(
                currency = currency,
                existingProduct = editingProduct,
                categories = categories,
                isBusy = isBusy,
                onQuickAddCategory = { newCatName, onCreated ->
                    onAddCategory(newCatName, "#2563EB", onCreated)
                },
                onSave = { name, sku, catId, catName, unit, price, costPrice, qty, threshold, imagePath ->
                    val existing = editingProduct
                    if (existing == null) {
                        onAddProduct(name, sku, catId, catName, unit, price, costPrice, qty, threshold, imagePath) {
                            showProductEditor = false
                        }
                    } else {
                        onUpdateProduct(existing.id, name, sku, catId, catName, unit, price, costPrice, qty, threshold, imagePath) {
                            showProductEditor = false
                        }
                    }
                },
                onCancel = { showProductEditor = false }
            )
        }
    }

    if (showCategorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCategorySheet = false },
            sheetState = sheetState
        ) {
            CategoryManagerSheetContent(
                categories = categories,
                isBusy = isBusy,
                onAddCategory = { name -> onAddCategory(name, "#2563EB") {} },
                onAddSuggested = onAddSuggestedCategories,
                onDeleteCategory = onDeleteCategory,
                onClose = { showCategorySheet = false }
            )
        }
    }

    restockTarget?.let { target ->
        QuickRestockDialog(
            product = target,
            onDismiss = { restockTarget = null },
            onConfirm = { added ->
                onRestockProduct(target, added)
                restockTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف المنتج") },
            text = { Text("هل تريد حذف \"${target.name}\" نهائياً من المخزون؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(target)
                        deleteTarget = null
                    }
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showSearchQrScanner) {
        QrBarcodeScannerDialog(
            title = "مسح QR للبحث في المخزون",
            subtitle = "صوّر رمز المنتج للعثور عليه أو تعديله",
            onCodeScanned = { code ->
                showSearchQrScanner = false
                searchQuery = code
            },
            onDismiss = { showSearchQrScanner = false }
        )
    }
}

@Composable
private fun InventoryProductCard(
    product: Product,
    currency: CurrencyConfig,
    onRestock: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalProSalesColors.current
    val denominator = (product.minStockThreshold.coerceAtLeast(1L) * 3L).toFloat()
    val progress = (product.quantity / denominator).coerceIn(0f, 1f)
    val barColor = when {
        product.outOfStock() -> semantic.danger
        product.needsRestock() -> semantic.warning
        else -> semantic.success
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (product.needsRestock()) barColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                ProductThumbnail(
                    imagePath = product.imagePath,
                    contentDescription = product.name,
                    size = 54.dp,
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = product.categoryName.ifBlank { "عام" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (!product.sku.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "#${product.sku}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (product.costPrice > 0.0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = semantic.successContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "ربح: +${formatCurrency(product.unitProfit(), currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.success,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StockStatusPill(product = product)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${formatCurrency(product.price, currency)} / ${product.unit}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "الكمية: ${product.quantity} • الحد الأدنى: ${product.minStockThreshold}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progress },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onRestock,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("+ تزويد")
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "تعديل المنتج"
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف المنتج",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheetContent(
    currency: CurrencyConfig,
    existingProduct: Product?,
    categories: List<Category>,
    isBusy: Boolean,
    onQuickAddCategory: (String, (String) -> Unit) -> Unit,
    onSave: (String, String?, String, String, String, Double, Double, Long, Long, String?) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var name by remember(existingProduct) { mutableStateOf(existingProduct?.name ?: "") }
    var sku by remember(existingProduct) { mutableStateOf(existingProduct?.sku ?: "") }
    var unit by remember(existingProduct) { mutableStateOf(existingProduct?.unit ?: "قطعة") }
    var priceStr by remember(existingProduct) {
        mutableStateOf(existingProduct?.price?.let { if (it == 0.0) "" else it.toString() } ?: "")
    }
    var costPriceStr by remember(existingProduct) {
        mutableStateOf(existingProduct?.costPrice?.let { if (it == 0.0) "" else it.toString() } ?: "")
    }
    var qtyStr by remember(existingProduct) {
        mutableStateOf(existingProduct?.quantity?.toString() ?: "10")
    }
    var thresholdStr by remember(existingProduct) {
        mutableStateOf(existingProduct?.minStockThreshold?.toString() ?: "5")
    }
    var selectedCatId by remember(existingProduct) { mutableStateOf(existingProduct?.categoryId ?: "") }
    var selectedCatName by remember(existingProduct) { mutableStateOf(existingProduct?.categoryName ?: "عام") }
    var imagePath by remember(existingProduct) { mutableStateOf(existingProduct?.imagePath) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var showNewCatRow by remember { mutableStateOf(false) }
    var showSkuQrScanner by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = ImageStorageHelper.savePickedImage(
                context = context,
                sourceUri = uri,
                subfolder = "products",
                maxDimensionPx = 512
            )
            if (saved != null) {
                imagePath = saved
            }
        }
    }

    val parsedPrice = priceStr.toDoubleOrNull()
    val parsedCostPrice = if (costPriceStr.isBlank()) 0.0 else costPriceStr.toDoubleOrNull()
    val parsedQty = qtyStr.toLongOrNull()
    val parsedThreshold = thresholdStr.toLongOrNull()
    val isFormValid = name.trim().isNotEmpty() &&
        parsedPrice != null && parsedPrice >= 0.0 &&
        parsedCostPrice != null && parsedCostPrice >= 0.0 &&
        parsedQty != null && parsedQty >= 0L &&
        parsedThreshold != null && parsedThreshold >= 0L

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = if (existingProduct == null) "إضافة منتج جديد" else "تعديل بيانات المنتج",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        // Product Image Picker Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                ProductThumbnail(
                    imagePath = imagePath,
                    contentDescription = "صورة المنتج",
                    size = 64.dp,
                    cornerRadius = 14.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "صورة المنتج (اختياري)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("pick_product_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "اختيار صورة للمنتج",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (imagePath == null) "اختيار صورة" else "تغيير الصورة")
                        }
                        if (imagePath != null) {
                            OutlinedButton(
                                onClick = { imagePath = null },
                                modifier = Modifier.testTag("remove_product_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "إزالة صورة المنتج",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 100) name = it },
            label = { Text("اسم المنتج *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_name_input")
        )

        // Category Dropdown + Inline Quick Add
        ExposedDropdownMenuBox(
            expanded = categoryExpanded,
            onExpandedChange = { categoryExpanded = !categoryExpanded }
        ) {
            OutlinedTextField(
                value = selectedCatName.ifBlank { "عام" },
                onValueChange = {},
                readOnly = true,
                label = { Text("التصنيف") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = categoryExpanded,
                onDismissRequest = { categoryExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("عام (بدون تصنيف)") },
                    onClick = {
                        selectedCatId = ""
                        selectedCatName = "عام"
                        categoryExpanded = false
                    }
                )
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.name) },
                        onClick = {
                            selectedCatId = cat.id
                            selectedCatName = cat.name
                            categoryExpanded = false
                        }
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "+ إنشاء تصنيف جديد",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    onClick = {
                        categoryExpanded = false
                        showNewCatRow = true
                    }
                )
            }
        }

        if (showNewCatRow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { if (it.length <= 50) newCategoryName = it },
                    label = { Text("اسم التصنيف الجديد") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val trimmed = newCategoryName.trim()
                        if (trimmed.isNotEmpty()) {
                            onQuickAddCategory(trimmed) { createdId ->
                                selectedCatId = createdId
                                selectedCatName = trimmed
                                newCategoryName = ""
                                showNewCatRow = false
                            }
                        }
                    },
                    enabled = newCategoryName.trim().isNotEmpty() && !isBusy
                ) {
                    Text("إضافة")
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = priceStr,
                onValueChange = { priceStr = it },
                label = { Text("سعر البيع (${currency.symbol}) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_price_input")
            )
            OutlinedTextField(
                value = costPriceStr,
                onValueChange = { costPriceStr = it },
                label = { Text("التكلفة (${currency.symbol}) اختياري") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_cost_input")
            )
        }

        if (parsedPrice != null && parsedCostPrice != null && parsedCostPrice > 0.0) {
            val semantic = LocalProSalesColors.current
            val unitMargin = parsedPrice - parsedCostPrice
            Surface(
                color = if (unitMargin >= 0.0) semantic.successContainer else semantic.dangerContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "هامش الربح المتوقع للوحدة: ${formatCurrency(unitMargin, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (unitMargin >= 0.0) semantic.success else semantic.danger,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = qtyStr,
                onValueChange = { if (it.all { c -> c.isDigit() }) qtyStr = it },
                label = { Text("الكمية الحالية *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_qty_input")
            )
            OutlinedTextField(
                value = thresholdStr,
                onValueChange = { if (it.all { c -> c.isDigit() }) thresholdStr = it },
                label = { Text("حد التنبيه الأدنى *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_threshold_input")
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = unit,
                onValueChange = { if (it.length <= 20) unit = it },
                label = { Text("الوحدة") },
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
            OutlinedTextField(
                value = sku,
                onValueChange = { if (it.length <= 60) sku = it },
                label = { Text("رمز SKU / QR") },
                trailingIcon = {
                    IconButton(
                        onClick = { showSkuQrScanner = true },
                        modifier = Modifier.testTag("inventory_scan_sku_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "تصوير رمز QR للمنتج",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("product_sku_input")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            ) {
                Text("إلغاء")
            }
            Button(
                onClick = {
                    if (isFormValid) {
                        onSave(
                            name.trim(),
                            sku.trim().takeIf { it.isNotEmpty() },
                            selectedCatId,
                            selectedCatName.ifBlank { "عام" },
                            unit.trim().ifBlank { "قطعة" },
                            parsedPrice!!,
                            parsedCostPrice!!,
                            parsedQty!!,
                            parsedThreshold!!,
                            imagePath
                        )
                    }
                },
                enabled = isFormValid && !isBusy,
                modifier = Modifier
                    .weight(1.4f)
                    .testTag("save_product_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(if (existingProduct == null) "حفظ المنتج" else "حفظ التعديلات")
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showSkuQrScanner) {
        QrBarcodeScannerDialog(
            title = "ربط رمز QR / باركود بالمنتج",
            subtitle = "سيُحفظ الرمز ليتم تفعيل المنتج تلقائياً عند تصويره",
            onCodeScanned = { code ->
                sku = code.take(60)
                showSkuQrScanner = false
            },
            onDismiss = { showSkuQrScanner = false }
        )
    }
}

@Composable
private fun CategoryManagerSheetContent(
    categories: List<Category>,
    isBusy: Boolean,
    onAddCategory: (String) -> Unit,
    onAddSuggested: () -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onClose: () -> Unit
) {
    var categoryName by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = "إدارة التصنيفات",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = categoryName,
                onValueChange = { if (it.length <= 50) categoryName = it },
                label = { Text("اسم التصنيف الجديد") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val clean = categoryName.trim()
                    if (clean.isNotEmpty()) {
                        onAddCategory(clean)
                        categoryName = ""
                    }
                },
                enabled = categoryName.trim().isNotEmpty() && !isBusy
            ) {
                Text("إضافة")
            }
        }

        if (categories.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "لا توجد تصنيفات مضافة بعد.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onAddSuggested,
                        enabled = !isBusy
                    ) {
                        Text("إضافة تصنيفات مقترحة (مشروبات، مخبوزات...)")
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                items(categories, key = { it.id }) { cat ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(onClick = { onDeleteCategory(cat) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "حذف التصنيف",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        TextButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("إغلاق")
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
