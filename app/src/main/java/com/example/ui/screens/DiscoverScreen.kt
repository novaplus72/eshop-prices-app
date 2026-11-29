package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GameCollectionRepository
import com.example.domain.CollectionSummary
import com.example.domain.EShopSection
import com.example.domain.RecentlyViewedItem
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RadarAppLogo
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.pressScaleEffect
import com.example.ui.theme.EShopRadarThemeTokens
import com.example.ui.theme.radarAtmosphereBackground
import java.util.Locale

@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    onOpenEShop: () -> Unit,
    onOpenEShopSection: (EShopSection) -> Unit,
    onSearchInEShop: (String) -> Unit,
    onOpenRecentUrl: (String) -> Unit,
    onOpenCollection: () -> Unit,
    onSaveRecentToCollection: (title: String, url: String) -> Unit,
    cachedOfflineSlugs: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun submitSearch(queryOverride: String? = null) {
        val trimmed = (queryOverride ?: searchQuery).trim()
        if (trimmed.isNotEmpty()) {
            keyboardController?.hide()
            viewModel.recordSearch(trimmed)
            onSearchInEShop(trimmed)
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "discover_header") {
                DiscoverCommandHeader(offlineCachedCount = cachedOfflineSlugs.size)
            }

            // Spotlight Live Search Capsule + Recent Searches
            item(key = "discover_search") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.discover_search_placeholder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.action_cancel)
                                        )
                                    }
                                    IconButton(
                                        onClick = { submitSearch() },
                                        modifier = Modifier.testTag("discover_search_submit_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = stringResource(R.string.discover_search_action_desc),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_search_input")
                    )

                    if (state.recentSearches.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = state.recentSearches,
                                    key = { "recent_search_$it" }
                                ) { term ->
                                    AssistChip(
                                        onClick = {
                                            searchQuery = term
                                            submitSearch(term)
                                        },
                                        label = {
                                            Text(
                                                text = term,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        },
                                        modifier = Modifier
                                            .animateItem()
                                            .testTag("recent_search_chip")
                                    )
                                }
                            }
                            TextButton(
                                onClick = viewModel::clearRecentSearches,
                                modifier = Modifier.testTag("clear_recent_searches_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.discover_recent_searches_clear),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            // Neo-Console Hero Card
            item(key = "discover_hero") {
                DiscoverHeroCard(
                    currency = state.activeCurrency,
                    onOpenEShop = onOpenEShop,
                    onOpenDeals = { onOpenEShopSection(EShopSection.ON_SALE) }
                )
            }

            // Asymmetric Bento Grid for Live eShop-Prices Sections
            item(key = "discover_bento") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = stringResource(R.string.discover_quick_sections))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FeaturedBentoDealTile(
                            onClick = { onOpenEShopSection(EShopSection.ON_SALE) },
                            modifier = Modifier
                                .weight(1.08f)
                                .fillMaxHeight()
                                .testTag("discover_section_on_sale")
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CompactBentoSectionTile(
                                icon = Icons.Rounded.TrendingUp,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                containerAccent = MaterialTheme.colorScheme.secondaryContainer,
                                title = stringResource(R.string.discover_section_popular),
                                subtitle = stringResource(R.string.discover_bento_popular_subtitle),
                                onClick = { onOpenEShopSection(EShopSection.POPULAR) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discover_section_popular")
                            )
                            CompactBentoSectionTile(
                                icon = Icons.Rounded.NewReleases,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                containerAccent = MaterialTheme.colorScheme.tertiaryContainer,
                                title = stringResource(R.string.discover_section_new),
                                subtitle = stringResource(R.string.discover_bento_new_subtitle),
                                onClick = { onOpenEShopSection(EShopSection.NEW_RELEASES) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discover_section_new_releases")
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenEShopSection(EShopSection.ALL_PRICES) }
                            .testTag("discover_section_all_prices"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.discover_section_all_prices),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = state.activeCurrency.code,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Quick Bridge Card to the New Collection System
            item(key = "discover_collection_bridge") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.discover_collection_section),
                        actionLabel = stringResource(R.string.discover_collection_open),
                        onActionClick = onOpenCollection
                    )
                    CollectionBridgeCard(
                        summary = state.collectionSummary,
                        currency = state.activeCurrency,
                        onClick = onOpenCollection
                    )
                }
            }

            // Recently Viewed Games
            item(key = "discover_recent_header") {
                SectionHeader(
                    title = stringResource(R.string.discover_recently_viewed_title),
                    actionLabel = if (state.recentlyViewed.isNotEmpty()) {
                        stringResource(R.string.discover_recently_viewed_clear)
                    } else null,
                    onActionClick = if (state.recentlyViewed.isNotEmpty()) {
                        { viewModel.clearRecentlyViewed() }
                    } else null
                )
            }

            if (state.recentlyViewed.isEmpty()) {
                item(key = "discover_recent_empty") {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.discover_recently_viewed_empty_title),
                        body = stringResource(R.string.discover_recently_viewed_empty_body),
                        modifier = Modifier.testTag("discover_recently_viewed_empty")
                    )
                }
            } else {
                items(
                    items = state.recentlyViewed,
                    key = { "recent_${it.url}" }
                ) { item ->
                    val slug = remember(item.url) {
                        UrlSafetyValidator.extractEShopGameSlug(item.url)?.lowercase(Locale.ROOT)
                    }
                    val isOfflineReady = slug != null && slug in cachedOfflineSlugs
                    RecentlyViewedGameRow(
                        item = item,
                        isOfflineReady = isOfflineReady,
                        onOpen = { onOpenRecentUrl(item.url) },
                        onAddToCollection = { onSaveRecentToCollection(item.title, item.url) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverCommandHeader(offlineCachedCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadarAppLogo(sizeDp = 46)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.discover_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
            Text(
                text = stringResource(R.string.discover_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(
            visible = offlineCachedCount > 0,
            enter = scaleIn(
                initialScale = 0.85f,
                animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)
            ) + fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
            exit = scaleOut(
                targetScale = 0.85f,
                animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)
            ) + fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS))
        ) {
            StatusPill(
                label = stringResource(R.string.discover_offline_ready_count, offlineCachedCount),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                leadingIcon = Icons.Rounded.CloudDone,
                modifier = Modifier.testTag("discover_offline_ready_pill")
            )
        }
    }
}

@Composable
private fun DiscoverHeroCard(
    currency: SupportedCurrency,
    onOpenEShop: () -> Unit,
    onOpenDeals: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressScaleEffect(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(28.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpenEShop
            )
            .testTag("discover_hero_card"),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    EShopRadarThemeTokens.accents.quaternaryAccent.copy(alpha = 0.55f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                )
            )
        ),
        shadowElevation = 8.dp,
        color = Color(0xFF0A0C14)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_console_backdrop_1795751533083),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xF50A0C14),
                                Color(0xD6121528),
                                Color(0x5A0A0C14)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                StatusPill(
                    label = "CANLI • eshop-prices.com • ${currency.code}",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    leadingIcon = Icons.Rounded.Radar
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.discover_hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFF7F9FF)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.discover_hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC2CCE2)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryCtaShape = RoundedCornerShape(16.dp)
                    Button(
                        onClick = onOpenEShop,
                        shape = primaryCtaShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        EShopRadarThemeTokens.accents.primaryGradientEnd
                                    )
                                ),
                                primaryCtaShape
                            )
                            .testTag("discover_open_eshop_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.discover_open_eshop_cta),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenDeals,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("discover_hero_deals_button")
                    ) {
                        Text(
                            text = stringResource(R.string.discover_section_on_sale),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedBentoDealTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .pressScaleEffect(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    EShopRadarThemeTokens.accents.primaryGradientEnd.copy(alpha = 0.28f)
                )
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        EShopRadarThemeTokens.accents.primaryGradientEnd
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    StatusPill(
                        label = stringResource(R.string.discover_bento_deals_tag),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.discover_section_on_sale),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.discover_bento_deals_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactBentoSectionTile(
    icon: ImageVector,
    accentColor: Color,
    containerAccent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(containerAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CollectionBridgeCard(
    summary: CollectionSummary,
    currency: SupportedCurrency,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressScaleEffect(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("discover_collection_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (summary.totalCount == 0) {
                        stringResource(R.string.discover_collection_empty_title)
                    } else {
                        stringResource(R.string.discover_collection_summary_count, summary.totalCount)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (summary.totalCount == 0) {
                        stringResource(R.string.discover_collection_empty_subtitle)
                    } else if (summary.plannedSpendTotal > 0.0) {
                        stringResource(
                            R.string.discover_collection_planned_spend,
                            GameCollectionRepository.formatAmount(summary.plannedSpendTotal),
                            currency.code
                        ) + " · ${summary.playingCount} oynanıyor · ${summary.completedCount} tamamlandı"
                    } else {
                        "${summary.toBuyCount} alınacak · ${summary.waitingDealCount} indirim bekliyor · ${summary.playingCount} oynanıyor"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun RecentlyViewedGameRow(
    item: RecentlyViewedItem,
    isOfflineReady: Boolean,
    onOpen: () -> Unit,
    onAddToCollection: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("discover_recent_item"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isOfflineReady) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isOfflineReady) Icons.Rounded.CloudDone else Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        if (isOfflineReady) R.string.discover_recent_subtitle_offline
                        else R.string.discover_recent_subtitle_live
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOfflineReady) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            IconButton(
                onClick = onAddToCollection,
                modifier = Modifier.testTag("discover_recent_add_collection")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddCircleOutline,
                    contentDescription = stringResource(R.string.collection_add_game),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
