package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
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
import com.example.data.local.ImageStorageHelper
import com.example.data.model.CheckoutReceipt
import com.example.data.model.CurrencyConfig
import com.example.data.model.OrderType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ReceiptTemplate
import com.example.data.model.Sale
import com.example.data.model.SaleItem
import com.example.data.model.StoreSettings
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
    val storeSubtitleOrAddress: String = "",
    val storeLogoPath: String? = null,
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

fun CheckoutReceipt.toPrintable(settings: StoreSettings): PrintableReceipt = PrintableReceipt(
    storeName = settings.storeName,
    storeSubtitleOrAddress = settings.storeSubtitleOrAddress,
    storeLogoPath = settings.storeLogoPath,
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

fun CheckoutReceipt.toPrintable(storeName: String): PrintableReceipt =
    toPrintable(StoreSettings(storeName = storeName))

fun Sale.toPrintable(settings: StoreSettings, saleItems: List<SaleItem>): PrintableReceipt = PrintableReceipt(
    storeName = settings.storeName,
    storeSubtitleOrAddress = settings.storeSubtitleOrAddress,
    storeLogoPath = settings.storeLogoPath,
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

fun Sale.toPrintable(storeName: String, saleItems: List<SaleItem>): PrintableReceipt =
    toPrintable(StoreSettings(storeName = storeName), saleItems)

fun buildPrintableReceiptShareText(receipt: PrintableReceipt, settings: StoreSettings = StoreSettings()): String = buildString {
    appendLine("${receipt.storeName} • إيصال طلب")
    if (receipt.storeSubtitleOrAddress.isNotBlank()) {
        appendLine(receipt.storeSubtitleOrAddress)
    }
    if (settings.showOrderNumberOnReceipt) {
        appendLine("رقم الطلب: ${receipt.orderNumber} (${receipt.orderType.arabicLabel})")
    }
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
    appendLine(settings.receiptFooterText.ifBlank { "شكراً لزيارتكم!" })
}

fun printReceiptOnDevice(
    context: Context,
    receipt: PrintableReceipt,
    settings: StoreSettings = StoreSettings()
) {
    val printManager = context.getSystemService(PrintManager::class.java)
    if (printManager == null) {
        Toast.makeText(context, "خدمة الطباعة غير متوفرة على هذا الجهاز", Toast.LENGTH_SHORT).show()
        return
    }
    val jobName = "Order_${receipt.invoiceNumber}"
    val adapter = ReceiptPrintDocumentAdapter(context.applicationContext, receipt, settings)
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
    val jobName = "SalesReport_${System.currentTimeMillis()}"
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

fun shareReceiptPdf(
    context: Context,
    receipt: PrintableReceipt,
    settings: StoreSettings = StoreSettings()
) {
    try {
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeName = receipt.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val pdfFile = File(receiptsDir, "Invoice_$safeName.pdf")

        val pageWidth = 420
        val addOnCount = receipt.items.count { !it.addOns.isNullOrBlank() }
        val extraNoteSpace = if (!receipt.note.isNullOrBlank()) 46 else 0
        val logoSpace = if (settings.showLogoOnReceipt && !receipt.storeLogoPath.isNullOrBlank()) 64 else 0
        val barcodeSpace = if (settings.showBarcodeOnReceipt) 44 else 0
        val estimatedHeight = (540 + receipt.items.size * 42 + addOnCount * 24 + extraNoteSpace + logoSpace + barcodeSpace)
            .coerceAtLeast(640)

        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
            val page = document.startPage(pageInfo)
            drawReceiptCanvas(context, page.canvas, pageWidth, estimatedHeight, receipt, settings)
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
            putExtra(Intent.EXTRA_TEXT, "مرفق فاتورة الطلب رقم ${receipt.orderNumber} من ${receipt.storeName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الفاتورة (PDF)"))
    } catch (_: Exception) {
        shareArabicText(
            context = context,
            subject = "فاتورة ${receipt.invoiceNumber}",
            text = buildPrintableReceiptShareText(receipt, settings)
        )
    }
}

private class ReceiptPrintDocumentAdapter(
    private val context: Context,
    private val receipt: PrintableReceipt,
    private val settings: StoreSettings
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

        val info = PrintDocumentInfo.Builder("Order_${receipt.invoiceNumber}.pdf")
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
                receipt = receipt,
                settings = settings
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

        val info = PrintDocumentInfo.Builder("SalesReport.pdf")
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

private data class CanvasTemplatePalette(
    val accent: Int,
    val headerBg: Int,
    val headerText: Int,
    val bannerBg: Int,
    val bannerText: Int,
    val metaBg: Int,
    val totalBg: Int,
    val totalText: Int,
    val addOnColor: Int,
    val hasOuterFrame: Boolean = false,
    val isDarkHeaderBlock: Boolean = false,
    val isThermalMono: Boolean = false,
    val isGridBoxed: Boolean = false,
    val isCompact: Boolean = false
)

private fun paletteForTemplate(template: ReceiptTemplate): CanvasTemplatePalette = when (template) {
    ReceiptTemplate.RESTAURANT_TICKET -> CanvasTemplatePalette(
        accent = Color.parseColor("#1D4ED8"),
        headerBg = Color.parseColor("#FFFFFF"),
        headerText = Color.parseColor("#0F172A"),
        bannerBg = Color.parseColor("#0F172A"),
        bannerText = Color.WHITE,
        metaBg = Color.parseColor("#F1F5F9"),
        totalBg = Color.parseColor("#DBEAFE"),
        totalText = Color.parseColor("#1D4ED8"),
        addOnColor = Color.parseColor("#0F766E")
    )
    ReceiptTemplate.CLASSIC_THERMAL -> CanvasTemplatePalette(
        accent = Color.BLACK,
        headerBg = Color.WHITE,
        headerText = Color.BLACK,
        bannerBg = Color.WHITE,
        bannerText = Color.BLACK,
        metaBg = Color.WHITE,
        totalBg = Color.parseColor("#F3F4F6"),
        totalText = Color.BLACK,
        addOnColor = Color.BLACK,
        isThermalMono = true
    )
    ReceiptTemplate.MODERN_GRADIENT -> CanvasTemplatePalette(
        accent = Color.parseColor("#1D4ED8"),
        headerBg = Color.parseColor("#EFF6FF"),
        headerText = Color.parseColor("#1E3A8A"),
        bannerBg = Color.parseColor("#1D4ED8"),
        bannerText = Color.WHITE,
        metaBg = Color.parseColor("#EFF6FF"),
        totalBg = Color.parseColor("#DBEAFE"),
        totalText = Color.parseColor("#1E40AF"),
        addOnColor = Color.parseColor("#0369A1")
    )
    ReceiptTemplate.LUXURY_DARK -> CanvasTemplatePalette(
        accent = Color.parseColor("#D97706"),
        headerBg = Color.parseColor("#111827"),
        headerText = Color.parseColor("#FBBF24"),
        bannerBg = Color.parseColor("#1F2937"),
        bannerText = Color.parseColor("#FDE68A"),
        metaBg = Color.parseColor("#FFFBEB"),
        totalBg = Color.parseColor("#111827"),
        totalText = Color.parseColor("#FBBF24"),
        addOnColor = Color.parseColor("#B45309"),
        isDarkHeaderBlock = true,
        hasOuterFrame = true
    )
    ReceiptTemplate.MINIMAL_COMPACT -> CanvasTemplatePalette(
        accent = Color.parseColor("#334155"),
        headerBg = Color.WHITE,
        headerText = Color.parseColor("#0F172A"),
        bannerBg = Color.parseColor("#F8FAFC"),
        bannerText = Color.parseColor("#0F172A"),
        metaBg = Color.WHITE,
        totalBg = Color.parseColor("#F1F5F9"),
        totalText = Color.parseColor("#0F172A"),
        addOnColor = Color.parseColor("#475569"),
        isCompact = true
    )
    ReceiptTemplate.BUSINESS_GRID -> CanvasTemplatePalette(
        accent = Color.parseColor("#0369A1"),
        headerBg = Color.parseColor("#0369A1"),
        headerText = Color.WHITE,
        bannerBg = Color.parseColor("#E0F2FE"),
        bannerText = Color.parseColor("#0C4A6E"),
        metaBg = Color.parseColor("#F8FAFC"),
        totalBg = Color.parseColor("#E0F2FE"),
        totalText = Color.parseColor("#0369A1"),
        addOnColor = Color.parseColor("#0369A1"),
        isDarkHeaderBlock = true,
        isGridBoxed = true
    )
    ReceiptTemplate.FRESH_EMERALD -> CanvasTemplatePalette(
        accent = Color.parseColor("#0F766E"),
        headerBg = Color.parseColor("#ECFDF5"),
        headerText = Color.parseColor("#065F46"),
        bannerBg = Color.parseColor("#0F766E"),
        bannerText = Color.WHITE,
        metaBg = Color.parseColor("#F0FDFA"),
        totalBg = Color.parseColor("#CCFBF1"),
        totalText = Color.parseColor("#0F766E"),
        addOnColor = Color.parseColor("#047857")
    )
    ReceiptTemplate.ROYAL_FRAME -> CanvasTemplatePalette(
        accent = Color.parseColor("#6D28D9"),
        headerBg = Color.parseColor("#F5F3FF"),
        headerText = Color.parseColor("#4C1D95"),
        bannerBg = Color.parseColor("#6D28D9"),
        bannerText = Color.WHITE,
        metaBg = Color.parseColor("#F5F3FF"),
        totalBg = Color.parseColor("#EDE9FE"),
        totalText = Color.parseColor("#5B21B6"),
        addOnColor = Color.parseColor("#6D28D9"),
        hasOuterFrame = true
    )
}

private fun drawReceiptCanvas(
    context: Context,
    canvas: Canvas,
    pageWidth: Int,
    pageHeight: Int,
    receipt: PrintableReceipt,
    settings: StoreSettings
) {
    val template = settings.receiptTemplate
    val palette = paletteForTemplate(template)
    canvas.drawColor(Color.WHITE)

    val cairoTypeface = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
        ?: Typeface.DEFAULT
    val boldTypeface = Typeface.create(cairoTypeface, Typeface.BOLD)

    val padX = if (palette.isCompact) 16f else 24f
    val contentWidth = (pageWidth - padX * 2f).toInt().coerceAtLeast(220)
    var y = if (palette.isCompact) 14f else 22f

    // Optional outer frame for Luxury Dark & Royal Frame
    if (palette.hasOuterFrame) {
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(
            RectF(10f, 10f, pageWidth - 10f, pageHeight - 10f),
            12f,
            12f,
            framePaint
        )
    } else if (template == ReceiptTemplate.MODERN_GRADIENT) {
        val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, pageWidth.toFloat(), 0f,
                intArrayOf(
                    Color.parseColor("#0F172A"),
                    Color.parseColor("#1D4ED8"),
                    Color.parseColor("#0EA5E9")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 8f, gradPaint)
    }

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.isDarkHeaderBlock) palette.headerText else palette.headerText
        textSize = if (palette.isCompact) 16f else 19f
        typeface = boldTypeface
    }
    val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.isDarkHeaderBlock) Color.parseColor("#E2E8F0") else Color.parseColor("#475569")
        textSize = 10.5f
        typeface = cairoTypeface
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.isThermalMono) Color.BLACK else Color.parseColor("#475569")
        textSize = if (palette.isCompact) 10.5f else 11.5f
        typeface = cairoTypeface
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.isThermalMono) Color.BLACK else Color.parseColor("#0F172A")
        textSize = if (palette.isCompact) 10.5f else 11.5f
        typeface = cairoTypeface
    }
    val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.isThermalMono) Color.BLACK else Color.parseColor("#0F172A")
        textSize = if (palette.isCompact) 11f else 12f
        typeface = boldTypeface
    }
    val totalValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.totalText
        textSize = 15.5f
        typeface = boldTypeface
    }

    // Custom Restaurant Logo ONLY (ProSales brand logo explicitly excluded)
    val customLogoBmp = if (settings.showLogoOnReceipt) {
        ImageStorageHelper.decodeLogoBitmap(receipt.storeLogoPath, 140)
    } else {
        null
    }

    if (palette.isDarkHeaderBlock) {
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.headerBg }
        val estimatedHeaderH = (if (customLogoBmp != null) 70f else 0f) +
            (if (receipt.storeSubtitleOrAddress.isNotBlank()) 64f else 46f)
        val headerRect = RectF(padX, y, pageWidth - padX, y + estimatedHeaderH)
        canvas.drawRoundRect(headerRect, 10f, 10f, headerBgPaint)
        var innerY = y + 10f
        if (customLogoBmp != null) {
            val size = 48
            val scaled = Bitmap.createScaledBitmap(customLogoBmp, size, size, true)
            canvas.drawBitmap(scaled, (pageWidth - size) / 2f, innerY, null)
            innerY += size + 6f
        }
        innerY += drawRtlLayout(canvas, receipt.storeName, titlePaint, contentWidth - 16, padX + 8f, innerY, Layout.Alignment.ALIGN_CENTER)
        if (receipt.storeSubtitleOrAddress.isNotBlank()) {
            innerY += 3f
            drawRtlLayout(canvas, receipt.storeSubtitleOrAddress, subHeaderPaint, contentWidth - 16, padX + 8f, innerY, Layout.Alignment.ALIGN_CENTER)
        }
        y += estimatedHeaderH + 10f
    } else {
        if (customLogoBmp != null) {
            val logoSize = if (palette.isCompact) 40 else 52
            val scaled = Bitmap.createScaledBitmap(customLogoBmp, logoSize, logoSize, true)
            canvas.drawBitmap(scaled, (pageWidth - logoSize) / 2f, y, null)
            y += logoSize + 8f
        }
        y += drawRtlLayout(canvas, receipt.storeName, titlePaint, contentWidth, padX, y, Layout.Alignment.ALIGN_CENTER)
        if (receipt.storeSubtitleOrAddress.isNotBlank()) {
            y += 2f
            y += drawRtlLayout(canvas, receipt.storeSubtitleOrAddress, subPaint, contentWidth, padX, y, Layout.Alignment.ALIGN_CENTER)
        }
        y += 3f
        y += drawRtlLayout(canvas, "إيصال طلب ومبيعات", subPaint, contentWidth, padX, y, Layout.Alignment.ALIGN_CENTER)
        y += if (palette.isCompact) 6f else 10f
    }

    // Order Number Banner
    if (settings.showOrderNumberOnReceipt) {
        val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.bannerBg }
        val bannerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val orderNumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.bannerText
            textSize = 19f
            typeface = boldTypeface
        }
        val orderTypePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.bannerText
            textSize = 11.5f
            typeface = boldTypeface
        }
        val bannerH = if (!receipt.customerName.isNullOrBlank()) 54f else 40f
        val bannerRect = RectF(padX, y, pageWidth - padX, y + bannerH)
        canvas.drawRoundRect(bannerRect, 8f, 8f, bannerBgPaint)
        if (palette.isThermalMono || template == ReceiptTemplate.MINIMAL_COMPACT) {
            canvas.drawRoundRect(bannerRect, 8f, 8f, bannerStrokePaint)
        }
        drawRtlPair(
            canvas = canvas,
            rightLabel = "طلب ${receipt.orderNumber}",
            leftValue = receipt.orderType.arabicLabel,
            rightPaint = orderNumPaint,
            leftPaint = orderTypePaint,
            leftX = padX + 12f,
            rightX = pageWidth - padX - 12f,
            topY = y + 8f
        )
        if (!receipt.customerName.isNullOrBlank()) {
            drawRtlLayout(
                canvas = canvas,
                text = "العميل / الطاولة: ${receipt.customerName}",
                paint = orderTypePaint,
                width = contentWidth - 24,
                leftX = padX + 12f,
                topY = y + 34f,
                alignment = Layout.Alignment.ALIGN_NORMAL
            )
        }
        y += bannerH + 8f
    }

    // Metadata block
    val metaBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.metaBg }
    val metaRect = RectF(padX, y, pageWidth - padX, y + 58f)
    canvas.drawRoundRect(metaRect, 8f, 8f, metaBoxPaint)
    if (palette.isThermalMono || palette.isGridBoxed) {
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isThermalMono) Color.BLACK else Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(metaRect, 8f, 8f, borderP)
    }

    var metaY = y + 8f
    metaY += drawRtlPair(canvas, "رقم الفاتورة", receipt.invoiceNumber, subPaint, bodyBoldPaint, padX + 10f, pageWidth - padX - 10f, metaY)
    metaY += 3f
    metaY += drawRtlPair(canvas, "التاريخ", formatTimestampArabic(receipt.timestampMillis), subPaint, bodyPaint, padX + 10f, pageWidth - padX - 10f, metaY)
    drawRtlPair(canvas, "طريقة الدفع", receipt.paymentMethod.arabicLabel, subPaint, bodyBoldPaint, padX + 10f, pageWidth - padX - 10f, metaY + 3f)
    y += 66f

    // Divider
    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.isThermalMono) Color.BLACK else palette.accent
        alpha = if (palette.isThermalMono) 255 else 110
        strokeWidth = if (palette.isThermalMono) 1.5f else 1.2f
        pathEffect = DashPathEffect(floatArrayOf(7f, 5f), 0f)
    }
    canvas.drawLine(padX, y, pageWidth - padX, y, dashPaint)
    y += 10f

    // Table Header
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (palette.isThermalMono) Color.BLACK else Color.parseColor("#CBD5E1")
        strokeWidth = 1f
    }
    y += drawRtlPair(canvas, "الصنف والكمية", "الإجمالي", bodyBoldPaint, bodyBoldPaint, padX, pageWidth - padX, y)
    y += 4f
    canvas.drawLine(padX, y, pageWidth - padX, y, linePaint)
    y += 8f

    val addOnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.addOnColor
        textSize = 10f
        typeface = boldTypeface
    }

    receipt.items.forEachIndexed { idx, item ->
        val label = "${item.name} (${item.quantity} × ${formatCurrency(item.unitPrice, receipt.currency)})"
        val value = formatCurrency(item.lineTotal, receipt.currency)
        y += drawRtlPair(canvas, label, value, bodyBoldPaint, bodyBoldPaint, padX, pageWidth - padX, y)
        if (!item.addOns.isNullOrBlank()) {
            y += 2f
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
        y += if (palette.isCompact) 5f else 8f
        if (palette.isGridBoxed && idx < receipt.items.lastIndex) {
            canvas.drawLine(padX, y - 3f, pageWidth - padX, y - 3f, linePaint)
        }
    }

    y += 4f
    canvas.drawLine(padX, y, pageWidth - padX, y, dashPaint)
    y += 10f

    if (receipt.discountAmount > 0.0 || receipt.taxAmount > 0.0) {
        y += drawRtlPair(canvas, "المجموع الفرعي", formatCurrency(receipt.subtotalAmount, receipt.currency), subPaint, bodyPaint, padX, pageWidth - padX, y)
        y += 3f
    }
    if (receipt.discountAmount > 0.0) {
        y += drawRtlPair(canvas, "الخصم", "-${formatCurrency(receipt.discountAmount, receipt.currency)}", subPaint, bodyPaint, padX, pageWidth - padX, y)
        y += 3f
    }
    if (receipt.taxAmount > 0.0) {
        y += drawRtlPair(canvas, "الضريبة", formatCurrency(receipt.taxAmount, receipt.currency), subPaint, bodyPaint, padX, pageWidth - padX, y)
        y += 5f
    }

    // Total Highlight Box
    val totalBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.totalBg }
    val totalLabelColor = if (template == ReceiptTemplate.LUXURY_DARK) Color.WHITE else bodyBoldPaint.color
    val totalRightPaint = TextPaint(bodyBoldPaint).apply { color = totalLabelColor }
    val totalRect = RectF(padX, y, pageWidth - padX, y + 38f)
    canvas.drawRoundRect(totalRect, 8f, 8f, totalBoxPaint)
    drawRtlPair(
        canvas = canvas,
        rightLabel = "الإجمالي (${receipt.totalUnits} وحدة)",
        leftValue = formatCurrency(receipt.totalAmount, receipt.currency),
        rightPaint = totalRightPaint,
        leftPaint = totalValuePaint,
        leftX = padX + 10f,
        rightX = pageWidth - padX - 10f,
        topY = y + 9f
    )
    y += 48f

    if (!receipt.note.isNullOrBlank()) {
        y += drawRtlLayout(canvas, "إضافات وملاحظات: ${receipt.note}", bodyBoldPaint, contentWidth, padX, y, Layout.Alignment.ALIGN_NORMAL)
        y += 8f
    }

    // Barcode on printed/PDF receipt if enabled
    if (settings.showBarcodeOnReceipt && y + 48f < pageHeight) {
        val barcodeW = (contentWidth * 0.65f).coerceAtLeast(140f)
        val barcodeLeft = (pageWidth - barcodeW) / 2f
        val barCount = 34
        val slot = barcodeW / barCount
        val seed = receipt.invoiceNumber.hashCode()
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        for (i in 0 until barCount) {
            val bit = ((seed shr (i % 16)) xor (i * 7)) and 3
            val w = when (bit) {
                0 -> slot * 0.35f
                1 -> slot * 0.65f
                2 -> slot * 0.50f
                else -> slot * 0.80f
            }
            if (i % 5 != 3 || i == 0 || i == barCount - 1) {
                canvas.drawRect(barcodeLeft + i * slot, y, barcodeLeft + i * slot + w, y + 26f, barPaint)
            }
        }
        y += 32f
    }

    val footerText = settings.receiptFooterText.ifBlank { "شكراً لزيارتكم • ${receipt.storeName}" }
    val footerY = y.coerceAtMost((pageHeight - 30).toFloat())
    drawRtlLayout(canvas, footerText, subPaint, contentWidth, padX, footerY, Layout.Alignment.ALIGN_CENTER)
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
