package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeMode
import com.example.data.model.CheckoutReceipt
import com.example.data.model.CurrencyConfig
import com.example.data.model.Product
import com.example.data.model.ReceiptTemplate
import com.example.data.model.Sale
import com.example.data.model.SaleItem
import com.example.data.model.StoreSettings
import com.example.data.repository.AppUpdateCheckState
import com.example.data.repository.AppUpdateHelper
import com.example.ui.state.CloudSyncStatus
import com.example.ui.state.DailySalesBar
import com.example.ui.theme.LocalProSalesColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCurrency(
    amount: Double,
    currency: CurrencyConfig = CurrencyConfig.JOD
): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = if (currency.decimals == 0) 0 else 2
        maximumFractionDigits = currency.decimals
    }
    return "${formatter.format(amount)} ${currency.symbol}"
}

fun formatNumber(value: Long): String {
    return NumberFormat.getIntegerInstance(Locale.US).format(value)
}

fun formatTimestampArabic(millis: Long): String {
    val date = Date(millis)
    val fmt = SimpleDateFormat("dd MMM • hh:mm a", Locale("ar"))
    return fmt.format(date)
}

fun normalizeDigitsAndDecimal(raw: String): String {
    val sb = StringBuilder(raw.length)
    raw.forEach { ch ->
        when (ch) {
            in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
            in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
            '،', ',', '٫' -> sb.append('.')
            else -> sb.append(ch)
        }
    }
    return sb.toString().trim()
}

fun parseDecimalInput(raw: String): Double? = normalizeDigitsAndDecimal(raw).toDoubleOrNull()

fun shareArabicText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

fun buildReceiptShareText(storeName: String, receipt: CheckoutReceipt): String {
    val sb = StringBuilder()
    sb.appendLine("إيصال طلب - $storeName")
    sb.appendLine("رقم الطلب: ${receipt.orderNumber} (${receipt.orderType.arabicLabel})")
    if (!receipt.customerName.isNullOrBlank()) {
        sb.appendLine("العميل / الطاولة: ${receipt.customerName}")
    }
    sb.appendLine("رقم الفاتورة: ${receipt.invoiceNumber}")
    sb.appendLine("طريقة الدفع: ${receipt.paymentMethod.arabicLabel}")
    sb.appendLine("----------------------------")
    receipt.items.forEach { line ->
        sb.appendLine("${line.product.name} × ${line.quantity} = ${formatCurrency(line.lineTotal, receipt.currency)}")
        if (line.addOns.isNotBlank()) {
            sb.appendLine("   + إضافات: ${line.addOns}")
        }
    }
    sb.appendLine("----------------------------")
    if (receipt.discountAmount > 0.0) {
        sb.appendLine("المجموع الفرعي: ${formatCurrency(receipt.subtotalAmount, receipt.currency)}")
        sb.appendLine("الخصم: -${formatCurrency(receipt.discountAmount, receipt.currency)}")
    }
    if (receipt.taxAmount > 0.0) {
        sb.appendLine("الضريبة: ${formatCurrency(receipt.taxAmount, receipt.currency)}")
    }
    sb.appendLine("الإجمالي المستحق: ${formatCurrency(receipt.totalAmount, receipt.currency)}")
    if (!receipt.note.isNullOrBlank()) {
        sb.appendLine("إضافات وملاحظات الطلب: ${receipt.note}")
    }
    sb.appendLine("شكراً لتعاملكم معنا!")
    return sb.toString()
}

fun buildSaleHistoryShareText(
    storeName: String,
    sale: Sale,
    items: List<SaleItem>
): String {
    val cur = sale.resolvedCurrency()
    val sb = StringBuilder()
    sb.appendLine("إيصال طلب - $storeName")
    sb.appendLine("رقم الطلب: ${sale.displayOrderNumber()} (${sale.resolvedOrderType().arabicLabel})")
    if (!sale.customerName.isNullOrBlank()) {
        sb.appendLine("العميل / الطاولة: ${sale.customerName}")
    }
    sb.appendLine("رقم الفاتورة: ${sale.invoiceNumber}")
    sb.appendLine("التاريخ: ${formatTimestampArabic(sale.createdAtMillis)}")
    sb.appendLine("طريقة الدفع: ${sale.resolvedPaymentMethod().arabicLabel}")
    sb.appendLine("----------------------------")
    items.forEach { item ->
        sb.appendLine("${item.productName} × ${item.quantity} = ${formatCurrency(item.lineTotal, cur)}")
        if (!item.addOns.isNullOrBlank()) {
            sb.appendLine("   + إضافات: ${item.addOns}")
        }
    }
    sb.appendLine("----------------------------")
    if (sale.discountAmount > 0.0) {
        sb.appendLine("المجموع الفرعي: ${formatCurrency(sale.subtotalAmount, cur)}")
        sb.appendLine("الخصم: -${formatCurrency(sale.discountAmount, cur)}")
    }
    if (sale.taxAmount > 0.0) {
        sb.appendLine("الضريبة: ${formatCurrency(sale.taxAmount, cur)}")
    }
    sb.appendLine("الإجمالي: ${formatCurrency(sale.totalAmount, cur)}")
    if (!sale.note.isNullOrBlank()) {
        sb.appendLine("ملاحظات الطلب: ${sale.note}")
    }
    return sb.toString()
}

@Composable
fun StockStatusPill(product: Product, modifier: Modifier = Modifier) {
    val semantic = LocalProSalesColors.current
    val (bg, fg, label) = when {
        product.outOfStock() -> Triple(semantic.dangerContainer, semantic.danger, "نفد المخزون")
        product.needsRestock() -> Triple(semantic.warningContainer, semantic.warning, "منخفض (${product.quantity})")
        else -> Triple(semantic.successContainer, semantic.success, "متوفر (${product.quantity})")
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MetricStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    tintBg: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tintBg)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SevenDaySalesChart(
    bars: List<DailySalesBar>,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val semantic = LocalProSalesColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = (bars.maxOfOrNull { it.totalAmount } ?: 0.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.44f).coerceAtMost(36.dp.toPx())
            val maxBarHeight = size.height - 8.dp.toPx()

            bars.forEachIndexed { idx, bar ->
                val centerX = slotWidth * idx + slotWidth / 2f
                val left = centerX - barWidth / 2f

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 4.dp.toPx()),
                    size = Size(barWidth, maxBarHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )

                val ratio = (bar.totalAmount / maxVal).toFloat().coerceIn(0f, 1f)
                val barHeight = if (bar.totalAmount > 0.0) {
                    (maxBarHeight * ratio).coerceAtLeast(12.dp.toPx())
                } else {
                    4.dp.toPx()
                }
                val top = size.height - 4.dp.toPx() - barHeight
                val barBrush = when {
                    bar.isToday -> Brush.verticalGradient(
                        listOf(semantic.heroEnd, primary)
                    )
                    bar.totalAmount > 0.0 -> Brush.verticalGradient(
                        listOf(secondary.copy(alpha = 0.9f), secondary.copy(alpha = 0.6f))
                    )
                    else -> Brush.verticalGradient(listOf(trackColor, trackColor))
                }
                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.dayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bar.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TopSellingProductsChart(
    products: List<Product>,
    currency: CurrencyConfig,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        LocalProSalesColors.current.heroEnd,
        LocalProSalesColors.current.warning
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val topList = remember(products) { products.take(5) }
    val totalUnitsAcrossTop = remember(topList) { topList.sumOf { it.totalSold } }
    val maxSold = remember(topList) { (topList.maxOfOrNull { it.totalSold } ?: 0L).coerceAtLeast(1L) }

    if (topList.isEmpty() || totalUnitsAcrossTop <= 0L) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.small,
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "سيظهر الرسم البياني لأكثر المنتجات مبيعاً تلقائياً فور إتمام أول عملية بيع.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // Proportional stacked summary bar
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(50))
        ) {
            var cursorX = if (isRtl) size.width else 0f
            topList.forEachIndexed { idx, prod ->
                if (prod.totalSold > 0L) {
                    val share = prod.totalSold.toFloat() / totalUnitsAcrossTop.toFloat()
                    val segWidth = (size.width * share).coerceAtLeast(6.dp.toPx())
                    val left = if (isRtl) (cursorX - segWidth).coerceAtLeast(0f) else cursorX
                    drawRect(
                        color = palette[idx % palette.size],
                        topLeft = Offset(left, 0f),
                        size = Size(segWidth, size.height)
                    )
                    cursorX = if (isRtl) left else (left + segWidth)
                }
            }
        }

        // Individual horizontal ranked bars
        topList.forEachIndexed { index, product ->
            val barColor = palette[index % palette.size]
            val ratio = (product.totalSold.toFloat() / maxSold.toFloat()).coerceIn(0f, 1f)
            val pct = ((product.totalSold * 100.0) / totalUnitsAcrossTop.toDouble()).toInt()
            val estRevenue = product.totalSold * product.price

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${formatNumber(product.totalSold)} ${product.unit} ($pct%) • ${formatCurrency(estRevenue, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                ) {
                    val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner
                    )
                    if (product.totalSold > 0L) {
                        val fillWidth = (size.width * ratio).coerceAtLeast(10.dp.toPx())
                        val left = if (isRtl) size.width - fillWidth else 0f
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(barColor, barColor.copy(alpha = 0.72f))
                            ),
                            topLeft = Offset(left, 0f),
                            size = Size(fillWidth, size.height),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProSalesEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onAction) {
                Text(text = actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreSettingsModalSheet(
    currentSettings: StoreSettings,
    appUpdateState: AppUpdateCheckState,
    userDisplayName: String?,
    userEmail: String?,
    cloudSyncStatus: CloudSyncStatus,
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onSignInWithGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onSave: (storeName: String, currency: CurrencyConfig, taxRatePercent: Double) -> Unit,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onOpenReceiptDesign: () -> Unit,
    onReplayTutorial: () -> Unit,
    onCheckAppUpdate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalProSalesColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var storeName by remember(currentSettings) { mutableStateOf(currentSettings.storeName) }
    var selectedCurrency by remember(currentSettings) { mutableStateOf(currentSettings.currency) }
    var taxRateStr by remember(currentSettings) {
        mutableStateOf(
            if (currentSettings.taxRatePercent == 0.0) "0"
            else currentSettings.taxRatePercent.toString()
        )
    }
    var repoSlug by remember(currentSettings.updateRepoSlug) { mutableStateOf(currentSettings.updateRepoSlug) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CurrencyExchange,
                    contentDescription = "إعدادات المتجر والمظهر والتحديثات",
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "إعدادات المتجر والحساب",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Linked Google Account & Cloud Sync Status Card (or Local Guest Mode)
            val isSignedIn = !userEmail.isNullOrBlank() || !userDisplayName.isNullOrBlank()
            Surface(
                color = if (isSignedIn) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(
                    1.dp,
                    if (isSignedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSignedIn) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        ) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.Rounded.AccountCircle else Icons.Rounded.CloudOff,
                                contentDescription = if (isSignedIn) "حساب جوجل" else "الوضع المحلي",
                                tint = if (isSignedIn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSignedIn) {
                                    userDisplayName?.takeIf { it.isNotBlank() } ?: "حساب جوجل المرتبط"
                                } else {
                                    "الوضع المحلي (بدون حساب)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isSignedIn) {
                                    userEmail?.takeIf { it.isNotBlank() } ?: "مزامنة سحابية مفعّلة"
                                } else {
                                    "البيانات محفوظة على هذا الجهاز • اربط جوجل للمزامنة"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isSignedIn) {
                        if (!authErrorMessage.isNullOrBlank()) {
                            Surface(
                                color = semantic.dangerContainer,
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "خطأ ربط الحساب",
                                        tint = semantic.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = authErrorMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.danger
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = onSignInWithGoogle,
                            enabled = !isSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_link_google_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري ربط حساب جوجل...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Login,
                                    contentDescription = "ربط حساب جوجل",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ربط حساب جوجل للمزامنة السحابية")
                            }
                        }
                    } else {
                        val (syncIcon, syncColor, syncLabel) = when (cloudSyncStatus) {
                            CloudSyncStatus.Synced -> Triple(
                                Icons.Rounded.CloudDone,
                                semantic.success,
                                "متزامن سحابياً • يعمل أوفلاين عند انقطاع الإنترنت"
                            )
                            CloudSyncStatus.Syncing -> Triple(
                                Icons.Rounded.CloudSync,
                                MaterialTheme.colorScheme.primary,
                                "جاري المزامنة مع السحابة..."
                            )
                            is CloudSyncStatus.OfflineOrError -> Triple(
                                Icons.Rounded.CloudOff,
                                semantic.warning,
                                cloudSyncStatus.message
                            )
                            CloudSyncStatus.Idle -> Triple(
                                Icons.Rounded.CloudDone,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                "جاهز للمزامنة بين الأجهزة"
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = syncLabel,
                                tint = syncColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = syncLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = syncColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = onSyncNow,
                                enabled = cloudSyncStatus != CloudSyncStatus.Syncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sync_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "مزامنة الآن",
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مزامنة الآن")
                            }
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onSignOut()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "تسجيل الخروج",
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تسجيل الخروج")
                            }
                        }
                    }
                }
            }

            // Theme Mode Selection (System / Light / Dark)
            Text(
                text = "مظهر التطبيق",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AppThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = currentSettings.themeMode == mode,
                        onClick = { onUpdateThemeMode(mode) },
                        label = { Text(mode.arabicLabel) },
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // Receipt Design Studio & Templates Entry
            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onOpenReceiptDesign()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_receipt_design_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = "تصميم الفاتورة والشعار",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("تصميم الفاتورة والشعار والقوالب (${ReceiptTemplate.entries.size})")
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onReplayTutorial()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("replay_tutorial_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = "إعادة عرض الدليل التعريفي",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("إعادة عرض الدليل التعريفي")
            }

            HorizontalDivider()

            OutlinedTextField(
                value = storeName,
                onValueChange = { if (it.length <= 50) storeName = it },
                label = { Text("اسم المتجر أو المطعم") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = taxRateStr,
                onValueChange = { taxRateStr = it },
                label = { Text("نسبة الضريبة % (اختياري)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(0.0 to "بدون ضريبة (0%)", 16.0 to "ضريبة الأردن (16%)", 15.0 to "15%", 5.0 to "5%").forEach { (rate, label) ->
                    val current = parseDecimalInput(taxRateStr) ?: 0.0
                    FilterChip(
                        selected = current == rate,
                        onClick = { taxRateStr = if (rate == 0.0) "0" else rate.toInt().toString() },
                        label = { Text(label) }
                    )
                }
            }

            HorizontalDivider()

            Text(
                text = "اختر العملة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                items(CurrencyConfig.entries, key = { it.code }) { currency ->
                    val isSelected = selectedCurrency == currency
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCurrency = currency }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedCurrency = currency }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = currency.arabicName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = currency.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = currency.symbol,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // App Update Checker Section
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = "تحديثات التطبيق",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تحديثات التطبيق",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "الإصدار ${AppUpdateHelper.currentVersionLabel()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = repoSlug,
                        onValueChange = { if (it.length <= 120) repoSlug = it },
                        label = { Text("مستودع التحديثات (اسم_المستخدم/اسم_المشروع)") },
                        placeholder = { Text("مثال: username/Pro-sales-pos") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_repo_input")
                    )

                    when (appUpdateState) {
                        is AppUpdateCheckState.Idle -> Unit
                        is AppUpdateCheckState.Checking -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "جاري فحص التحديثات...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        is AppUpdateCheckState.UpToDate -> {
                            Text(
                                text = "التطبيق محدث لأحدث إصدار (${appUpdateState.currentVersion})",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.success,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        is AppUpdateCheckState.UpdateAvailable -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "يتوفر تحديث جديد: ${appUpdateState.latestVersion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Button(
                                    onClick = {
                                        AppUpdateHelper.openExternalUrl(
                                            context,
                                            appUpdateState.downloadUrl
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("تنزيل وتثبيت التحديث الجديد")
                                }
                            }
                        }
                        is AppUpdateCheckState.Error -> {
                            Text(
                                text = appUpdateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.danger
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalButton(
                            onClick = { onCheckAppUpdate(repoSlug) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("check_app_update_button")
                        ) {
                            Text("فحص التحديثات")
                        }
                        OutlinedButton(
                            onClick = {
                                AppUpdateHelper.openPlayStoreUpdate(context)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("فتح المتجر")
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("إلغاء")
                }
                Button(
                    onClick = {
                        val tax = (parseDecimalInput(taxRateStr) ?: 0.0).coerceIn(0.0, 50.0)
                        onSave(storeName.trim(), selectedCurrency, tax)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "حفظ الإعدادات",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ الإعدادات")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
