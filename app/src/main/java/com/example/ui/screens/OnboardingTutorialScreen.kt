package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ImageStorageHelper
import com.example.data.model.AppThemeMode
import com.example.data.model.CurrencyConfig
import com.example.data.model.StoreSettings
import com.example.ui.components.GeminiBrandLogo
import com.example.ui.components.RestaurantLogoThumbnail
import com.example.ui.components.parseDecimalInput
import com.example.ui.theme.LocalProSalesColors
import kotlinx.coroutines.launch

private data class TutorialLesson(
    val id: String,
    val title: String,
    val summary: String,
    val detailTip: String,
    val icon: ImageVector,
    val useGeminiLogo: Boolean = false
)

private val salesFlowLessons = listOf(
    TutorialLesson(
        id = "inventory",
        title = "١. أضف منتجاتك في المخزون",
        summary = "سجّل أسماء الأصناف، الأسعار، الكميات، الصور، ورموز QR.",
        detailTip = "لا توجد أي أصناف أو أسماء مفروضة عليك. ابدأ بتصنيفاتك الخاصة وأضف منتجاتك بالصورة والباركود ليسهل بيعها وتتبع المخزون المنخفض.",
        icon = Icons.Rounded.Inventory2
    ),
    TutorialLesson(
        id = "pos",
        title = "٢. بيع سريع من نقطة البيع",
        summary = "اضغط على المنتج أو امسح رمز QR لإضافته فوراً للسلة.",
        detailTip = "تظهر لك السلة مع حساب الخصم والضريبة والباقي نقداً للعميل تلقائياً، ويمكنك اختيار طريقة الدفع (نقدي، بطاقة، تحويل).",
        icon = Icons.Rounded.PointOfSale
    ),
    TutorialLesson(
        id = "checkout",
        title = "٣. تشيك أوت وإضافات الزبون",
        summary = "حدّد نوع الطلب وأضف طلبات وملاحظات الزبون ثم اطبع الإيصال.",
        detailTip = "كل طلب يحصل على رقم تسلسلي واضح (مثل #101). يمكنك إدخال أي إضافة خاصة بكل صنف أو بالطلب كله قبل الطباعة.",
        icon = Icons.Rounded.ShoppingBag
    )
)

private val smartToolsLessons = listOf(
    TutorialLesson(
        id = "receipts",
        title = "٤. تصميم الفواتير والطابعات",
        summary = "٨ قوالب طباعة جاهزة مع شعارك واسم عملك الخاص.",
        detailTip = "يمكنك تخصيص الشعار، العنوان، التذييل، وإظهار أو إخفاء الباركود ورقم الطلب. كما يكشف التطبيق الطابعات المتاحة قبل البيع.",
        icon = Icons.Rounded.Palette
    ),
    TutorialLesson(
        id = "sales_history",
        title = "٥. سجل المبيعات والتحكم الكامل",
        summary = "راجع فواتير اليوم، شارك PDF، أو اضغط مطولاً للحذف.",
        detailTip = "عند الضغط المطول على أي فاتورة يمكنك حذفها مع خيار إرجاع الكميات المباعة تلقائياً إلى المخزون.",
        icon = Icons.Rounded.ReceiptLong
    ),
    TutorialLesson(
        id = "gemini",
        title = "٦. مساعد جيميناي الذكي",
        summary = "اسأل عن المبيعات أو اطلب تنفيذ أوامر داخل التطبيق.",
        detailTip = "مثال: اطلب منه عرض المنتجات القريبة من النفاد، تغيير المظهر لليلي، أو إضافة منتج إلى السلة دون تنقل يدوي.",
        icon = Icons.Rounded.AutoAwesome,
        useGeminiLogo = true
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingTutorialScreen(
    initialSettings: StoreSettings,
    isBusy: Boolean,
    onThemeModePreview: (AppThemeMode) -> Unit,
    onComplete: (
        storeName: String,
        subtitleOrAddress: String,
        storeLogoPath: String?,
        currency: CurrencyConfig,
        taxRatePercent: Double,
        themeMode: AppThemeMode,
        customCategories: List<String>,
        openInventoryFirst: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalProSalesColors.current
    val totalPages = 5
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPages })

    var storeName by remember(initialSettings.storeName) {
        mutableStateOf(initialSettings.storeName)
    }
    var storeNameError by remember { mutableStateOf<String?>(null) }
    var subtitleOrAddress by remember(initialSettings.storeSubtitleOrAddress) {
        mutableStateOf(initialSettings.storeSubtitleOrAddress)
    }
    var logoPath by remember(initialSettings.storeLogoPath) {
        mutableStateOf(initialSettings.storeLogoPath)
    }
    var selectedCurrency by remember(initialSettings.currency) {
        mutableStateOf(initialSettings.currency)
    }
    var taxRateStr by remember(initialSettings.taxRatePercent) {
        mutableStateOf(
            if (initialSettings.taxRatePercent == 0.0) "0"
            else initialSettings.taxRatePercent.toString()
        )
    }
    var selectedTheme by remember(initialSettings.themeMode) {
        mutableStateOf(initialSettings.themeMode)
    }

    var newCategoryInput by remember { mutableStateOf("") }
    val customCategories = remember { mutableStateListOf<String>() }
    var openInventoryFirst by remember { mutableStateOf(true) }

    val completedLessonIds = remember { mutableStateListOf<String>() }
    var expandedLessonId by remember { mutableStateOf<String?>(salesFlowLessons.first().id) }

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
            }
        }
    }

    val progress by animateFloatAsState(
        targetValue = (pagerState.currentPage + 1).toFloat() / totalPages.toFloat(),
        label = "onboarding_progress"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
        ) {
            // Top Progress Header
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = "الدليل التعريفي",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الخطوة ${pagerState.currentPage + 1} من $totalPages",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (pagerState.currentPage < 3) {
                        TextButton(
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(3) }
                            },
                            modifier = Modifier.testTag("onboarding_skip_to_setup_button")
                        ) {
                            Text("تخطي الشرح")
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            // Pager Content
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> WelcomeOverviewStep(semanticHeroColors = Triple(semantic.heroStart, semantic.heroMid, semantic.heroEnd))
                    1 -> InteractiveLessonsStep(
                        title = "تعلّم خطوات البيع السريع",
                        subtitle = "اضغط على أي خطوة لقراءة الشرح وتحديدها كمفهومة",
                        lessons = salesFlowLessons,
                        completedIds = completedLessonIds,
                        expandedId = expandedLessonId,
                        onToggleLesson = { lesson ->
                            expandedLessonId = if (expandedLessonId == lesson.id) null else lesson.id
                            if (!completedLessonIds.contains(lesson.id)) {
                                completedLessonIds.add(lesson.id)
                            }
                        }
                    )
                    2 -> InteractiveLessonsStep(
                        title = "أدوات ذكية لإدارة عملك",
                        subtitle = "تعرّف على الفواتير والسجل ومساعد جيميناي",
                        lessons = smartToolsLessons,
                        completedIds = completedLessonIds,
                        expandedId = expandedLessonId,
                        onToggleLesson = { lesson ->
                            expandedLessonId = if (expandedLessonId == lesson.id) null else lesson.id
                            if (!completedLessonIds.contains(lesson.id)) {
                                completedLessonIds.add(lesson.id)
                            }
                        }
                    )
                    3 -> StoreIdentitySetupStep(
                        storeName = storeName,
                        storeNameError = storeNameError,
                        subtitleOrAddress = subtitleOrAddress,
                        logoPath = logoPath,
                        selectedCurrency = selectedCurrency,
                        taxRateStr = taxRateStr,
                        selectedTheme = selectedTheme,
                        onStoreNameChange = {
                            if (it.length <= 50) {
                                storeName = it
                                if (it.isNotBlank()) storeNameError = null
                            }
                        },
                        onSubtitleChange = { if (it.length <= 90) subtitleOrAddress = it },
                        onPickLogo = {
                            logoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemoveLogo = { logoPath = null },
                        onCurrencyChange = { selectedCurrency = it },
                        onTaxRateChange = { taxRateStr = it },
                        onThemeChange = {
                            selectedTheme = it
                            onThemeModePreview(it)
                        }
                    )
                    4 -> CustomContentSetupStep(
                        storeName = storeName,
                        logoPath = logoPath,
                        currency = selectedCurrency,
                        taxRatePercent = (parseDecimalInput(taxRateStr) ?: 0.0).coerceIn(0.0, 50.0),
                        newCategoryInput = newCategoryInput,
                        customCategories = customCategories,
                        openInventoryFirst = openInventoryFirst,
                        onNewCategoryInputChange = { if (it.length <= 50) newCategoryInput = it },
                        onAddCustomCategory = {
                            val clean = newCategoryInput.trim()
                            if (clean.isNotEmpty() && customCategories.none { it.equals(clean, ignoreCase = true) }) {
                                customCategories.add(clean)
                            }
                            newCategoryInput = ""
                        },
                        onRemoveCustomCategory = { customCategories.remove(it) },
                        onToggleOpenInventoryFirst = { openInventoryFirst = it }
                    )
                }
            }

            // Bottom Navigation Controls
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(0.9f)
                                .height(50.dp)
                                .testTag("onboarding_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "السابق",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("السابق")
                        }
                    }

                    Button(
                        onClick = {
                            when {
                                pagerState.currentPage == 3 && storeName.trim().isEmpty() -> {
                                    storeNameError = "يرجى إدخال اسم مطعمك أو متجرك قبل المتابعة"
                                }
                                pagerState.currentPage < totalPages - 1 -> {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                                storeName.trim().isEmpty() -> {
                                    storeNameError = "يرجى إدخال اسم مطعمك أو متجرك أولاً"
                                    scope.launch { pagerState.animateScrollToPage(3) }
                                }
                                else -> {
                                    val tax = (parseDecimalInput(taxRateStr) ?: 0.0).coerceIn(0.0, 50.0)
                                    onComplete(
                                        storeName.trim(),
                                        subtitleOrAddress.trim(),
                                        logoPath,
                                        selectedCurrency,
                                        tax,
                                        selectedTheme,
                                        customCategories.toList(),
                                        openInventoryFirst
                                    )
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(50.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (pagerState.currentPage == totalPages - 1) {
                            Icon(
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = "ابدأ الاستخدام",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "إنهاء الإعداد والبدء",
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = if (pagerState.currentPage == 0) "ابدأ الجولة التعريفية" else "التالي",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "التالي",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeOverviewStep(
    semanticHeroColors: Triple<Color, Color, Color>
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                semanticHeroColors.first,
                                semanticHeroColors.second,
                                semanticHeroColors.third
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_prosales_topo_p),
                        contentDescription = "شعار ProSales",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "مرحباً بك في ProSales",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "نظام نقاط البيع الذي يبدأ نظيفاً بالكامل ليتخصص باسم مطعمك أو متجرك ومنتجاتك فقط.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        WelcomeHighlightCard(
            icon = Icons.Rounded.Storefront,
            title = "بلا أسماء أو أطباق افتراضية",
            description = "ستحدد اسم مطعمك أو متجرك، شعارك، عملتك، والأقسام التي تناسب نشاطك خطوة بخطوة."
        )
        WelcomeHighlightCard(
            icon = Icons.Rounded.School,
            title = "دليل تعليمي تفاعلي قبل البدء",
            description = "جولة قصيرة ومبسّطة لتتعرّف على البيع السريع، التشيك أوت، الطباعة، وجيميناي خلال دقيقة."
        )
        WelcomeHighlightCard(
            icon = Icons.Rounded.WifiOff,
            title = "جاهز للعمل أوفلاين وأونلاين",
            description = "جميع فواتيرك ومنتجاتك محفوظة على جهازك دائماً وتُزامَن عند ربط حساب جوجل."
        )
    }
}

@Composable
private fun WelcomeHighlightCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InteractiveLessonsStep(
    title: String,
    subtitle: String,
    lessons: List<TutorialLesson>,
    completedIds: List<String>,
    expandedId: String?,
    onToggleLesson: (TutorialLesson) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        lessons.forEach { lesson ->
            val isExpanded = expandedId == lesson.id
            val isDone = completedIds.contains(lesson.id)
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (isExpanded) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    width = if (isExpanded) 1.5.dp else 1.dp,
                    color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onToggleLesson(lesson) }
                    .testTag("tutorial_lesson_${lesson.id}")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (lesson.useGeminiLogo) MaterialTheme.colorScheme.surface
                                    else MaterialTheme.colorScheme.primaryContainer
                                )
                        ) {
                            if (lesson.useGeminiLogo) {
                                GeminiBrandLogo(
                                    size = 26.dp,
                                    contentDescriptionText = lesson.title
                                )
                            } else {
                                Icon(
                                    imageVector = lesson.icon,
                                    contentDescription = lesson.title,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lesson.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "تمت القراءة",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "إخفاء التفاصيل" else "عرض التفاصيل",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = isExpanded) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = lesson.detailTip,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoreIdentitySetupStep(
    storeName: String,
    storeNameError: String?,
    subtitleOrAddress: String,
    logoPath: String?,
    selectedCurrency: CurrencyConfig,
    taxRateStr: String,
    selectedTheme: AppThemeMode,
    onStoreNameChange: (String) -> Unit,
    onSubtitleChange: (String) -> Unit,
    onPickLogo: () -> Unit,
    onRemoveLogo: () -> Unit,
    onCurrencyChange: (CurrencyConfig) -> Unit,
    onTaxRateChange: (String) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = "حدّد بيانات مطعمك أو متجرك",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "أدخل الاسم والشعار والإعدادات التي ستظهر في التطبيق وعلى الإيصالات المطبوعة.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Logo Picker Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                RestaurantLogoThumbnail(
                    logoPath = logoPath,
                    contentDescription = "شعار نشاطك التجاري",
                    size = 64.dp,
                    cornerRadius = 14.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "شعار المطعم / المتجر (اختياري)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "سيُطبع شعارك الخاص أعلى الفاتورة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onPickLogo,
                            modifier = Modifier.testTag("onboarding_pick_logo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "اختيار شعار",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (logoPath == null) "اختيار شعار" else "تغيير الشعار")
                        }
                        if (logoPath != null) {
                            OutlinedButton(onClick = onRemoveLogo) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "حذف الشعار",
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
            onValueChange = onStoreNameChange,
            label = { Text("اسم المطعم أو المتجر *") },
            placeholder = { Text("اكتب الاسم الذي يظهر لعملائك") },
            isError = storeNameError != null,
            supportingText = storeNameError?.let { msg -> { Text(msg) } },
            singleLine = true,
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Storefront, contentDescription = "اسم المتجر")
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_store_name_input")
        )

        OutlinedTextField(
            value = subtitleOrAddress,
            onValueChange = onSubtitleChange,
            label = { Text("العنوان أو رقم التواصل (اختياري)") },
            placeholder = { Text("يظهر أسفل اسم النشاط في الفاتورة") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_store_address_input")
        )

        Text(
            text = "اختر العملة",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(CurrencyConfig.entries, key = { it.code }) { currency ->
                FilterChip(
                    selected = selectedCurrency == currency,
                    onClick = { onCurrencyChange(currency) },
                    label = { Text("${currency.arabicName} (${currency.symbol})") }
                )
            }
        }

        OutlinedTextField(
            value = taxRateStr,
            onValueChange = onTaxRateChange,
            label = { Text("نسبة الضريبة % (اختياري)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(0.0 to "بدون ضريبة (0%)", 5.0 to "5%", 15.0 to "15%", 16.0 to "16%").forEach { (rate, label) ->
                val current = parseDecimalInput(taxRateStr) ?: 0.0
                FilterChip(
                    selected = current == rate,
                    onClick = { onTaxRateChange(if (rate == 0.0) "0" else rate.toInt().toString()) },
                    label = { Text(label) }
                )
            }
        }

        Text(
            text = "مظهر التطبيق المفضّل",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AppThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = selectedTheme == mode,
                    onClick = { onThemeChange(mode) },
                    label = { Text(mode.arabicLabel) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomContentSetupStep(
    storeName: String,
    logoPath: String?,
    currency: CurrencyConfig,
    taxRatePercent: Double,
    newCategoryInput: String,
    customCategories: List<String>,
    openInventoryFirst: Boolean,
    onNewCategoryInputChange: (String) -> Unit,
    onAddCustomCategory: () -> Unit,
    onRemoveCustomCategory: (String) -> Unit,
    onToggleOpenInventoryFirst: (Boolean) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = "حدّد الأقسام التي تريد البدء بها",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "لم نضف أي أقسام أو أطباق تلقائية. اكتب الأقسام التي تناسب نشاطك فقط (أو اتركها فارغة وأضفها لاحقاً من المخزون).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = newCategoryInput,
                onValueChange = onNewCategoryInputChange,
                label = { Text("اسم قسم أو تصنيف جديد") },
                placeholder = { Text("أدخل الاسم ثم اضغط إضافة") },
                singleLine = true,
                leadingIcon = {
                    Icon(imageVector = Icons.Rounded.Category, contentDescription = "تصنيف")
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_category_input")
            )
            Button(
                onClick = onAddCustomCategory,
                enabled = newCategoryInput.trim().isNotEmpty(),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("onboarding_add_category_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "إضافة التصنيف",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("إضافة")
            }
        }

        if (customCategories.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "لم تُضف أي أقسام بعد. يمكنك إضافة أقسامك الآن أو البدء مباشرة بصفحة مخزون فارغة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                customCategories.forEach { cat ->
                    InputChip(
                        selected = true,
                        onClick = { onRemoveCustomCategory(cat) },
                        label = { Text(cat) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "حذف $cat",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { onToggleOpenInventoryFirst(!openInventoryFirst) }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Checkbox(
                    checked = openInventoryFirst,
                    onCheckedChange = onToggleOpenInventoryFirst
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "فتح صفحة المخزون لإضافة أول منتج مباشرة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "ستبدأ بقائمة فارغة تماماً لتُدخل منتجاتك الفعلية بنفسك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Final Summary Card
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = "ملخص الإعداد",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ملخص إعداد تطبيقك",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider()
                OnboardingSummaryRow("اسم النشاط", storeName.ifBlank { "لم يُحدد بعد" })
                OnboardingSummaryRow("الشعار", if (logoPath != null) "تم اختيار شعار مخصص" else "يمكن إضافته لاحقاً")
                OnboardingSummaryRow("العملة والضريبة", "${currency.arabicName} (${currency.symbol}) • ${if (taxRatePercent == 0.0) "بدون ضريبة" else "${taxRatePercent.toInt()}%"}")
                OnboardingSummaryRow("الأقسام المضافة", if (customCategories.isEmpty()) "بدون أقسام حالياً" else "${customCategories.size} قسم")
            }
        }
    }
}

@Composable
private fun OnboardingSummaryRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )
    }
}
