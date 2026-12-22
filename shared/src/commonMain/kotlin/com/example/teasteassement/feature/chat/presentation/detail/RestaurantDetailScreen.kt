package com.example.teasteassement.feature.chat.presentation.detail

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.teasteassement.core.designsystem.ButtonIconLabel
import com.example.teasteassement.core.designsystem.IconText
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.core.designsystem.CuisinePlaceholder
import com.example.teasteassement.core.designsystem.DistancePill
import com.example.teasteassement.core.designsystem.OpenStatusPill
import com.example.teasteassement.core.designsystem.RestaurantImage
import com.example.teasteassement.core.platform.ExternalLauncher
import com.example.teasteassement.core.platform.MapNavigator
import com.example.teasteassement.core.presentation.ObserveAsEffects
import com.example.teasteassement.feature.booking.presentation.VoiceBookingBottomSheet
import com.example.teasteassement.feature.booking.presentation.VoiceBookingUiEvent
import com.example.teasteassement.feature.booking.presentation.VoiceBookingUiState
import com.example.teasteassement.feature.booking.presentation.VoiceBookingViewModel
import com.example.teasteassement.feature.menu.presentation.MenuScannerHost
import com.example.teasteassement.feature.menu.presentation.MenuScannerUiEvent
import com.example.teasteassement.feature.menu.presentation.MenuScannerViewModel
import com.example.teasteassement.feature.chat.presentation.components.AddressRow
import com.example.teasteassement.feature.chat.presentation.components.DishChips
import com.example.teasteassement.feature.chat.presentation.components.InfoBox
import com.example.teasteassement.feature.chat.presentation.components.RatingBadge
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitBottomSheet
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitUiEffect
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitUiEvent
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitUiState
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitViewModel
import com.example.teasteassement.feature.transit.domain.model.TransitLinks
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RestaurantDetailRoute(
    messageId: Long,
    index: Int,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    // Scoped to this screen's navigation back-stack entry: a new ViewModel per opened
    // restaurant, cleared automatically when the user navigates back.
    viewModel: RestaurantDetailViewModel = koinViewModel { parametersOf(messageId, index) },
    mapNavigator: MapNavigator = koinInject(),
    externalLauncher: ExternalLauncher = koinInject(),
    // Also scoped to this entry, so a running AI call survives closing/reopening the sheet.
    voiceBookingViewModel: VoiceBookingViewModel = koinViewModel(),
    menuScanner: MenuScannerViewModel = koinViewModel(),
    planVisitViewModel: PlanVisitViewModel = koinViewModel { parametersOf(messageId, index) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceBookingState by voiceBookingViewModel.uiState.collectAsStateWithLifecycle()
    val planVisitState by planVisitViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    ObserveAsEffects(viewModel.effects) { effect ->
        val opened = when (effect) {
            RestaurantDetailUiEffect.NavigateBack -> { onBack(); true }
            is RestaurantDetailUiEffect.OpenMap -> mapNavigator.openRestaurant(effect.name, effect.location)
            is RestaurantDetailUiEffect.StartNavigation ->
                mapNavigator.navigateTo(effect.name, effect.latitude, effect.longitude)
            is RestaurantDetailUiEffect.OpenUrl -> externalLauncher.openUrl(effect.url)
            is RestaurantDetailUiEffect.DialPhone -> externalLauncher.dialPhone(effect.phoneNumber)
            RestaurantDetailUiEffect.OpenProfile -> { onOpenProfile(); true }
        }
        if (!opened) snackbarHostState.showSnackbar("搵唔到可以打開嘅 App")
    }

    ObserveAsEffects(planVisitViewModel.effects) { effect ->
        when (effect) {
            is PlanVisitUiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
            PlanVisitUiEffect.NavigateToProfile -> onOpenProfile()
        }
    }

    RestaurantDetailScreen(
        state = state,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        voiceBookingState = voiceBookingState,
        onVoiceBookingEvent = voiceBookingViewModel::onEvent,
        onScanMenu = { name -> menuScanner.onEvent(MenuScannerUiEvent.Open(restaurantName = name)) },
        planVisitState = planVisitState,
        onPlanVisitEvent = planVisitViewModel::onEvent,
    )
    MenuScannerHost(menuScanner)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantDetailScreen(
    state: RestaurantDetailUiState,
    onEvent: (RestaurantDetailUiEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    voiceBookingState: VoiceBookingUiState = VoiceBookingUiState(),
    onVoiceBookingEvent: (VoiceBookingUiEvent) -> Unit = {},
    onScanMenu: (restaurantName: String) -> Unit = {},
    planVisitState: PlanVisitUiState = PlanVisitUiState(),
    onPlanVisitEvent: (PlanVisitUiEvent) -> Unit = {},
) {
    val title = (state as? RestaurantDetailUiState.Content)?.restaurant?.name ?: "餐廳詳情"
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { onEvent(RestaurantDetailUiEvent.BackClicked) }) {
                        Icon(AppIcons.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                RestaurantDetailUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                RestaurantDetailUiState.NotFound -> Text(
                    "搵唔到呢間餐廳嘅資料，可能對話已經清除咗。",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
                is RestaurantDetailUiState.Content -> DetailContent(
                    state = state,
                    restaurant = state.restaurant,
                    isHoursExpanded = state.isHoursExpanded,
                    isPlaceLoading = state.isPlaceLoading,
                    onEvent = onEvent,
                    onPlanVisit = { onPlanVisitEvent(PlanVisitUiEvent.Open) },
                    isVoiceBookingAvailable = voiceBookingState.isAvailable,
                    onScanMenu = { onScanMenu(state.restaurant.name) },
                    onAskAiToBook = {
                        onVoiceBookingEvent(
                            VoiceBookingUiEvent.Open(
                                restaurantName = state.restaurant.name,
                                restaurantPhone = state.restaurant.booking.phoneDisplay,
                                restaurantAddress = state.restaurant.address,
                            ),
                        )
                    },
                )
            }
        }
    }

    if (voiceBookingState.isSheetOpen) {
        VoiceBookingBottomSheet(state = voiceBookingState, onEvent = onVoiceBookingEvent)
    }
    if (planVisitState.isOpen) {
        PlanVisitBottomSheet(state = planVisitState, onEvent = onPlanVisitEvent)
    }
}

@Composable
private fun DetailContent(
    state: RestaurantDetailUiState.Content,
    restaurant: RestaurantDetailUi,
    isHoursExpanded: Boolean,
    isPlaceLoading: Boolean,
    onEvent: (RestaurantDetailUiEvent) -> Unit,
    onPlanVisit: () -> Unit,
    isVoiceBookingAvailable: Boolean,
    onAskAiToBook: () -> Unit,
    onScanMenu: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "map") { MapSection(restaurant) }
        item(key = "header") { HeaderSection(restaurant, isPlaceLoading, onEvent) }
        item(key = "transit") { TransitSection(state, onEvent, onPlanVisit) }
        if (restaurant.weeklyHours.isNotEmpty()) {
            item(key = "hours") { OpeningHoursSection(restaurant, isHoursExpanded, onEvent) }
        }
        item(key = "menu") {
            Section("點菜") {
                FilledTonalButton(onClick = onScanMenu, modifier = Modifier.fillMaxWidth()) {
                    ButtonIconLabel(AppIcons.Camera, "影 Menu／幫手點菜")
                }
            }
        }
        item(key = "booking") { BookingSection(restaurant.booking, onEvent, isVoiceBookingAvailable, onAskAiToBook) }
        if (restaurant.signatureDishes.isNotEmpty()) {
            item(key = "dishes") {
                Section("招牌菜") { DishChips(restaurant.signatureDishes) }
            }
        }
        restaurant.reason?.let { reason ->
            item(key = "reason") { Section(null) { InfoBox(AppIcons.Tip, "點解啱你", reason, highlight = true) } }
        }
        item(key = "reviews") { ReviewsSection(restaurant) }
        item(key = "photos") { PhotoSection(restaurant) }
        item(key = "footer") { Footer(restaurant) }
    }
}

@Composable
private fun MapSection(restaurant: RestaurantDetailUi) {
    val mapModifier = Modifier.fillMaxWidth().height(240.dp)
    if (restaurant.latitude != null && restaurant.longitude != null) {
        RestaurantMapView(
            latitude = restaurant.latitude,
            longitude = restaurant.longitude,
            restaurantName = restaurant.name,
            address = restaurant.address ?: restaurant.district,
            modifier = mapModifier,
        )
    } else {
        MapUnavailablePlaceholder(
            message = "未能喺地圖上核實呢個地址，\n可以撳下面「喺地圖搵」自己確認下。",
            modifier = mapModifier,
        )
    }
}

@Composable
private fun HeaderSection(restaurant: RestaurantDetailUi, isPlaceLoading: Boolean, onEvent: (RestaurantDetailUiEvent) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                restaurant.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            restaurant.ratingLabel?.let { RatingBadge(it) }
        }
        Text(
            listOfNotNull(restaurant.cuisine, restaurant.district, restaurant.ratingSource).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (restaurant.openStatus != null || restaurant.distanceText != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                restaurant.openStatus?.let { OpenStatusPill(it.isOpen, it.label) }
                restaurant.distanceText?.let { DistancePill(it) }
            }
        }
        if (isPlaceLoading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                Text(
                    "載入緊營業時間同評價…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val price = listOfNotNull(
            restaurant.priceRange?.let { "每位 $it" },
            restaurant.googlePriceLabel?.let { "Google 價位 $it" },
        )
        if (price.isNotEmpty()) {
            IconText(AppIcons.Budget, price.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        }
        restaurant.address?.let {
            AddressRow(it, restaurant.isAddressVerified, onClick = { onEvent(RestaurantDetailUiEvent.OpenInMapsClicked) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            Button(onClick = { onEvent(RestaurantDetailUiEvent.NavigateClicked) }, modifier = Modifier.weight(1f)) {
                Icon(AppIcons.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("喺 Google Maps 導航")
            }
            OutlinedButton(onClick = { onEvent(RestaurantDetailUiEvent.OpenInMapsClicked) }) {
                Text("喺地圖搵")
            }
        }
    }
}

/** Origin chips, offline transit result for the chosen origin, TransLink hint / alerts, and the calendar sheet button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransitSection(
    state: RestaurantDetailUiState.Content,
    onEvent: (RestaurantDetailUiEvent) -> Unit,
    onPlanVisit: () -> Unit,
) {
    val transit = state.transit
    Section("出行") {
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = state.originChoice == OriginChoice.CURRENT_LOCATION,
                        onClick = { onEvent(RestaurantDetailUiEvent.TransitOriginSelected(OriginChoice.CURRENT_LOCATION)) },
                        label = { Text("目前位置") },
                    )
                    FilterChip(
                        selected = state.originChoice == OriginChoice.HOME_AREA,
                        onClick = { onEvent(RestaurantDetailUiEvent.TransitOriginSelected(OriginChoice.HOME_AREA)) },
                        enabled = state.isHomeAreaSet,
                        label = { Text("屋企") },
                    )
                    if (!state.isHomeAreaSet) {
                        TextButton(onClick = { onEvent(RestaurantDetailUiEvent.SetHomeAreaClicked) }) { Text("去設定") }
                    }
                }
                if (state.transitLoading && transit == null) {
                    Text("計緊出行時間…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when (transit) {
                    is TransitDetailUi.Ride -> {
                        IconText(AppIcons.Train, transit.estimateText, style = MaterialTheme.typography.titleSmall)
                        transit.stationText?.let {
                            IconText(AppIcons.DirectionsTransit, it, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is TransitDetailUi.Walk ->
                        IconText(AppIcons.DirectionsWalk, transit.walkText, style = MaterialTheme.typography.titleSmall)
                    is TransitDetailUi.Unavailable ->
                        IconText(AppIcons.Info, transit.message, style = MaterialTheme.typography.bodyMedium)
                    null -> Unit
                }
                transit?.originText?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (transit is TransitDetailUi.Walk) {
                    // Walking doesn't depend on TransLink, so no service hint or alerts button.
                    Text(
                        "按步行速度估算，實際時間可能有出入",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (transit is TransitDetailUi.Ride) {
                    Text(
                        "出發前請 check TransLink 最新情況",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.showAlertsButton) {
                        OutlinedButton(
                            onClick = { onEvent(RestaurantDetailUiEvent.TransitAlertsClicked) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ButtonIconLabel(AppIcons.Warning, "TransLink 服務通告")
                        }
                    }
                }
                FilledTonalButton(onClick = onPlanVisit, modifier = Modifier.fillMaxWidth()) {
                    ButtonIconLabel(AppIcons.CalendarAddOn, "加入日曆／計出門時間")
                }
                if (transit is TransitDetailUi.Ride) {
                    Text(
                        TransitLinks.ATTRIBUTION,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OpeningHoursSection(
    restaurant: RestaurantDetailUi,
    expanded: Boolean,
    onEvent: (RestaurantDetailUiEvent) -> Unit,
) {
    Section("營業時間") {
        OutlinedCard(onClick = { onEvent(RestaurantDetailUiEvent.OpeningHoursToggled) }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        restaurant.openStatus?.label ?: "撳開睇每日營業時間",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(if (expanded) "收埋 ▲" else "展開 ▼", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        restaurant.weeklyHours.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "資料來自 Google，假期或者特別日子可能唔同。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingSection(
    booking: BookingUi,
    onEvent: (RestaurantDetailUiEvent) -> Unit,
    isVoiceBookingAvailable: Boolean,
    onAskAiToBook: () -> Unit,
) {
    Section("立即訂座") {
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onEvent(RestaurantDetailUiEvent.BookTableClicked) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ButtonIconLabel(AppIcons.Event, booking.primaryLabel)
                }
                booking.phoneDisplay?.let { phone ->
                    OutlinedButton(
                        onClick = { onEvent(RestaurantDetailUiEvent.CallToBookClicked) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ButtonIconLabel(AppIcons.Phone, "致電訂座（$phone）")
                    }
                }
                Text(
                    booking.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Only shown when Vapi is configured: without keys no real call is possible.
                if (isVoiceBookingAvailable) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    FilledTonalButton(onClick = onAskAiToBook, modifier = Modifier.fillMaxWidth()) {
                        ButtonIconLabel(AppIcons.AiAgent, "叫 AI 幫我打去訂位")
                    }
                    Text(
                        "AI 會打真電話去餐廳，表明自己係 AI 助手，用你嘅名幫你訂位。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewsSection(restaurant: RestaurantDetailUi) {
    if (restaurant.reviewSummary == null && restaurant.reviews.isEmpty()) return
    Section("食客評價") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            restaurant.reviewSummary?.let { InfoBox(AppIcons.Reviews, "AI 整理：食客最鍾意", it, highlight = false) }
            restaurant.reviews.forEach { ReviewCard(it) }
        }
    }
}

@Composable
private fun ReviewCard(review: ReviewUi) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(review.author, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                review.relativeTime?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            review.starCount?.let { StarRow(it) }
            Text(review.text, style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PhotoSection(restaurant: RestaurantDetailUi) {
    Section("相片") {
        if (restaurant.photoUrls.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CuisinePlaceholder(
                    cuisine = restaurant.cuisine,
                    iconSize = 56.dp,
                    modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(16.dp)),
                )
                Text(
                    "暫時未有真實相片（喺 local.properties 加入 MAPS_API_KEY 就會顯示 Google 相片）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(restaurant.photoUrls, key = { it }) { url ->
                    RestaurantImage(
                        url = url,
                        cuisine = restaurant.cuisine,
                        contentDescription = "${restaurant.name} 相片",
                        modifier = Modifier.size(width = 220.dp, height = 160.dp).clip(RoundedCornerShape(16.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun Footer(restaurant: RestaurantDetailUi) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (restaurant.hasGoogleData) {
            Text(
                "相片、評分同評價資料來自 Google",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconText(
            icon = if (restaurant.isAddressVerified) AppIcons.Verified else AppIcons.Warning,
            text = if (restaurant.isAddressVerified) {
                "地址已經用地圖核實。其他資料由 AI 推介，出發前記得再確認營業時間。"
            } else {
                "地址未能核實，資料由 AI 推介，出發前請再確認。"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            iconTint = if (restaurant.isAddressVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            iconSize = 14.dp,
        )
    }
}

@Composable
private fun Section(title: String?, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        content()
    }
}

private fun sampleRestaurant() = RestaurantDetailUi(
    name = "Sample Ramen House",
    cuisine = "拉麵",
    district = "Coquitlam",
    address = "123 Sample St, Coquitlam, BC",
    isAddressVerified = true,
    latitude = null,
    longitude = null,
    priceRange = "$18–$28 CAD",
    googlePriceLabel = "$$",
    ratingLabel = "4.4",
    ratingSource = "AI 估計",
    signatureDishes = listOf("豚骨拉麵", "炸雞", "溏心蛋"),
    reviewSummary = "湯底濃郁、份量足，凍天食一流。",
    reason = "你今日好攰，熱辣辣湯麵最暖胃，又唔會太貴。",
    photoUrls = emptyList(),
    reviews = listOf(ReviewUi("Alex", 5, "Great broth!", "1 個月前")),
    mapsLocation = "123 Sample St, Coquitlam, BC",
    hasGoogleData = false,
    booking = BookingUi(
        primaryLabel = "前往官網訂座",
        hint = "會喺瀏覽器打開餐廳官網。",
        phoneDisplay = "(604) 555-0123",
    ),
)

@Composable
private fun DetailPreview(content: RestaurantDetailUiState.Content) {
    AppTheme {
        RestaurantDetailScreen(
            state = content,
            onEvent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

@Preview
@Composable
private fun RestaurantDetailPreview() = DetailPreview(
    RestaurantDetailUiState.Content(
        sampleRestaurant(),
        originChoice = OriginChoice.CURRENT_LOCATION,
        isHomeAreaSet = true,
        transit = TransitDetailUi.Ride("SkyTrain 約 25 分鐘，唔使轉車", "近 Metrotown 站 · 行 6 分鐘", "由目前位置計"),
        showAlertsButton = true,
    ),
)

@Preview
@Composable
private fun RestaurantDetailWalkPreview() = DetailPreview(
    RestaurantDetailUiState.Content(
        sampleRestaurant(),
        originChoice = OriginChoice.HOME_AREA,
        isHomeAreaSet = true,
        transit = TransitDetailUi.Walk("行路約 8 分鐘，唔使搭車", "由屋企（Coquitlam Central）計"),
    ),
)

@Preview
@Composable
private fun RestaurantDetailTransitUnavailablePreview() = DetailPreview(
    RestaurantDetailUiState.Content(
        sampleRestaurant(),
        originChoice = OriginChoice.CURRENT_LOCATION,
        isHomeAreaSet = true,
        transit = TransitDetailUi.Unavailable("附近冇 SkyTrain 站，暫時計唔到公共交通時間", "由目前位置計"),
    ),
)

@Preview
@Composable
private fun RestaurantDetailNoHomeAreaPreview() = DetailPreview(
    RestaurantDetailUiState.Content(
        sampleRestaurant(),
        originChoice = OriginChoice.CURRENT_LOCATION,
        isHomeAreaSet = false,
        transit = TransitDetailUi.Ride("SkyTrain 約 25 分鐘，唔使轉車", null, "由目前位置計"),
    ),
)

/** Google review rating as filled / outlined star icons. */
@Composable
private fun StarRow(count: Int) {
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "$count 粒星" }) {
        repeat(5) { index ->
            Icon(
                imageVector = if (index < count) AppIcons.Star else AppIcons.StarOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
