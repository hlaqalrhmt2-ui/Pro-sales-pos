package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReceiptTemplate
import com.example.data.model.StoreSettings
import com.example.ui.theme.LocalProSalesColors

private data class PreviewPalette(
    val paperBg: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accent: Color,
    val headerBg: Color,
    val headerInk: Color,
    val bannerBg: Color,
    val bannerInk: Color,
    val metaBg: Color,
    val totalBg: Color,
    val totalInk: Color,
    val frameStroke: Color,
    val isDarkHeader: Boolean = false
)

private fun previewPaletteFor(template: ReceiptTemplate): PreviewPalette = when (template) {
    ReceiptTemplate.RESTAURANT_TICKET -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color(0xFF0F172A),
        inkSecondary = Color(0xFF475569),
        accent = Color(0xFF1D4ED8),
        headerBg = Color.White,
        headerInk = Color(0xFF0F172A),
        bannerBg = Color(0xFF0F172A),
        bannerInk = Color.White,
        metaBg = Color(0xFFF1F5F9),
        totalBg = Color(0xFFDBEAFE),
        totalInk = Color(0xFF1D4ED8),
        frameStroke = Color(0xFFCBD5E1)
    )
    ReceiptTemplate.CLASSIC_THERMAL -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color.Black,
        inkSecondary = Color(0xFF1F2937),
        accent = Color.Black,
        headerBg = Color.White,
        headerInk = Color.Black,
        bannerBg = Color(0xFFF3F4F6),
        bannerInk = Color.Black,
        metaBg = Color(0xFFF9FAFB),
        totalBg = Color(0xFFE5E7EB),
        totalInk = Color.Black,
        frameStroke = Color.Black
    )
    ReceiptTemplate.MODERN_GRADIENT -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color(0xFF0F172A),
        inkSecondary = Color(0xFF475569),
        accent = Color(0xFF1D4ED8),
        headerBg = Color(0xFFEFF6FF),
        headerInk = Color(0xFF1E3A8A),
        bannerBg = Color(0xFF1D4ED8),
        bannerInk = Color.White,
        metaBg = Color(0xFFEFF6FF),
        totalBg = Color(0xFFDBEAFE),
        totalInk = Color(0xFF1E40AF),
        frameStroke = Color(0xFF93C5FD)
    )
    ReceiptTemplate.LUXURY_DARK -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color(0xFF111827),
        inkSecondary = Color(0xFF4B5563),
        accent = Color(0xFFD97706),
        headerBg = Color(0xFF111827),
        headerInk = Color(0xFFFBBF24),
        bannerBg = Color(0xFF1F2937),
        bannerInk = Color(0xFFFDE68A),
        metaBg = Color(0xFFFFFBEB),
        totalBg = Color(0xFF111827),
        totalInk = Color(0xFFFBBF24),
        frameStroke = Color(0xFFD97706),
        isDarkHeader = true
    )
    ReceiptTemplate.MINIMAL_COMPACT -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color(0xFF0F172A),
        inkSecondary = Color(0xFF64748B),
        accent = Color(0xFF475569),
        headerBg = Color.White,
        headerInk = Color(0xFF0F172A),
        bannerBg = Color(0xFFF8FAFC),
        bannerInk = Color(0xFF0F172A),
        metaBg = Color(0xFFF8FAFC),
        totalBg = Color(0xFFF1F5F9),
        totalInk = Color(0xFF0F172A),
        frameStroke = Color(0xFFE2E8F0)
    )
    ReceiptTemplate.BUSINESS_GRID -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color(0xFF0F172A),
        inkSecondary = Color(0xFF334155),
        accent = Color(0xFF0369A1),
        headerBg = Color(0xFF0369A1),
        headerInk = Color.White,
        bannerBg = Color(0xFFE0F2FE),
        bannerInk = Color(0xFF0C4A6E),
        metaBg = Color(0xFFF8FAFC),
        totalBg = Color(0xFFE0F2FE),
        totalInk = Color(0xFF0369A1),
        frameStroke = Color(0xFF0369A1),
        isDarkHeader = true
    )
    ReceiptTemplate.FRESH_EMERALD -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color(0xFF064E3B),
        inkSecondary = Color(0xFF047857),
        accent = Color(0xFF0F766E),
        headerBg = Color(0xFFECFDF5),
        headerInk = Color(0xFF065F46),
        bannerBg = Color(0xFF0F766E),
        bannerInk = Color.White,
        metaBg = Color(0xFFF0FDFA),
        totalBg = Color(0xFFCCFBF1),
        totalInk = Color(0xFF0F766E),
        frameStroke = Color(0xFF5EEAD4)
    )
    ReceiptTemplate.ROYAL_FRAME -> PreviewPalette(
        paperBg = Color.White,
        inkPrimary = Color(0xFF1E1B4B),
        inkSecondary = Color(0xFF4C1D95),
        accent = Color(0xFF6D28D9),
        headerBg = Color(0xFFF5F3FF),
        headerInk = Color(0xFF4C1D95),
        bannerBg = Color(0xFF6D28D9),
        bannerInk = Color.White,
        metaBg = Color(0xFFF5F3FF),
        totalBg = Color(0xFFEDE9FE),
        totalInk = Color(0xFF5B21B6),
        frameStroke = Color(0xFF6D28D9)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalReceiptPreviewModal(
    receipt: PrintableReceipt,
    storeSettings: StoreSettings = StoreSettings(),
    onSelectTemplate: (ReceiptTemplate) -> Unit = {},
    onOpenDesignStudio: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalProSalesColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = previewPaletteFor(storeSettings.receiptTemplate)
    val effectiveLogoPath = receipt.storeLogoPath ?: storeSettings.storeLogoPath
    val effectiveSubtitle = receipt.storeSubtitleOrAddress.ifBlank { storeSettings.storeSubtitleOrAddress }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "معاينة الفاتورة",
                        tint = semantic.success,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "معاينة الفاتورة (${storeSettings.receiptTemplate.arabicName})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("إغلاق")
                }
            }

            // Live 8-Template Switcher Strip + Design Studio Shortcut
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                if (onOpenDesignStudio != null) {
                    item {
                        FilledTonalButton(
                            onClick = onOpenDesignStudio,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("preview_open_design_studio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "تصميم الفاتورة والشعار",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("الشعار والتصميم")
                        }
                    }
                }
                items(ReceiptTemplate.entries, key = { it.name }) { template ->
                    FilterChip(
                        selected = storeSettings.receiptTemplate == template,
                        onClick = { onSelectTemplate(template) },
                        label = { Text(template.arabicName) },
                        modifier = Modifier.testTag("preview_template_${template.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Scrollable Visual Paper Receipt
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .weight(weight = 1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = palette.paperBg,
                    border = BorderStroke(
                        width = if (storeSettings.receiptTemplate == ReceiptTemplate.ROYAL_FRAME ||
                            storeSettings.receiptTemplate == ReceiptTemplate.LUXURY_DARK ||
                            storeSettings.receiptTemplate == ReceiptTemplate.BUSINESS_GRID
                        ) 2.dp else 1.dp,
                        color = palette.frameStroke
                    ),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (storeSettings.receiptTemplate == ReceiptTemplate.MODERN_GRADIENT) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF0F172A), Color(0xFF1D4ED8), Color(0xFF0EA5E9))
                                        )
                                    )
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            // Header Block (supports Dark Header for Luxury/Business & Light Header for others)
                            Surface(
                                color = palette.headerBg,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            vertical = if (palette.isDarkHeader) 12.dp else 4.dp,
                                            horizontal = 10.dp
                                        )
                                ) {
                                    // Custom Restaurant Logo ONLY (never ProSales logo)
                                    if (storeSettings.showLogoOnReceipt && !effectiveLogoPath.isNullOrBlank()) {
                                        RestaurantLogoThumbnail(
                                            logoPath = effectiveLogoPath,
                                            contentDescription = "شعار ${receipt.storeName}",
                                            size = 54.dp,
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    Text(
                                        text = receipt.storeName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.headerInk,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    if (effectiveSubtitle.isNotBlank()) {
                                        Text(
                                            text = effectiveSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (palette.isDarkHeader) Color.White.copy(alpha = 0.85f) else palette.inkSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    } else {
                                        Text(
                                            text = "إيصال طلب ومبيعات",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (palette.isDarkHeader) Color.White.copy(alpha = 0.8f) else palette.inkSecondary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Restaurant Order Number Ticket Callout
                            if (storeSettings.showOrderNumberOnReceipt) {
                                Surface(
                                    color = palette.bannerBg,
                                    shape = MaterialTheme.shapes.small,
                                    border = if (storeSettings.receiptTemplate == ReceiptTemplate.CLASSIC_THERMAL) {
                                        BorderStroke(1.5.dp, Color.Black)
                                    } else null,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "طلب ${receipt.orderNumber}",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = palette.bannerInk,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(
                                                color = palette.accent,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = receipt.orderType.arabicLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (!receipt.customerName.isNullOrBlank()) {
                                            Text(
                                                text = "العميل / الطاولة: ${receipt.customerName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.bannerInk.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            // Invoice Metadata Box
                            Surface(
                                color = palette.metaBg,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, palette.frameStroke.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    ReceiptKeyValueRow("رقم الفاتورة", receipt.invoiceNumber, boldValue = true, labelColor = palette.inkSecondary, valueColor = palette.inkPrimary)
                                    ReceiptKeyValueRow("التاريخ والوقت", formatTimestampArabic(receipt.timestampMillis), labelColor = palette.inkSecondary, valueColor = palette.inkPrimary)
                                    ReceiptKeyValueRow("طريقة الدفع", receipt.paymentMethod.arabicLabel, boldValue = true, labelColor = palette.inkSecondary, valueColor = palette.inkPrimary)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            PerforatedReceiptDivider(palette.frameStroke)
                            Spacer(modifier = Modifier.height(10.dp))

                            // Table Header
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "الصنف",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1.4f)
                                )
                                Text(
                                    text = "الكمية",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.6f)
                                )
                                Text(
                                    text = "المبلغ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(
                                color = palette.frameStroke.copy(alpha = 0.6f),
                                modifier = Modifier.padding(vertical = 6.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                receipt.items.forEach { item ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.weight(1.4f)) {
                                                Text(
                                                    text = item.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.inkPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = formatCurrency(item.unitPrice, receipt.currency),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkSecondary
                                                )
                                            }
                                            Text(
                                                text = "×${item.quantity}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.inkPrimary,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.weight(0.6f)
                                            )
                                            Text(
                                                text = formatCurrency(item.lineTotal, receipt.currency),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.inkPrimary,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (!item.addOns.isNullOrBlank()) {
                                            Surface(
                                                color = palette.metaBg,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "+ إضافات: ${item.addOns}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.accent,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            PerforatedReceiptDivider(palette.frameStroke)
                            Spacer(modifier = Modifier.height(10.dp))

                            if (receipt.discountAmount > 0.0 || receipt.taxAmount > 0.0) {
                                ReceiptKeyValueRow(
                                    "المجموع الفرعي",
                                    formatCurrency(receipt.subtotalAmount, receipt.currency),
                                    labelColor = palette.inkSecondary,
                                    valueColor = palette.inkPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (receipt.discountAmount > 0.0) {
                                ReceiptKeyValueRow(
                                    "الخصم",
                                    "-${formatCurrency(receipt.discountAmount, receipt.currency)}",
                                    labelColor = palette.inkSecondary,
                                    valueColor = semantic.success
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (receipt.taxAmount > 0.0) {
                                ReceiptKeyValueRow(
                                    "الضريبة",
                                    formatCurrency(receipt.taxAmount, receipt.currency),
                                    labelColor = palette.inkSecondary,
                                    valueColor = palette.inkPrimary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // Highlighted Total Due
                            Surface(
                                color = palette.totalBg,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = "الإجمالي (${receipt.totalUnits} وحدة)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (storeSettings.receiptTemplate == ReceiptTemplate.LUXURY_DARK) Color.White else palette.inkPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = formatCurrency(receipt.totalAmount, receipt.currency),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.totalInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (!receipt.note.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = palette.metaBg,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "ملاحظة: ${receipt.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkPrimary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (receipt.lowStockAlerts.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = semantic.warningContainer,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = "تنبيه مخزون منخفض",
                                            tint = semantic.warning,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "انخفض المخزون تحت الحد الأدنى: " +
                                                receipt.lowStockAlerts.joinToString("، ") { "${it.name} (${it.quantity})" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.warning
                                        )
                                    }
                                }
                            }

                            if (storeSettings.showBarcodeOnReceipt) {
                                Spacer(modifier = Modifier.height(12.dp))
                                ReceiptBarcodeVisual(seedText = receipt.invoiceNumber, barColor = palette.inkPrimary)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = storeSettings.receiptFooterText.ifBlank { "شكراً لزيارتكم • ${receipt.storeName}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Print & Share Action Bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Button(
                    onClick = { printReceiptOnDevice(context, receipt, storeSettings) },
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("print_receipt_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = "طباعة الإيصال",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("طباعة")
                }
                FilledTonalButton(
                    onClick = { shareReceiptPdf(context, receipt, storeSettings) },
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("share_receipt_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = "مشاركة الفاتورة بصيغة PDF",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مشاركة PDF")
                }
                OutlinedButton(
                    onClick = {
                        shareArabicText(
                            context = context,
                            subject = "فاتورة ${receipt.invoiceNumber}",
                            text = buildPrintableReceiptShareText(receipt, storeSettings)
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_receipt_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "مشاركة نص الفاتورة",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiptKeyValueRow(
    label: String,
    value: String,
    boldValue: Boolean = false,
    labelColor: Color,
    valueColor: Color
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun PerforatedReceiptDivider(lineColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawLine(
            color = lineColor,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        )
    }
}

@Composable
private fun ReceiptBarcodeVisual(seedText: String, barColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.72f)
            .height(34.dp)
    ) {
        val bars = 38
        val slot = size.width / bars
        val seed = seedText.hashCode()
        for (i in 0 until bars) {
            val patternBit = ((seed shr (i % 16)) xor (i * 7)) and 3
            val barWidth = when (patternBit) {
                0 -> slot * 0.35f
                1 -> slot * 0.65f
                2 -> slot * 0.50f
                else -> slot * 0.80f
            }
            if (i % 5 != 3 || i == 0 || i == bars - 1) {
                drawRect(
                    color = barColor.copy(alpha = 0.88f),
                    topLeft = Offset(i * slot, 0f),
                    size = Size(barWidth, size.height)
                )
            }
        }
    }
}
