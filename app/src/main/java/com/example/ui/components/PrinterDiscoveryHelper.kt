package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.os.Build
import android.print.PrintManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.PrintDisabled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.CurrencyConfig
import com.example.data.model.OrderType
import com.example.data.model.PaymentMethod
import com.example.data.model.StoreSettings
import com.example.ui.theme.LocalProSalesColors

data class DetectedPrinterInfo(
    val name: String,
    val channelLabel: String
)

data class PrinterDiscoverySnapshot(
    val printManagerAvailable: Boolean = false,
    val printServices: List<DetectedPrinterInfo> = emptyList(),
    val usbPrinters: List<DetectedPrinterInfo> = emptyList(),
    val bluetoothPrinters: List<DetectedPrinterInfo> = emptyList(),
    val bluetoothEnabled: Boolean = false,
    val bluetoothPermissionGranted: Boolean = false
) {
    val totalDetectedCount: Int
        get() = printServices.size + usbPrinters.size + bluetoothPrinters.size

    val summaryLabel: String
        get() = when {
            usbPrinters.isNotEmpty() || bluetoothPrinters.isNotEmpty() -> {
                val hardware = usbPrinters + bluetoothPrinters
                "طابعة جاهزة: ${hardware.first().name}"
            }
            printServices.isNotEmpty() -> {
                "تم كشف ${printServices.size} خدمة طباعة (${printServices.first().name})"
            }
            printManagerAvailable -> "خدمة طباعة النظام جاهزة (اضغط للفحص)"
            else -> "لا توجد طابعات مكتشفة حالياً"
        }
}

@SuppressLint("MissingPermission")
fun discoverDevicePrinters(context: Context): PrinterDiscoverySnapshot {
    val printManagerAvailable = runCatching {
        context.getSystemService(PrintManager::class.java) != null
    }.getOrDefault(false)

    val pm = context.packageManager
    val printServices = runCatching {
        val intent = Intent("android.printservice.PrintService")
        pm.queryIntentServices(intent, PackageManager.GET_META_DATA).mapNotNull { info ->
            val label = info.loadLabel(pm).toString().trim()
            if (label.isEmpty()) null
            else DetectedPrinterInfo(
                name = label,
                channelLabel = "خدمة طباعة النظام / واي فاي"
            )
        }.distinctBy { it.name }
    }.getOrDefault(emptyList())

    val usbPrinters = runCatching {
        val usbManager = context.getSystemService(UsbManager::class.java) ?: return@runCatching emptyList()
        usbManager.deviceList.values.filter { device ->
            if (device.deviceClass == UsbConstants.USB_CLASS_PRINTER) {
                true
            } else {
                (0 until device.interfaceCount).any { idx ->
                    device.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_PRINTER
                }
            }
        }.map { device ->
            val label = listOfNotNull(device.manufacturerName, device.productName)
                .joinToString(" ")
                .trim()
                .ifEmpty { "طابعة متصلة (${device.deviceName})" }
            DetectedPrinterInfo(name = label, channelLabel = "طابعة USB سلكية")
        }
    }.getOrDefault(emptyList())

    val hasBtPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    var btEnabled = false
    val btPrinters = if (hasBtPermission) {
        runCatching {
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            btEnabled = adapter?.isEnabled == true
            adapter?.bondedDevices.orEmpty().filter { device ->
                val isImagingClass = device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.IMAGING
                val nameLower = (device.name ?: "").lowercase()
                val looksLikePrinter = nameLower.contains("print") ||
                    nameLower.contains("pos") ||
                    nameLower.contains("thermal") ||
                    nameLower.contains("epson") ||
                    nameLower.contains("bixolon") ||
                    nameLower.contains("sunmi") ||
                    nameLower.contains("xprinter") ||
                    nameLower.contains("rongta") ||
                    nameLower.contains("star") ||
                    nameLower.contains("gprinter") ||
                    nameLower.contains("tsc") ||
                    nameLower.contains("mpt") ||
                    nameLower.contains("mtp") ||
                    nameLower.contains("zj-") ||
                    nameLower.contains("rp") ||
                    nameLower.contains("طابعة")
                isImagingClass || looksLikePrinter
            }.map { device ->
                DetectedPrinterInfo(
                    name = device.name ?: device.address,
                    channelLabel = "طابعة بلوتوث مقترنة"
                )
            }
        }.getOrDefault(emptyList())
    } else {
        emptyList()
    }

    return PrinterDiscoverySnapshot(
        printManagerAvailable = printManagerAvailable,
        printServices = printServices,
        usbPrinters = usbPrinters,
        bluetoothPrinters = btPrinters,
        bluetoothEnabled = btEnabled,
        bluetoothPermissionGranted = hasBtPermission
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterStatusPreCheckBar(
    storeSettings: StoreSettings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalProSalesColors.current
    var snapshot by remember { mutableStateOf(discoverDevicePrinters(context)) }
    var showDetailsSheet by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        snapshot = discoverDevicePrinters(context)
    }

    LaunchedEffect(Unit) {
        snapshot = discoverDevicePrinters(context)
    }

    val isReady = snapshot.totalDetectedCount > 0 || snapshot.printManagerAvailable
    val bgColor = if (isReady) semantic.successContainer.copy(alpha = 0.72f) else semantic.warningContainer
    val fgColor = if (isReady) semantic.success else semantic.warning

    Surface(
        color = bgColor,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                snapshot = discoverDevicePrinters(context)
                showDetailsSheet = true
            }
            .testTag("printer_precheck_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Rounded.Print else Icons.Rounded.PrintDisabled,
                    contentDescription = "حالة الطابعة",
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.summaryLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "اضغط لعرض الطابعات المكتشفة أو اختبار الطباعة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = { snapshot = discoverDevicePrinters(context) },
                modifier = Modifier.testTag("rescan_printers_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "إعادة فحص الطابعات",
                    tint = fgColor
                )
            }
        }
    }

    if (showDetailsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            sheetState = sheetState
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "كشف الطابعات",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الطابعات المكتشفة على الجهاز",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = { snapshot = discoverDevicePrinters(context) }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث البحث"
                        )
                    }
                }

                // USB Printers
                PrinterSectionBlock(
                    title = "طابعات الكاشير عبر الكابل",
                    icon = Icons.Rounded.Usb,
                    items = snapshot.usbPrinters,
                    emptyText = "لم يتم توصيل طابعة كابل حالياً"
                )

                // Bluetooth Printers
                if (!snapshot.bluetoothPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "فحص طابعات البلوتوث الحرارية",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "اسمح للتطبيق بقراءة الأجهزة المقترنة لاكتشاف طابعة البلوتوث تلقائياً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                }
                            ) {
                                Text("سماح")
                            }
                        }
                    }
                } else {
                    PrinterSectionBlock(
                        title = "طابعات البلوتوث المقترنة",
                        icon = Icons.Rounded.Bluetooth,
                        items = snapshot.bluetoothPrinters,
                        emptyText = if (snapshot.bluetoothEnabled) {
                            "لا توجد طابعة بلوتوث مقترنة باسم طابعة حالياً"
                        } else {
                            "البلوتوث متوقف أو لا توجد طابعة مقترنة"
                        }
                    )
                }

                // System Print Services
                PrinterSectionBlock(
                    title = "خدمات الطباعة المثبتة بالنظام",
                    icon = Icons.Rounded.CheckCircle,
                    items = snapshot.printServices,
                    emptyText = if (snapshot.printManagerAvailable) {
                        "خدمة طباعة أندرويد المدمجة جاهزة"
                    } else {
                        "خدمة الطباعة غير مدعومة"
                    }
                )

                HorizontalDivider()

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_PRINT_SETTINGS))
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "إعدادات الطباعة",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إعدادات الطباعة")
                    }
                    Button(
                        onClick = {
                            val sample = PrintableReceipt(
                                storeName = storeSettings.storeName,
                                storeSubtitleOrAddress = storeSettings.storeSubtitleOrAddress,
                                storeLogoPath = storeSettings.storeLogoPath,
                                invoiceNumber = "TEST-001",
                                orderNumber = "#100",
                                orderType = OrderType.TAKEAWAY,
                                customerName = "اختبار الطابعة",
                                timestampMillis = System.currentTimeMillis(),
                                paymentMethod = PaymentMethod.CASH,
                                currency = CurrencyConfig.JOD,
                                items = listOf(
                                    PrintableReceiptItem(
                                        name = "صنف تجريبي لاختبار الطباعة",
                                        unitPrice = 2.50,
                                        quantity = 1L,
                                        lineTotal = 2.50,
                                        addOns = "اختبار الخط العربي والإضافات"
                                    )
                                ),
                                subtotalAmount = 2.50,
                                discountAmount = 0.0,
                                taxAmount = 0.0,
                                totalAmount = 2.50,
                                totalUnits = 1L,
                                note = "تجربة جاهزية الطابعة قبل البيع"
                            )
                            printReceiptOnDevice(context, sample, storeSettings)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("printer_test_print_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "طباعة تجريبية",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختبار الطباعة")
                    }
                }

                TextButton(
                    onClick = { showDetailsSheet = false },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("إغلاق")
                }
            }
        }
    }
}

@Composable
private fun PrinterSectionBlock(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    items: List<DetectedPrinterInfo>,
    emptyText: String
) {
    val semantic = LocalProSalesColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (items.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEach { printer ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = printer.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = semantic.successContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = printer.channelLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.success,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
