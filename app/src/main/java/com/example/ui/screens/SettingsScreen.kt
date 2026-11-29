package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.WatchlistBackupManager
import com.example.domain.PriceSyncInterval
import com.example.domain.ThemeMode
import com.example.settings.SettingsViewModel
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.CurrencyPickerBottomSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.pressScaleEffect
import com.example.ui.theme.radarAtmosphereBackground
import com.example.webview.CachedProductPage
import com.example.webview.WebViewOfflineCache
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAbout: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onClearWebViewCache: () -> Unit,
    onRecentHistoryCleared: () -> Unit,
    onExportFavorites: (String?) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    blockedTrackerCountFlow: StateFlow<Int> = remember { MutableStateFlow(0) },
    cachedOfflinePagesFlow: StateFlow<List<CachedProductPage>> = remember { MutableStateFlow(emptyList()) },
    offlineCacheSizeBytesFlow: StateFlow<Long> = remember { MutableStateFlow(0L) }
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val blockedTrackerCount by blockedTrackerCountFlow.collectAsStateWithLifecycle()
    val cachedOfflinePages by cachedOfflinePagesFlow.collectAsStateWithLifecycle()
    val offlineCacheSizeBytes by offlineCacheSizeBytesFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showCurrencySheet by rememberSaveable { mutableStateOf(false) }
    var permissionDeniedNotice by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDeniedNotice = !granted
        viewModel.setPriceAlertsEnabled(true)
    }

    // Zero-permission SAF launcher to save portable JSON watchlist backup
    val backupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        viewModel.buildJsonBackup { json ->
            coroutineScope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } != null
                    }.getOrDefault(false)
                }
                onStatusMessage(
                    context.getString(
                        if (saved) R.string.settings_backup_saved else R.string.settings_backup_failed
                    )
                )
            }
        }
    }

    // Zero-permission SAF launcher to restore/merge watchlist from a JSON backup file
    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val rawJson = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        WatchlistBackupManager.readBoundedUtf8(stream).getOrNull()
                    }
                }.getOrNull()
            }
            if (rawJson.isNullOrBlank()) {
                onStatusMessage(context.getString(R.string.settings_restore_failed))
                return@launch
            }
            viewModel.importJsonBackup(rawJson) { result ->
                result.onSuccess { summary ->
                    val message = if (summary.importedCount > 0) {
                        context.getString(
                            R.string.settings_restore_success,
                            summary.importedCount,
                            summary.skippedDuplicatesCount
                        )
                    } else {
                        context.getString(R.string.settings_restore_none_added)
                    }
                    onStatusMessage(message)
                }.onFailure {
                    onStatusMessage(context.getString(R.string.settings_restore_failed))
                }
            }
        }
    }

    fun handlePriceAlertToggle(enabled: Boolean) {
        if (!enabled) {
            permissionDeniedNotice = false
            viewModel.setPriceAlertsEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                permissionDeniedNotice = false
                viewModel.setPriceAlertsEnabled(true)
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            viewModel.setPriceAlertsEnabled(true)
        }
    }

    val formattedLastSync = remember(prefs.lastBackgroundSyncAt) {
        prefs.lastBackgroundSyncAt?.let {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .radarAtmosphereBackground(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Visual Theme Preview Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.settings_appearance_section))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemePreviewTile(
                            label = stringResource(R.string.settings_theme_dark),
                            icon = Icons.Rounded.DarkMode,
                            previewColors = listOf(Color(0xFF0B0C11), Color(0xFF1F2330)),
                            accentDot = Color(0xFFFF3D68),
                            selected = prefs.themeMode == ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_dark")
                        )
                        ThemePreviewTile(
                            label = stringResource(R.string.settings_theme_light),
                            icon = Icons.Rounded.LightMode,
                            previewColors = listOf(Color(0xFFF4F6FA), Color(0xFFFFFFFF)),
                            accentDot = Color(0xFFE02452),
                            selected = prefs.themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_light")
                        )
                        ThemePreviewTile(
                            label = stringResource(R.string.settings_theme_system),
                            icon = Icons.Rounded.SettingsSuggest,
                            previewColors = listOf(Color(0xFF171A24), Color(0xFFEDF1F7)),
                            accentDot = Color(0xFF22F2C8),
                            selected = prefs.themeMode == ThemeMode.SYSTEM,
                            onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_system")
                        )
                    }
                }
            }

            // eShop-Prices Currency & WebView Speed Optimizations
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.settings_eshop_section))

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsActionRow(
                                icon = Icons.Rounded.CurrencyExchange,
                                title = stringResource(R.string.settings_currency_label),
                                subtitle = stringResource(
                                    R.string.settings_currency_desc,
                                    prefs.currency.code
                                ),
                                trailing = {
                                    StatusPill(
                                        label = "${prefs.currency.code} (${prefs.currency.symbol})",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                },
                                onClick = { showCurrencySheet = true },
                                testTag = "settings_currency_row"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_ad_blocker_title),
                                subtitle = if (prefs.adTrackerBlockerEnabled && blockedTrackerCount > 0) {
                                    stringResource(
                                        R.string.settings_ad_blocker_desc_count,
                                        blockedTrackerCount
                                    )
                                } else {
                                    stringResource(R.string.settings_ad_blocker_desc)
                                },
                                checked = prefs.adTrackerBlockerEnabled,
                                onCheckedChange = viewModel::setAdTrackerBlockerEnabled,
                                testTag = "toggle_ad_tracker_blocker"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_webview_preload_title),
                                subtitle = stringResource(R.string.settings_webview_preload_desc),
                                checked = prefs.webviewPreloadEnabled,
                                onCheckedChange = viewModel::setWebviewPreloadEnabled,
                                testTag = "toggle_webview_preload"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item(key = "engine_preraster") {
                                    StatusPill(
                                        label = stringResource(R.string.settings_engine_tuning_badge_preraster),
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                item(key = "engine_cookies") {
                                    StatusPill(
                                        label = stringResource(R.string.settings_engine_tuning_badge_cookies),
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                item(key = "engine_early_commit") {
                                    StatusPill(
                                        label = stringResource(R.string.settings_engine_tuning_badge_early_commit),
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                item(key = "engine_offline_cache") {
                                    StatusPill(
                                        label = stringResource(R.string.settings_engine_tuning_badge_offline),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full Price Tracking & Battery-Friendly Controls moved into Settings
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.settings_notifications_section))

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsToggleRow(
                                title = stringResource(R.string.notifications_enable_price_alerts),
                                subtitle = stringResource(R.string.notifications_enable_price_alerts_desc),
                                checked = prefs.priceAlertsEnabled,
                                onCheckedChange = ::handlePriceAlertToggle,
                                testTag = "toggle_price_alerts"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.notifications_enable_drop_alerts),
                                subtitle = stringResource(R.string.notifications_enable_drop_alerts_desc),
                                checked = prefs.notifyOnPriceDrop,
                                onCheckedChange = viewModel::setNotifyOnPriceDrop,
                                testTag = "toggle_drop_alerts"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.notifications_enable_rise_alerts),
                                subtitle = stringResource(R.string.notifications_enable_rise_alerts_desc),
                                checked = prefs.notifyOnPriceRise,
                                onCheckedChange = viewModel::setNotifyOnPriceRise,
                                testTag = "toggle_rise_alerts"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Doze-Friendly Sync Interval Selector
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.notifications_sync_interval_label),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PriceSyncInterval.entries.forEach { interval ->
                                        val selected = prefs.syncInterval == interval
                                        val chipBg by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            animationSpec = AppMotionSpecs.standardTween(200),
                                            label = "intervalBg"
                                        )
                                        val chipBorder by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            animationSpec = AppMotionSpecs.standardTween(200),
                                            label = "intervalBorder"
                                        )
                                        val chipText by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            animationSpec = AppMotionSpecs.standardTween(200),
                                            label = "intervalText"
                                        )
                                        val interactionSource = remember { MutableInteractionSource() }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = chipBg,
                                            border = BorderStroke(1.dp, chipBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .pressScaleEffect(interactionSource, pressedScale = 0.95f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(
                                                    interactionSource = interactionSource,
                                                    indication = androidx.compose.material3.ripple(),
                                                    onClick = { viewModel.setSyncInterval(interval) }
                                                )
                                                .testTag("interval_${interval.hours}h")
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.notifications_interval_hours,
                                                        interval.hours.toInt()
                                                    ),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = chipText
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.notifications_wifi_only),
                                subtitle = stringResource(R.string.notifications_wifi_only_desc),
                                checked = prefs.wifiOnlySync,
                                onCheckedChange = viewModel::setWifiOnlySync,
                                testTag = "toggle_wifi_only"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.notifications_battery_guard),
                                subtitle = stringResource(R.string.notifications_battery_guard_desc),
                                checked = prefs.batterySaverSmartDefer,
                                onCheckedChange = viewModel::setBatterySaverSmartDefer,
                                testTag = "toggle_battery_guard"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.notifications_enable_vibration),
                                subtitle = stringResource(R.string.notifications_enable_vibration_desc),
                                checked = prefs.vibrationEnabled,
                                onCheckedChange = viewModel::setVibrationEnabled,
                                testTag = "toggle_alert_vibration"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item(key = "badge_doze") {
                                        StatusPill(
                                            label = stringResource(R.string.notifications_badge_doze),
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    item(key = "badge_parallel") {
                                        StatusPill(
                                            label = stringResource(R.string.notifications_badge_parallel),
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    item(key = "badge_webview_sleep") {
                                        StatusPill(
                                            label = stringResource(R.string.notifications_badge_webview_sleep),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    item(key = "badge_etag") {
                                        StatusPill(
                                            label = stringResource(R.string.notifications_badge_etag),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    item(key = "badge_battery") {
                                        StatusPill(
                                            label = stringResource(R.string.notifications_badge_battery),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (formattedLastSync != null || !prefs.lastSyncSummary.isNullOrBlank()) {
                                    val detail = buildList {
                                        formattedLastSync?.let {
                                            add(stringResource(R.string.notifications_last_sync, it))
                                        }
                                        prefs.lastSyncSummary?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    }.joinToString(" · ")
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = permissionDeniedNotice,
                        enter = fadeIn(AppMotionSpecs.standardTween(200)),
                        exit = fadeOut(AppMotionSpecs.standardTween(160))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.notifications_permission_denied),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Data, JSON Backup/Restore, Cache & Share
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.settings_storage_section))

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            SettingsActionRow(
                                icon = Icons.Rounded.Download,
                                title = stringResource(R.string.settings_backup_json),
                                subtitle = stringResource(R.string.settings_backup_json_desc),
                                onClick = {
                                    backupJsonLauncher.launch("eshop_radar_backup.json")
                                },
                                testTag = "settings_backup_json_row"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsActionRow(
                                icon = Icons.Rounded.UploadFile,
                                title = stringResource(R.string.settings_restore_json),
                                subtitle = stringResource(R.string.settings_restore_json_desc),
                                onClick = {
                                    restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                testTag = "settings_restore_json_row"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsActionRow(
                                icon = Icons.Rounded.Share,
                                title = stringResource(R.string.settings_export_favorites),
                                subtitle = stringResource(R.string.settings_export_favorites_desc),
                                onClick = {
                                    viewModel.exportFavoritesText(onExportFavorites)
                                },
                                testTag = "settings_export_favorites_row"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsActionRow(
                                icon = Icons.Rounded.DeleteSweep,
                                title = stringResource(R.string.settings_clear_cache),
                                subtitle = if (cachedOfflinePages.isNotEmpty()) {
                                    stringResource(
                                        R.string.settings_clear_cache_desc_count,
                                        cachedOfflinePages.size,
                                        WebViewOfflineCache.formatByteSize(offlineCacheSizeBytes)
                                    )
                                } else {
                                    stringResource(R.string.settings_clear_cache_desc)
                                },
                                onClick = onClearWebViewCache,
                                testTag = "settings_clear_cache_row"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsActionRow(
                                icon = Icons.Rounded.History,
                                title = stringResource(R.string.settings_clear_recent),
                                subtitle = stringResource(R.string.settings_clear_recent_desc),
                                onClick = {
                                    viewModel.clearRecentlyViewed()
                                    onRecentHistoryCleared()
                                },
                                testTag = "settings_clear_recent_row"
                            )
                        }
                    }
                }
            }

            // App Info, About, Privacy, Version
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.settings_info_section))

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            SettingsActionRow(
                                icon = Icons.Rounded.Info,
                                title = stringResource(R.string.settings_about),
                                subtitle = stringResource(R.string.settings_about_desc),
                                onClick = onOpenAbout,
                                testTag = "settings_about_row"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsActionRow(
                                icon = Icons.Rounded.Policy,
                                title = stringResource(R.string.settings_privacy),
                                subtitle = stringResource(R.string.settings_privacy_desc),
                                onClick = onOpenPrivacy,
                                testTag = "settings_privacy_row"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_version),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_version_value,
                                        BuildConfig.VERSION_NAME,
                                        BuildConfig.VERSION_CODE
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("settings_version_text")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCurrencySheet) {
        CurrencyPickerBottomSheet(
            selectedCurrency = prefs.currency,
            onSelectCurrency = viewModel::setCurrency,
            onDismiss = { showCurrencySheet = false }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ThemePreviewTile(
    label: String,
    icon: ImageVector,
    previewColors: List<Color>,
    accentDot: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = AppMotionSpecs.standardTween(200),
        label = "themeTileBorder"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = AppMotionSpecs.standardTween(200),
        label = "themeTileLabel"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .pressScaleEffect(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(previewColors))
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentDot,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.TopStart)
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = selected,
                    enter = scaleIn(
                        initialScale = 0.6f,
                        animationSpec = AppMotionSpecs.bouncySpring()
                    ) + fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                    exit = scaleOut(
                        targetScale = 0.6f,
                        animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)
                    ) + fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = labelColor
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
