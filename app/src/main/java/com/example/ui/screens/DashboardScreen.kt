package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Product
import com.example.data.model.StoreSettings
import com.example.ui.components.GeminiBrandLogo
import com.example.ui.components.MetricStatCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.ProSalesEmptyState
import com.example.ui.components.RestaurantLogoThumbnail
import com.example.ui.components.SevenDaySalesChart
import com.example.ui.components.StockStatusPill
import com.example.ui.components.TopSellingProductsChart
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatNumber
import com.example.ui.state.CloudSyncStatus
import com.example.ui.state.DashboardMetrics
import com.example.ui.state.UiState
import com.example.ui.theme.LocalProSalesColors

@Composable
fun DashboardScreen(
    storeSettings: StoreSettings,
    isDarkTheme: Boolean,
    cloudSyncStatus: CloudSyncStatus,
    userEmail: String?,
    metrics: DashboardMetrics,
    productsState: UiState<List<Product>>,
    onNavigateToPos: () -> Unit,
    onNavigateToLowStock: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onOpenReceiptDesign: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGemini: () -> Unit,
    onRestockProduct: (Product, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var restockTarget by remember { mutableStateOf<Product?>(null) }
    val semantic = LocalProSalesColors.current
    val currency = storeSettings.currency

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize()
        ) {
            // ProSales Brand Header + Quick Action Bar
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (!storeSettings.storeLogoPath.isNullOrBlank()) {
                                RestaurantLogoThumbnail(
                                    logoPath = storeSettings.storeLogoPath,
                                    contentDescription = "شعار ${storeSettings.storeName}",
                                    size = 44.dp,
                                    cornerRadius = 12.dp
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_prosales_topo_p),
                                    contentDescription = "شعار التطبيق",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = storeSettings.displayStoreName(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val (syncIcon, syncTint, syncText) = when {
                                    userEmail.isNullOrBlank() -> Triple(
                                        Icons.Rounded.CloudOff,
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                        "وضع محلي • اضغط لربط جوجل"
                                    )
                                    cloudSyncStatus is CloudSyncStatus.Synced -> Triple(
                                        Icons.Rounded.CloudDone,
                                        semantic.success,
                                        "متزامن • $userEmail"
                                    )
                                    cloudSyncStatus is CloudSyncStatus.Syncing -> Triple(
                                        Icons.Rounded.CloudSync,
                                        MaterialTheme.colorScheme.primary,
                                        "جاري المزامنة..."
                                    )
                                    cloudSyncStatus is CloudSyncStatus.OfflineOrError -> Triple(
                                        Icons.Rounded.CloudOff,
                                        semantic.warning,
                                        "أوفلاين • محفوظ محلياً"
                                    )
                                    else -> Triple(
                                        Icons.Rounded.CloudDone,
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                        userEmail
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable(onClick = onOpenSettings)
                                ) {
                                    Icon(
                                        imageVector = syncIcon,
                                        contentDescription = syncText,
                                        tint = syncTint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = syncText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = syncTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleDarkMode,
                                modifier = Modifier.testTag("dark_mode_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (isDarkTheme) "تفعيل الوضع النهاري" else "تفعيل الوضع الليلي",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("store_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "إعدادات المتجر",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            onClick = onOpenReceiptDesign,
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("dashboard_receipt_design_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "تصميم الفاتورة والشعار",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تصميم الفاتورة",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenSettings,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("currency_pill_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CurrencyExchange,
                                    contentDescription = "تغيير العملة",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${currency.arabicName} (${currency.symbol})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Hero Card: Today's Sales Summary + Profit
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        semantic.heroStart,
                                        semantic.heroMid,
                                        semantic.heroEnd
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "إجمالي مبيعات اليوم",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White.copy(alpha = 0.90f)
                                )
                                Surface(
                                    color = Color.White.copy(alpha = 0.20f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${metrics.todayInvoicesCount} فاتورة",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = formatCurrency(metrics.todaySalesTotal, currency),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                HeroMiniMetric(
                                    label = "الربح التقديري اليوم",
                                    value = formatCurrency(metrics.todayProfitTotal, currency),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroMiniMetric(
                                    label = "متوسط الفاتورة",
                                    value = formatCurrency(metrics.todayAverageBasket, currency),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroMiniMetric(
                                    label = "القطع المباعة",
                                    value = "${formatNumber(metrics.todayUnitsSold)}",
                                    modifier = Modifier.weight(0.75f)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onNavigateToPos,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = semantic.heroStart
                                ),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("quick_new_sale_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PointOfSale,
                                    contentDescription = "نقطة بيع جديدة",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "بدء عملية بيع جديدة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Gemini Assistant Quick Access Card
            item {
                Card(
                    onClick = onOpenGemini,
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_gemini_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    GeminiBrandLogo(
                                        size = 26.dp,
                                        contentDescriptionText = "مساعد جيميناي الذكي"
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "مساعد جيميناي الذكي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "اسأل عن المبيعات والمخزون أو اطلب تنفيذ أي أمر في التطبيق",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(onClick = onOpenGemini) {
                            Text("اسأل الآن")
                        }
                    }
                }
            }

            // Overall Totals Summary Row (All-Time Sales + Total Profit/Units)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricStatCard(
                        title = "إجمالي المبيعات الكلي",
                        value = formatCurrency(metrics.allTimeSalesTotal, currency),
                        subtitle = "${metrics.allTimeInvoicesCount} فاتورة إجمالاً",
                        icon = Icons.Rounded.Payments,
                        tint = MaterialTheme.colorScheme.secondary,
                        tintBg = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatCard(
                        title = "إجمالي الربح الكلي",
                        value = formatCurrency(metrics.allTimeProfitTotal, currency),
                        subtitle = "${formatNumber(metrics.allTimeUnitsSold)} قطعة مباعة",
                        icon = Icons.Rounded.ReceiptLong,
                        tint = semantic.success,
                        tintBg = semantic.successContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // KPI Summary Pair: Inventory & Low Stock Alerts
            item {
                val hasLowStock = metrics.lowStockProducts.isNotEmpty()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricStatCard(
                        title = "إجمالي المنتجات",
                        value = "${metrics.totalProductsCount} منتج",
                        subtitle = "القيمة: ${formatCurrency(metrics.totalInventoryValue, currency)}",
                        icon = Icons.Rounded.Inventory2,
                        tint = MaterialTheme.colorScheme.primary,
                        tintBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToInventory)
                    )
                    MetricStatCard(
                        title = "تنبيهات المخزون",
                        value = "${metrics.lowStockProducts.size} منخفض",
                        subtitle = if (metrics.outOfStockCount > 0) {
                            "${metrics.outOfStockCount} نفد بالكامل"
                        } else if (hasLowStock) {
                            "يحتاج إعادة تزويد"
                        } else {
                            "المخزون في وضع آمن"
                        },
                        icon = Icons.Rounded.NotificationsActive,
                        tint = if (hasLowStock) semantic.warning else semantic.success,
                        tintBg = if (hasLowStock) semantic.warningContainer else semantic.successContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToLowStock)
                    )
                }
            }

            // 7-Day Sales Trend Card
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                    contentDescription = "اتجاه المبيعات",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "أداء المبيعات (آخر ٧ أيام)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        SevenDaySalesChart(bars = metrics.last7DaysSales)
                    }
                }
            }

            // Low Stock Alert Section
            if (metrics.lowStockProducts.isNotEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = semantic.warningContainer.copy(alpha = 0.60f)
                        ),
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.40f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = "تنبيه انخفاض المخزون",
                                        tint = semantic.warning,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "تنبيهات انخفاض المخزون",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = onNavigateToLowStock) {
                                    Text("عرض الكل")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            metrics.lowStockProducts.take(4).forEach { prod ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "المتبقي: ${prod.quantity} ${prod.unit} • الحد الأدنى: ${prod.minStockThreshold}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = { restockTarget = prod },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "+ تزويد",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Top Selling Products Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "المنتجات الأكثر طلباً وحالتها",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateToInventory) {
                        Text("إدارة المخزون")
                    }
                }
            }

            when (productsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            color = semantic.dangerContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = productsState.message,
                                color = semantic.danger,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    if (productsState.data.isEmpty()) {
                        item {
                            ProSalesEmptyState(
                                icon = Icons.Rounded.AddShoppingCart,
                                title = "ابدأ بإضافة منتجاتك الأولى",
                                description = "أضف المنتجات والتصنيفات في قسم المخزون لبدء البيع ومتابعة الأكثر طلباً.",
                                actionLabel = "إضافة منتجات الآن",
                                onAction = onNavigateToInventory
                            )
                        }
                    } else {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.BarChart,
                                                contentDescription = "الرسم البياني للمنتجات الأكثر طلباً",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "الرسم البياني للمنتجات الأكثر طلباً",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    TopSellingProductsChart(
                                        products = metrics.topSellingProducts,
                                        currency = currency
                                    )
                                }
                            }
                        }

                        itemsIndexed(
                            items = metrics.topSellingProducts,
                            key = { _, prod -> prod.id }
                        ) { index, product ->
                            TopProductRowCard(
                                rank = index + 1,
                                product = product,
                                currency = currency,
                                onRestock = { restockTarget = product }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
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
}

@Composable
private fun HeroMiniMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.16f),
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopProductRowCard(
    rank: Int,
    product: Product,
    currency: com.example.data.model.CurrencyConfig,
    onRestock: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            ProductThumbnail(
                imagePath = product.imagePath,
                contentDescription = product.name,
                size = 42.dp,
                cornerRadius = 10.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "تم بيع ${formatNumber(product.totalSold)} ${product.unit} • ${formatCurrency(product.price, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StockStatusPill(
                product = product,
                modifier = if (product.needsRestock()) Modifier.clickable(onClick = onRestock) else Modifier
            )
        }
    }
}

@Composable
fun QuickRestockDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var qtyInput by remember { mutableStateOf("10") }
    val parsed = qtyInput.toLongOrNull()
    val isValid = parsed != null && parsed > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تزويد مخزون: ${product.name}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "الكمية الحالية: ${product.quantity} ${product.unit} (الحد الأدنى: ${product.minStockThreshold})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 6) {
                            qtyInput = input
                        }
                    },
                    label = { Text("الكمية المضافة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsed?.let(onConfirm) },
                enabled = isValid
            ) {
                Text("تأكيد التزويد")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
