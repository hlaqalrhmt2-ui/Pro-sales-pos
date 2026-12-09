package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CheckoutReceipt
import com.example.data.model.CurrencyConfig
import com.example.data.model.OrderType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.SaleItem
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

data class PrintableReceiptItem(
    val name: String,
    val unitPrice: Double,
    val quantity: Long,
    val lineTotal: Double,
    val addOns: String? = null
)

data class PrintableReceipt(
    val storeName: String,
    val invoiceNumber: String,
    val orderNumber: String,
    val orderType: OrderType = OrderType.TAKEAWAY,
    val customerName: String? = null,
    val timestampMillis: Long,
    val paymentMethod: PaymentMethod,
    val currency: CurrencyConfig,
    val items: List<PrintableReceiptItem>,
    val subtotalAmount: Double,
    val discountAmount: Double,
    val taxAmount: Double,
    val totalAmount: Double,
    val totalUnits: Long,
    val note: String? = null,
    val lowStockAlerts: List<Product> = emptyList()
)

fun CheckoutReceipt.toPrintable(storeName: String): PrintableReceipt = PrintableReceipt(
    storeName = storeName,
    invoiceNumber = invoiceNumber,
    orderNumber = orderNumber,
    orderType = orderType,
    customerName = customerName,
    timestampMillis = System.currentTimeMillis(),
    paymentMethod = paymentMethod,
    currency = currency,
    items = items.map { line ->
        PrintableReceiptItem(
            name = line.product.name,
            unitPrice = line.product.price,
            quantity = line.quantity,
            lineTotal = line.lineTotal,
            addOns = line.addOns.trim().takeIf { it.isNotEmpty() }
        )
    },
    subtotalAmount = subtotalAmount,
    discountAmount = discountAmount,
    taxAmount = taxAmount,
    totalAmount = totalAmount,
    totalUnits = totalUnits,
    note = note,
    lowStockAlerts = lowStockAlerts
)

fun Sale.toPrintable(storeName: String, saleItems: List<SaleItem>): PrintableReceipt = PrintableReceipt(
    storeName = storeName,
    invoiceNumber = invoiceNumber,
    orderNumber = displayOrderNumber(),
    orderType = resolvedOrderType(),
    customerName = customerName,
    timestampMillis = createdAtMillis,
    paymentMethod = resolvedPaymentMethod(),
    currency = resolvedCurrency(),
    items = saleItems.map { item ->
        PrintableReceiptItem(
            name = item.productName,
            unitPrice = item.unitPrice,
            quantity = item.quantity,
            lineTotal = item.lineTotal,
            addOns = item.addOns
        )
    },
    subtotalAmount = subtotalAmount,
    discountAmount = discountAmount,
    taxAmount = taxAmount,
    totalAmount = totalAmount,
    totalUnits = totalUnits,
    note = note
)

fun buildPrintableReceiptShareText(receipt: PrintableReceipt): String = buildString {
    appendLine("${receipt.storeName} • إيصال طلب")
    appendLine("رقم الطلب: ${receipt.orderNumber} (${receipt.orderType.arabicLabel})")
    if (!receipt.customerName.isNullOrBlank()) {
        appendLine("العميل / الطاولة: ${receipt.customerName}")
    }
    appendLine("رقم الفاتورة: ${receipt.invoiceNumber}")
    appendLine("التاريخ: ${formatTimestampArabic(receipt.timestampMillis)}")
    appendLine("طريقة الدفع: ${receipt.paymentMethod.arabicLabel}")
    appendLine("----------------------------")
    receipt.items.forEach { item ->
        appendLine("${item.name} × ${item.quantity} = ${formatCurrency(item.lineTotal, receipt.currency)}")
        if (!item.addOns.isNullOrBlank()) {
            appendLine("   + إضافات: ${item.addOns}")
        }
    }
    appendLine("----------------------------")
    if (receipt.discountAmount > 0.0 || receipt.taxAmount > 0.0) {
        appendLine("المجموع الفرعي: ${formatCurrency(receipt.subtotalAmount, receipt.currency)}")
    }
    if (receipt.discountAmount > 0.0) {
        appendLine("الخصم: -${formatCurrency(receipt.discountAmount, receipt.currency)}")
    }
    if (receipt.taxAmount > 0.0) {
        appendLine("الضريبة: ${formatCurrency(receipt.taxAmount, receipt.currency)}")
    }
    appendLine("الإجمالي المستحق: ${formatCurrency(receipt.totalAmount, receipt.currency)}")
    if (!receipt.note.isNullOrBlank()) {
        appendLine("إضافات وملاحظات الطلب: ${receipt.note}")
    }
    appendLine("شكراً لزيارتكم!")
}

fun printReceiptOnDevice(context: Context, receipt: PrintableReceipt) {
    val printManager = context.getSystemService(PrintManager::class.java)
    if (printManager == null) {
        Toast.makeText(context, "خدمة الطباعة غير متوفرة على هذا الجهاز", Toast.LENGTH_SHORT).show()
        return
    }
    val jobName = "ProSales_${receipt.invoiceNumber}"
    val adapter = ReceiptPrintDocumentAdapter(context.applicationContext, receipt)
    val attrs = PrintAttributes.Builder()
        .setMediaSize(PrintAttributes.MediaSize.ISO_A5)
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .build()
    printManager.print(jobName, adapter, attrs)
}

fun printSalesReportOnDevice(
    context: Context,
    storeName: String,
    reportTitle: String,
    sales: List<Sale>,
    currency: CurrencyConfig
) {
    val printManager = context.getSystemService(PrintManager::class.java)
    if (printManager == null) {
        Toast.makeText(context, "خدمة الطباعة غير متوفرة على هذا الجهاز", Toast.LENGTH_SHORT).show()
        return
    }
    val jobName = "ProSales_Report_${System.currentTimeMillis()}"
    val adapter = SalesReportPrintDocumentAdapter(
        context = context.applicationContext,
        storeName = storeName,
        reportTitle = reportTitle,
        sales = sales,
        currency = currency
    )
    val attrs = PrintAttributes.Builder()
        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        .build()
    printManager.print(jobName, adapter, attrs)
}

fun shareReceiptPdf(context: Context, receipt: PrintableReceipt) {
    try {
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeName = receipt.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val pdfFile = File(receiptsDir, "Invoice_$safeName.pdf")

        val pageWidth = 420
        val addOnCount = receipt.items.count { !it.addOns.isNullOrBlank() }
        val extraNoteSpace = if (!receipt.note.isNullOrBlank()) 46 else 0
        val estimatedHeight = (540 + receipt.items.size * 42 + addOnCount * 24 + extraNoteSpace).coerceAtLeast(620)
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
            val page = document.startPage(pageInfo)
            drawReceiptCanvas(context, page.canvas, pageWidth, estimatedHeight, receipt)
            document.finishPage(page)

            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "فاتورة ${receipt.invoiceNumber} - ${receipt.storeName}")
            putExtra(Intent.EXTRA_TEXT, "مرفق فاتورة المبيعات رقم ${receipt.invoiceNumber} من ${receipt.storeName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الفاتورة (PDF)"))
    } catch (_: Exception) {
        shareArabicText(
            context = context,
            subject = "فاتورة ${receipt.invoiceNumber}",
            text = buildPrintableReceiptShareText(receipt)
        )
    }
}

private class ReceiptPrintDocumentAdapter(
    private val context: Context,
    private val receipt: PrintableReceipt
) : PrintDocumentAdapter() {

    private var pdfDocument: PrintedPdfDocument? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        pdfDocument?.close()
        pdfDocument = PrintedPdfDocument(context, newAttributes)

        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }

        val info = PrintDocumentInfo.Builder("ProSales_${receipt.invoiceNumber}.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(1)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        val doc = pdfDocument ?: run {
            callback.onWriteFailed("تعذر تجهيز مستند الطباعة")
            return
        }
        try {
            val page = doc.startPage(0)
            if (cancellationSignal?.isCanceled == true) {
                doc.finishPage(page)
                callback.onWriteCancelled()
                return
            }
            val pageBounds = page.info.contentRect
            drawReceiptCanvas(
                context = context,
                canvas = page.canvas,
                pageWidth = pageBounds.width().coerceAtLeast(360),
                pageHeight = pageBounds.height().coerceAtLeast(520),
                receipt = receipt
            )
            doc.finishPage(page)

            FileOutputStream(destination.fileDescriptor).use { out ->
                doc.writeTo(out)
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: IOException) {
            callback.onWriteFailed(e.localizedMessage ?: "فشل كتابة ملف الطباعة")
        } finally {
            doc.close()
            pdfDocument = null
        }
    }
}

private class SalesReportPrintDocumentAdapter(
    private val context: Context,
    private val storeName: String,
    private val reportTitle: String,
    private val sales: List<Sale>,
    private val currency: CurrencyConfig
) : PrintDocumentAdapter() {

    private var pdfDocument: PrintedPdfDocument? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        pdfDocument?.close()
        pdfDocument = PrintedPdfDocument(context, newAttributes)

        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }

        val info = PrintDocumentInfo.Builder("ProSales_Report.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(1)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        val doc = pdfDocument ?: run {
            callback.onWriteFailed("تعذر تجهيز التقرير للطباعة")
            return
        }
        try {
            val page = doc.startPage(0)
            if (cancellationSignal?.isCanceled == true) {
                doc.finishPage(page)
                callback.onWriteCancelled()
                return
            }
            val bounds = page.info.contentRect
            drawSalesReportCanvas(
                context = context,
                canvas = page.canvas,
                pageWidth = bounds.width().coerceAtLeast(420),
                storeName = storeName,
                reportTitle = reportTitle,
                sales = sales,
                currency = currency
            )
            doc.finishPage(page)

            FileOutputStream(destination.fileDescriptor).use { out ->
                doc.writeTo(out)
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: IOException) {
            callback.onWriteFailed(e.localizedMessage ?: "فشل طباعة التقرير")
        } finally {
            doc.close()
            pdfDocument = null
        }
    }
}

private fun drawReceiptCanvas(
    context: Context,
    canvas: Canvas,
    pageWidth: Int,
    pageHeight: Int,
    receipt: PrintableReceipt
) {
    canvas.drawColor(Color.WHITE)

    val cairoTypeface = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
        ?: Typeface.DEFAULT
    val boldTypeface = Typeface.create(cairoTypeface, Typeface.BOLD)

    val padX = 24f
    val contentWidth = (pageWidth - padX * 2f).toInt().coerceAtLeast(220)
    var y = 26f

    // Store Logo (centered)
    val logoBmp = runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_prosales_topo_p)
    }.getOrNull()
    if (logoBmp != null) {
        val logoSize = 46
        val scaled = Bitmap.createScaledBitmap(logoBmp, logoSize, logoSize, true)
        canvas.drawBitmap(scaled, (pageWidth - logoSize) / 2f, y, null)
        y += logoSize + 8f
    }

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 18f
        typeface = boldTypeface
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 11.5f
        typeface = cairoTypeface
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 11.5f
        typeface = cairoTypeface
    }
    val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 12f
        typeface = boldTypeface
    }
    val primaryBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D4ED8")
        textSize = 15f
        typeface = boldTypeface
    }

    y += drawRtlLayout(canvas, receipt.storeName, titlePaint, contentWidth, padX, y, Layout.Alignment.ALIGN_CENTER)
    y += 2f
    y += drawRtlLayout(canvas, "إيصال طلب ومبيعات", subPaint, contentWidth, padX, y, Layout.Alignment.ALIGN_CENTER)
    y += 10f

    // Restaurant-style prominent Order Ticket Banner
    val orderBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
    }
    val orderNumberWhitePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f
        typeface = boldTypeface
    }
    val orderTypeWhitePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        textSize = 12f
        typeface = boldTypeface
    }
    val bannerHeight = if (!receipt.customerName.isNullOrBlank()) 58f else 42f
    val bannerRect = RectF(padX, y, pageWidth - padX, y + bannerHeight)
    canvas.drawRoundRect(bannerRect, 10f, 10f, orderBannerPaint)
    drawRtlPair(
        canvas = canvas,
        rightLabel = "طلب ${receipt.orderNumber}",
        leftValue = receipt.orderType.arabicLabel,
        rightPaint = orderNumberWhitePaint,
        leftPaint = orderTypeWhitePaint,
        leftX = padX + 14f,
        rightX = pageWidth - padX - 14f,
        topY = y + 9f
    )
    if (!receipt.customerName.isNullOrBlank()) {
        drawRtlLayout(
            canvas = canvas,
            text = "العميل / الطاولة: ${receipt.customerName}",
            paint = orderTypeWhitePaint,
            width = contentWidth - 28,
            leftX = padX + 14f,
            topY = y + 36f,
            alignment = Layout.Alignment.ALIGN_NORMAL
        )
    }
    y += bannerHeight + 8f

    // Meta card
    val metaBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F1F5F9")
    }
    val metaRect = RectF(padX, y, pageWidth - padX, y + 60f)
    canvas.drawRoundRect(metaRect, 10f, 10f, metaBoxPaint)

    var metaY = y + 8f
    metaY += drawRtlPair(canvas, "رقم الفاتورة", receipt.invoiceNumber, subPaint, bodyBoldPaint, padX + 12f, pageWidth - padX - 12f, metaY)
    metaY += 4f
    metaY += drawRtlPair(canvas, "التاريخ", formatTimestampArabic(receipt.timestampMillis), subPaint, bodyPaint, padX + 12f, pageWidth - padX - 12f, metaY)
    drawRtlPair(canvas, "طريقة الدفع", receipt.paymentMethod.arabicLabel, subPaint, bodyBoldPaint, padX + 12f, pageWidth - padX - 12f, metaY + 4f)
    y += 72f

    // Dashed Divider
    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 1.5f
        pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    }
    canvas.drawLine(padX, y, pageWidth - padX, y, dashPaint)
    y += 12f

    // Table Header
    y += drawRtlPair(canvas, "الصنف والكمية", "الإجمالي", subPaint, subPaint, padX, pageWidth - padX, y)
    y += 4f
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        strokeWidth = 1f
    }
    canvas.drawLine(padX, y, pageWidth - padX, y, linePaint)
    y += 8f

    val addOnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F766E")
        textSize = 10.5f
        typeface = boldTypeface
    }

    // Items + Per-item Customer Add-ons
    receipt.items.forEach { item ->
        val label = "${item.name} (${item.quantity} × ${formatCurrency(item.unitPrice, receipt.currency)})"
        val value = formatCurrency(item.lineTotal, receipt.currency)
        y += drawRtlPair(canvas, label, value, bodyBoldPaint, bodyBoldPaint, padX, pageWidth - padX, y)
        if (!item.addOns.isNullOrBlank()) {
            y += 3f
            y += drawRtlLayout(
                canvas = canvas,
                text = "+ إضافات: ${item.addOns}",
                paint = addOnPaint,
                width = (contentWidth - 12).coerceAtLeast(140),
                leftX = padX + 6f,
                topY = y,
                alignment = Layout.Alignment.ALIGN_NORMAL
            )
        }
        y += 8f
    }

    y += 4f
    canvas.drawLine(padX, y, pageWidth - padX, y, dashPaint)
    y += 12f

    if (receipt.discountAmount > 0.0 || receipt.taxAmount > 0.0) {
        y += drawRtlPair(canvas, "المجموع الفرعي", formatCurrency(receipt.subtotalAmount, receipt.currency), subPaint, bodyPaint, padX, pageWidth - padX, y)
        y += 4f
    }
    if (receipt.discountAmount > 0.0) {
        y += drawRtlPair(canvas, "الخصم", "-${formatCurrency(receipt.discountAmount, receipt.currency)}", subPaint, bodyPaint, padX, pageWidth - padX, y)
        y += 4f
    }
    if (receipt.taxAmount > 0.0) {
        y += drawRtlPair(canvas, "الضريبة", formatCurrency(receipt.taxAmount, receipt.currency), subPaint, bodyPaint, padX, pageWidth - padX, y)
        y += 6f
    }

    // Total Highlight Box
    val totalBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DBEAFE")
    }
    val totalRect = RectF(padX, y, pageWidth - padX, y + 40f)
    canvas.drawRoundRect(totalRect, 10f, 10f, totalBoxPaint)
    drawRtlPair(
        canvas = canvas,
        rightLabel = "الإجمالي المستحق (${receipt.totalUnits} وحدة)",
        leftValue = formatCurrency(receipt.totalAmount, receipt.currency),
        rightPaint = bodyBoldPaint,
        leftPaint = primaryBoldPaint,
        leftX = padX + 12f,
        rightX = pageWidth - padX - 12f,
        topY = y + 11f
    )
    y += 54f

    if (!receipt.note.isNullOrBlank()) {
        y += drawRtlLayout(canvas, "إضافات وملاحظات الطلب: ${receipt.note}", bodyBoldPaint, contentWidth, padX, y, Layout.Alignment.ALIGN_NORMAL)
        y += 10f
    }

    val footerY = y.coerceAtMost((pageHeight - 34).toFloat())
    drawRtlLayout(canvas, "شكراً لتعاملكم معنا • ${receipt.storeName}", subPaint, contentWidth, padX, footerY, Layout.Alignment.ALIGN_CENTER)
}

private fun drawSalesReportCanvas(
    context: Context,
    canvas: Canvas,
    pageWidth: Int,
    storeName: String,
    reportTitle: String,
    sales: List<Sale>,
    currency: CurrencyConfig
) {
    canvas.drawColor(Color.WHITE)
    val cairoTypeface = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
        ?: Typeface.DEFAULT
    val boldTypeface = Typeface.create(cairoTypeface, Typeface.BOLD)

    val padX = 28f
    val contentWidth = (pageWidth - padX * 2f).toInt().coerceAtLeast(240)
    var y = 30f

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 18f
        typeface = boldTypeface
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 11.5f
        typeface = cairoTypeface
    }
    val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 11.5f
        typeface = boldTypeface
    }

    y += drawRtlLayout(canvas, "$reportTitle - $storeName", titlePaint, contentWidth, padX, y, Layout.Alignment.ALIGN_CENTER)
    y += 6f
    val totalRevenue = sales.sumOf { it.totalAmount }
    val totalProfit = sales.sumOf { it.estimatedProfit }
    y += drawRtlPair(canvas, "عدد الفواتير: ${sales.size}", "الإجمالي: ${formatCurrency(totalRevenue, currency)}", bodyBoldPaint, bodyBoldPaint, padX, pageWidth - padX, y)
    if (totalProfit > 0.0) {
        y += 4f
        y += drawRtlPair(canvas, "صافي الربح التقديري", formatCurrency(totalProfit, currency), subPaint, bodyBoldPaint, padX, pageWidth - padX, y)
    }
    y += 12f

    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 1f
    }
    canvas.drawLine(padX, y, pageWidth - padX, y, linePaint)
    y += 10f

    sales.take(28).forEach { sale ->
        val leftText = formatCurrency(sale.totalAmount, sale.resolvedCurrency())
        val rightText = "${sale.invoiceNumber} • ${formatTimestampArabic(sale.createdAtMillis)} (${sale.resolvedPaymentMethod().arabicLabel})"
        y += drawRtlPair(canvas, rightText, leftText, subPaint, bodyBoldPaint, padX, pageWidth - padX, y)
        y += 8f
    }
}

private fun drawRtlLayout(
    canvas: Canvas,
    text: String,
    paint: TextPaint,
    width: Int,
    leftX: Float,
    topY: Float,
    alignment: Layout.Alignment
): Float {
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(alignment)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .setIncludePad(false)
        .build()
    canvas.save()
    canvas.translate(leftX, topY)
    layout.draw(canvas)
    canvas.restore()
    return layout.height.toFloat()
}

private fun drawRtlPair(
    canvas: Canvas,
    rightLabel: String,
    leftValue: String,
    rightPaint: TextPaint,
    leftPaint: TextPaint,
    leftX: Float,
    rightX: Float,
    topY: Float
): Float {
    val totalW = (rightX - leftX).toInt().coerceAtLeast(100)
    val leftColW = (totalW * 0.36f).toInt().coerceAtLeast(60)
    val rightColW = (totalW - leftColW - 8).coerceAtLeast(60)

    val rightLayout = StaticLayout.Builder.obtain(rightLabel, 0, rightLabel.length, rightPaint, rightColW)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .setIncludePad(false)
        .build()
    val leftLayout = StaticLayout.Builder.obtain(leftValue, 0, leftValue.length, leftPaint, leftColW)
        .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
        .setTextDirection(TextDirectionHeuristics.LTR)
        .setIncludePad(false)
        .build()

    canvas.save()
    canvas.translate(rightX - rightColW, topY)
    rightLayout.draw(canvas)
    canvas.restore()

    canvas.save()
    canvas.translate(leftX, topY)
    leftLayout.draw(canvas)
    canvas.restore()

    return maxOf(rightLayout.height, leftLayout.height).toFloat()
}
