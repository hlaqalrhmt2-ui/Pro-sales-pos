package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ImageStorageHelper
import com.example.data.model.ReceiptTemplate
import com.example.data.model.StoreSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDesignModalSheet(
    currentSettings: StoreSettings,
    onSave: (
        storeName: String,
        subtitleOrAddress: String,
        storeLogoPath: String?,
        template: ReceiptTemplate,
        showLogo: Boolean,
        showOrderNumber: Boolean,
        showBarcode: Boolean,
        footerText: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var storeName by remember(currentSettings) { mutableStateOf(currentSettings.storeName) }
    var subtitleOrAddress by remember(currentSettings) { mutableStateOf(currentSettings.storeSubtitleOrAddress) }
    var logoPath by remember(currentSettings) { mutableStateOf(currentSettings.storeLogoPath) }
    var selectedTemplate by remember(currentSettings) { mutableStateOf(currentSettings.receiptTemplate) }
    var showLogo by remember(currentSettings) { mutableStateOf(currentSettings.showLogoOnReceipt) }
    var showOrderNumber by remember(currentSettings) { mutableStateOf(currentSettings.showOrderNumberOnReceipt) }
    var showBarcode by remember(currentSettings) { mutableStateOf(currentSettings.showBarcodeOnReceipt) }
    var footerText by remember(currentSettings) { mutableStateOf(currentSettings.receiptFooterText) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = ImageStorageHelper.savePickedImage(
                context = context,
                sourceUri = uri,
                subfolder = "logos",
                maxDimensionPx = 512
            )
            if (savedPath != null) {
                logoPath = savedPath
                showLogo = true
            }
        }
    }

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
                .padding(horizontal = 20.dp, vertical = 10.dp)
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
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "استوديو تصميم الفاتورة",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تصميم الفاتورة وشعار المطعم",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("إغلاق")
                }
            }

            // Custom Restaurant Logo Picker
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    RestaurantLogoThumbnail(
                        logoPath = logoPath,
                        contentDescription = "شعار المطعم في الفاتورة",
                        size = 64.dp,
                        cornerRadius = 14.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "شعار المطعم / المتجر",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يظهر هذا الشعار عند الطباعة بدلاً من أي شعار افتراضي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    logoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("pick_restaurant_logo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = "اختيار شعار المطعم",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (logoPath == null) "اختيار شعار" else "تغيير الشعار")
                            }
                            if (logoPath != null) {
                                OutlinedButton(
                                    onClick = { logoPath = null },
                                    modifier = Modifier.testTag("remove_restaurant_logo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "إزالة الشعار",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = storeName,
                onValueChange = { if (it.length <= 50) storeName = it },
                label = { Text("اسم المطعم أو المتجر على الفاتورة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("receipt_store_name_input")
            )

            OutlinedTextField(
                value = subtitleOrAddress,
                onValueChange = { if (it.length <= 80) subtitleOrAddress = it },
                label = { Text("العنوان أو رقم الهاتف (اختياري)") },
                placeholder = { Text("أدخل العنوان أو رقم الهاتف") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = footerText,
                onValueChange = { if (it.length <= 100) footerText = it },
                label = { Text("عبارة التذييل أسفل الفاتورة") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            Text(
                text = "اختر قالب الفاتورة (${ReceiptTemplate.entries.size} قوالب جاهزة)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReceiptTemplate.entries.forEach { template ->
                    val isSelected = selectedTemplate == template
                    val accentColor = remember(template.accentHex) {
                        Color(android.graphics.Color.parseColor(template.accentHex))
                    }
                    Surface(
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTemplate = template }
                            .testTag("template_option_${template.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 14.dp, height = 38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accentColor)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = template.arabicName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = template.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "محدد",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "خيارات محتوى الفاتورة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            DesignToggleRow(
                label = "إظهار شعار المطعم في الفاتورة",
                checked = showLogo,
                onCheckedChange = { showLogo = it }
            )
            DesignToggleRow(
                label = "إظهار رقم الطلب التسلسلي بارزاً",
                checked = showOrderNumber,
                onCheckedChange = { showOrderNumber = it }
            )
            DesignToggleRow(
                label = "إظهار الباركود أسفل الفاتورة",
                checked = showBarcode,
                onCheckedChange = { showBarcode = it }
            )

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
                        onSave(
                            storeName.trim(),
                            subtitleOrAddress.trim(),
                            logoPath,
                            selectedTemplate,
                            showLogo,
                            showOrderNumber,
                            showBarcode,
                            footerText.trim().ifEmpty { "شكراً لزيارتكم • نتشرف بخدمتكم" }
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("save_receipt_design_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "حفظ التصميم",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ التصميم")
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun DesignToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
