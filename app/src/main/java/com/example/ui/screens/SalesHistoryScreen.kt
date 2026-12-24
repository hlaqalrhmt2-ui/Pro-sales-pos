package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReceiptTemplate
import com.example.data.model.Sale
import com.example.data.model.SaleItem
import com.example.data.model.StoreSettings
import com.example.ui.components.GeminiTriggerChip
import com.example.ui.components.PrintableReceipt
import com.example.ui.components.ProSalesEmptyState
import com.example.ui.components.ProfessionalReceiptPreviewModal
import com.example.ui.components.buildSaleHistoryShareText
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatTimestampArabic
import com.example.ui.components.printSalesReportOnDevice
import com.example.ui.components.shareArabicText
import com.example.ui.components.shareReceiptPdf
import com.example.ui.components.toPrintable
import com.example.ui.state.UiState
import com.example.ui.theme.LocalProSalesColors
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesHistoryScreen(
    storeSettings: StoreSettings,
    salesState: UiState<List<Sale>>,
    saleItemsState: UiState<List<SaleItem>>?,
    onSelectSale: (Sale) -> Unit,
    onClearSelectedSale: () -> Unit,
    onDeleteSale: (Sale, Boolean) -> Unit,
    onSelectTemplate: (ReceiptTemplate) -> Unit,
    onOpenDesignStudio: () -> Unit,
    onOpenGemini: () -> Unit,
    onNavigateToPos: () -> Unit,
    modifier: Modifier = Modifier
) {
    var todayOnly by remember { mutableStateOf(false) }
    var selectedSale by remember { mutableStateOf<Sale?>(null) }
    var deleteTargetSale by remember { mutableStateOf<Sale?>(null) }
    var restoreStockOnDelete by remember { mutableStateOf(true) }
    var previewPrintableReceipt by remember { mutableStateOf<PrintableReceipt?>(null) }
    val context = LocalContext.current
    val semantic = LocalProSalesColors.current
    val currency = storeSettings.currency

    val startOfToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val allSales = (salesState as? UiState.Success)?.data.orEmpty()
    val filteredSales = remember(allSales, todayOnly) {
        if (!todayOnly) allSales else allSales.filter { it.createdAtMillis >= startOfToday }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "سجل المبيعات والفواتير",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                GeminiTriggerChip(
                    onClick = onOpenGemini,
                    compact = true
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !todayOnly,
                        onClick = { todayOnly = false },
                        label = { Text("الكل") }
                    )
                    FilterChip(
                        selected = todayOnly,
                        onClick = { todayOnly = true },
                        label = { Text("اليوم") }
                    )
                }
                if (filteredSales.isNotEmpty()) {
                    val periodTitle = if (todayOnly) "تقرير مبيعات اليوم" else "تقرير المبيعات الشامل"
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                printSalesReportOnDevice(
                                    context = context,
                                    storeName = storeSettings.storeName,
                                    reportTitle = periodTitle,
                                    sales = filteredSales,
                                    currency = currency
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("print_sales_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = "طباعة التقرير",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("طباعة")
                        }
                        FilledTonalButton(
                            onClick = {
                                val totalSum = filteredSales.sumOf { it.totalAmount }
                                val totalProfit = filteredSales.sumOf { it.estimatedProfit }
                                val report = buildString {
                                    appendLine("$periodTitle - ${storeSettings.storeName}")
                                    appendLine("عدد الفواتير: ${filteredSales.size}")
                                    appendLine("إجمالي المبيعات: ${formatCurrency(totalSum, currency)}")
                                    if (totalProfit > 0.0) {
                                        appendLine("صافي الربح التقديري: ${formatCurrency(totalProfit, currency)}")
                                    }
                                    appendLine("----------------------------")
                                    filteredSales.take(15).forEach { s ->
                                        appendLine("${s.invoiceNumber} | ${formatCurrency(s.totalAmount, s.resolvedCurrency())} (${s.resolvedPaymentMethod().arabicLabel})")
                                    }
                                }
                                shareArabicText(context, periodTitle, report)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_sales_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "مشاركة التقرير",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مشاركة")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (salesState) {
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
                            text = salesState.message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is UiState.Success -> {
                    if (filteredSales.isEmpty()) {
                        ProSalesEmptyState(
                            icon = Icons.Rounded.ReceiptLong,
                            title = if (todayOnly) "لا توجد مبيعات اليوم بعد" else "سجل المبيعات فارغ",
                            description = "أتمم أول عملية بيع في نقطة البيع لتظهر الفواتير والتفاصيل هنا.",
                            actionLabel = "الانتقال لنقطة البيع",
                            onAction = onNavigateToPos,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val totalSum = remember(filteredSales) { filteredSales.sumOf { it.totalAmount } }
                        val totalProfit = remember(filteredSales) { filteredSales.sumOf { it.estimatedProfit } }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${filteredSales.size} فاتورة",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "الإجمالي: ${formatCurrency(totalSum, currency)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (totalProfit > 0.0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "الربح التقديري: +${formatCurrency(totalProfit, currency)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semantic.success,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Text(
                            text = "اضغط مطولاً على أي فاتورة لحذفها",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )

                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredSales, key = { it.id }) { sale ->
                                SaleInvoiceCard(
                                    sale = sale,
                                    onClick = {
                                        selectedSale = sale
                                        onSelectSale(sale)
                                    },
                                    onLongClick = {
                                        restoreStockOnDelete = true
                                        deleteTargetSale = sale
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedSale?.let { sale ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val saleCurrency = sale.resolvedCurrency()
        ModalBottomSheet(
            onDismissRequest = {
                selectedSale = null
                onClearSelectedSale()
            },
            sheetState = sheetState
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "طلب ${sale.displayOrderNumber()} • ${sale.resolvedOrderType().arabicLabel}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "فاتورة ${sale.invoiceNumber} • ${formatTimestampArabic(sale.createdAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!sale.customerName.isNullOrBlank()) {
                            Text(
                                text = "العميل / الطاولة: ${sale.customerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = sale.resolvedPaymentMethod().arabicLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                HorizontalDivider()

                when (saleItemsState) {
                    null, is UiState.Loading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> {
                        Text(
                            text = saleItemsState.message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    is UiState.Success -> {
                        saleItemsState.data.forEach { item ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.productName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${formatCurrency(item.unitPrice, saleCurrency)} × ${item.quantity}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatCurrency(item.lineTotal, saleCurrency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (!item.addOns.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "+ إضافات: ${item.addOns}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!sale.note.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "ملاحظة: ${sale.note}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider()

                if (sale.discountAmount > 0.0 || sale.taxAmount > 0.0) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("المجموع الفرعي", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatCurrency(sale.subtotalAmount, saleCurrency), style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (sale.discountAmount > 0.0) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("الخصم", style = MaterialTheme.typography.bodySmall, color = semantic.success)
                        Text("-${formatCurrency(sale.discountAmount, saleCurrency)}", style = MaterialTheme.typography.bodySmall, color = semantic.success)
                    }
                }
                if (sale.taxAmount > 0.0) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("الضريبة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatCurrency(sale.taxAmount, saleCurrency), style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (sale.estimatedProfit > 0.0) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("الربح التقديري", style = MaterialTheme.typography.bodySmall, color = semantic.success)
                        Text("+${formatCurrency(sale.estimatedProfit, saleCurrency)}", style = MaterialTheme.typography.bodySmall, color = semantic.success, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "الإجمالي (${sale.totalUnits} وحدة)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatCurrency(sale.totalAmount, saleCurrency),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            val items = (saleItemsState as? UiState.Success)?.data.orEmpty()
                            previewPrintableReceipt = sale.toPrintable(storeSettings, items)
                        },
                        enabled = saleItemsState is UiState.Success,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_print_invoice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "معاينة وطباعة الفاتورة",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("معاينة وطباعة")
                    }
                    FilledTonalButton(
                        onClick = {
                            val items = (saleItemsState as? UiState.Success)?.data.orEmpty()
                            shareReceiptPdf(context, sale.toPrintable(storeSettings, items), storeSettings)
                        },
                        enabled = saleItemsState is UiState.Success,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_invoice_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "مشاركة الفاتورة PDF",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاركة PDF")
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            val items = (saleItemsState as? UiState.Success)?.data.orEmpty()
                            val txt = buildSaleHistoryShareText(storeSettings.storeName, sale, items)
                            shareArabicText(context, "فاتورة ${sale.invoiceNumber}", txt)
                        },
                        enabled = saleItemsState is UiState.Success,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_sale_invoice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "مشاركة نص الفاتورة",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاركة كنص")
                    }
                    TextButton(
                        onClick = {
                            selectedSale = null
                            onClearSelectedSale()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("إغلاق")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    deleteTargetSale?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTargetSale = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "حذف عملية البيع",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "حذف الفاتورة ${target.displayOrderNumber()}؟",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "سيتم حذف الفاتورة رقم ${target.invoiceNumber} بقيمة ${formatCurrency(target.totalAmount, target.resolvedCurrency())} نهائياً من السجل.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = restoreStockOnDelete,
                            onCheckedChange = { restoreStockOnDelete = it }
                        )
                        Text(
                            text = "إرجاع الكميات المباعة إلى المخزون",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSale(target, restoreStockOnDelete)
                        if (selectedSale?.id == target.id) {
                            selectedSale = null
                            onClearSelectedSale()
                        }
                        deleteTargetSale = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_sale_button")
                ) {
                    Text("حذف البيع")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetSale = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    previewPrintableReceipt?.let { printable ->
        ProfessionalReceiptPreviewModal(
            receipt = printable,
            storeSettings = storeSettings,
            onSelectTemplate = onSelectTemplate,
            onOpenDesignStudio = onOpenDesignStudio,
            onDismiss = { previewPrintableReceipt = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SaleInvoiceCard(
    sale: Sale,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val saleCurrency = sale.resolvedCurrency()
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("sale_card_${sale.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "طلب ${sale.displayOrderNumber()} (${sale.resolvedOrderType().arabicLabel})" +
                        if (!sale.customerName.isNullOrBlank()) " • ${sale.customerName}" else "",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${sale.invoiceNumber} • ${formatTimestampArabic(sale.createdAtMillis)} • ${sale.totalUnits} وحدة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatCurrency(sale.totalAmount, saleCurrency),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = sale.resolvedPaymentMethod().arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
