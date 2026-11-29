package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.CollectionBackupManager
import com.example.domain.AppColorPalette
import com.example.domain.ThemeMode
import com.example.settings.SettingsViewModel
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.CurrencyPickerBottomSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.pressScaleEffect
import com.example.ui.theme.palettePreviewSwatches
import com.example.ui.theme.radarAtmosphereBackground
import com.example.webview.CachedProductPage
import com.example.webview.WebViewOfflineCache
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
    onExportCollection: (String?) -> Unit,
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

    // Zero-permission SAF launcher to save portable JSON collection backup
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

    // Zero-permission SAF launcher to restore/merge collection from a JSON backup file
    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val rawJson = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        CollectionBackupManager.readBoundedUtf8(stream).getOrNull()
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

            // Visual Theme & Color Palette Preview Cards
            item {
                val activeSwatches = palettePreviewSwatches(prefs.colorPalette)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = stringResource(R.string.settings_appearance_section))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemePreviewTile(
                            label = stringResource(R.string.settings_theme_dark),
                            icon = Icons.Rounded.DarkMode,
                            previewColors = listOf(Color(0xFF0B0F1A), activeSwatches.third),
                            accentDot = activeSwatches.first,
                            selected = prefs.themeMode == ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_dark")
                        )
                        ThemePreviewTile(
                            label = stringResource(R.string.settings_theme_light),
                            icon = Icons.Rounded.LightMode,
                            previewColors = listOf(Color(0xFFF5F7FC), Color(0xFFFFFFFF)),
                            accentDot = activeSwatches.first,
                            selected = prefs.themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_light")
                        )
                        ThemePreviewTile(
                            label = stringResource(R.string.settings_theme_system),
                            icon = Icons.Rounded.SettingsSuggest,
                            previewColors = listOf(activeSwatches.third, Color(0xFFEDF2FA)),
                            accentDot = activeSwatches.second,
                            selected = prefs.themeMode == ThemeMode.SYSTEM,
                            onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_option_system")
                        )
                    }

                    // Curated Color Palette Selector
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_palette_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppColorPalette.entries.forEach { palette ->
                                    val (pColor, sColor, bgColor) = palettePreviewSwatches(palette)
                                    val selected = prefs.colorPalette == palette
                                    val labelRes = when (palette) {
                                        AppColorPalette.CONSOLE_EMBER -> R.string.settings_palette_console_ember
                                        AppColorPalette.CYBER_EMERALD -> R.string.settings_palette_cyber_emerald
                                        AppColorPalette.MIDNIGHT_SAPPHIRE -> R.string.settings_palette_midnight_sapphire
                                        AppColorPalette.SOLAR_GOLD -> R.string.settings_palette_solar_gold
                                    }
                                    PaletteSwatchCard(
                                        label = stringResource(labelRes),
                                        primarySwatch = pColor,
                                        secondarySwatch = sColor,
                                        backdropSwatch = bgColor,
                                        selected = selected,
                                        onClick = { viewModel.setColorPalette(palette) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("palette_option_${palette.storageKey}")
                                    )
                                }
                            }
                        }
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
                                title = stringResource(R.string.settings_custom_tabs_title),
                                subtitle = stringResource(R.string.settings_custom_tabs_desc),
                                checked = prefs.preferCustomTabsForEShop,
                                onCheckedChange = viewModel::setPreferCustomTabsForEShop,
                                testTag = "toggle_custom_tabs_eshop"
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
                                    backupJsonLauncher.launch("eshop_radar_collection.json")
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
                                title = stringResource(R.string.settings_export_collection),
                                subtitle = stringResource(R.string.settings_export_collection_desc),
                                onClick = {
                                    viewModel.exportCollectionText(onExportCollection)
                                },
                                testTag = "settings_export_collection_row"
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

@Composable
private fun PaletteSwatchCard(
    label: String,
    primarySwatch: Color,
    secondarySwatch: Color,
    backdropSwatch: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) primarySwatch else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = AppMotionSpecs.standardTween(200),
        label = "paletteCardBorder"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .pressScaleEffect(interactionSource, pressedScale = 0.95f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(backdropSwatch),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(primarySwatch)
                    )
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(secondarySwatch)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}
