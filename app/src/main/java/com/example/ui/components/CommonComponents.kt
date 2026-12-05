package com.example.ui.components

import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameCollectionRepository
import com.example.domain.GameCollectionStatus
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator

@StringRes
fun GameCollectionStatus.labelRes(): Int = when (this) {
    GameCollectionStatus.TO_BUY -> R.string.collection_status_to_buy
    GameCollectionStatus.WAITING_DEAL -> R.string.collection_status_waiting_deal
    GameCollectionStatus.PLAYING -> R.string.collection_status_playing
    GameCollectionStatus.COMPLETED -> R.string.collection_status_completed
}

fun GameCollectionStatus.icon(): ImageVector = when (this) {
    GameCollectionStatus.TO_BUY -> Icons.Rounded.ShoppingBag
    GameCollectionStatus.WAITING_DEAL -> Icons.Rounded.LocalOffer
    GameCollectionStatus.PLAYING -> Icons.Rounded.SportsEsports
    GameCollectionStatus.COMPLETED -> Icons.Rounded.CheckCircle
}

@Composable
fun RadarAppLogo(
    sizeDp: Int = 40,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(sizeDp.dp),
        shape = RoundedCornerShape((sizeDp * 0.3f).dp),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.secondary
                )
            )
        ),
        shadowElevation = 6.dp,
        color = Color(0xFF0A0C14)
    ) {
        Image(
            painter = painterResource(id = R.drawable.eshop_radar_vibrant_icon),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.clip(RoundedCornerShape((sizeDp * 0.3f).dp))
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    )
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(18.dp))
                action()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionGameDialog(
    isEditMode: Boolean = false,
    initialTitle: String = "",
    initialUrl: String = "",
    initialStatus: GameCollectionStatus = GameCollectionStatus.TO_BUY,
    initialNotedPrice: Double? = null,
    initialTargetBudget: Double? = null,
    initialIsPriceTracked: Boolean = false,
    currency: SupportedCurrency = SupportedCurrency.TRY,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (
        title: String,
        url: String?,
        status: GameCollectionStatus,
        notedPrice: Double?,
        targetBudget: Double?,
        isPriceTracked: Boolean
    ) -> Unit
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var url by rememberSaveable { mutableStateOf(initialUrl) }
    var selectedStatusKey by rememberSaveable { mutableStateOf(initialStatus.storageKey) }
    var notedPriceText by rememberSaveable {
        mutableStateOf(initialNotedPrice?.let { GameCollectionRepository.formatAmount(it) } ?: "")
    }
    var targetBudgetText by rememberSaveable {
        mutableStateOf(initialTargetBudget?.let { GameCollectionRepository.formatAmount(it) } ?: "")
    }
    var isPriceTracked by rememberSaveable { mutableStateOf(initialIsPriceTracked) }

    var showNameError by rememberSaveable { mutableStateOf(false) }
    var showUrlError by rememberSaveable { mutableStateOf(false) }
    var showNotedPriceError by rememberSaveable { mutableStateOf(false) }
    var showBudgetError by rememberSaveable { mutableStateOf(false) }

    val selectedStatus = GameCollectionStatus.fromKey(selectedStatusKey)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(
                    if (isEditMode) R.string.collection_dialog_edit_title
                    else R.string.collection_dialog_add_title
                ),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (showNameError && it.isNotBlank()) showNameError = false
                    },
                    label = { Text(stringResource(R.string.collection_field_title_label)) },
                    placeholder = { Text(stringResource(R.string.collection_field_title_placeholder)) },
                    singleLine = true,
                    isError = showNameError,
                    supportingText = if (showNameError) {
                        { Text(stringResource(R.string.collection_error_title_required)) }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.collection_field_status_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GameCollectionStatus.entries.forEach { status ->
                            FilterChip(
                                selected = selectedStatus == status,
                                onClick = { selectedStatusKey = status.storageKey },
                                leadingIcon = {
                                    Icon(
                                        imageVector = status.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(stringResource(status.labelRes())) },
                                modifier = Modifier.testTag("collection_status_choice_${status.name.lowercase()}")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = notedPriceText,
                        onValueChange = {
                            notedPriceText = it
                            if (showNotedPriceError) showNotedPriceError = false
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.collection_field_noted_price_label,
                                    currency.code
                                )
                            )
                        },
                        placeholder = { Text(stringResource(R.string.collection_field_noted_price_placeholder)) },
                        singleLine = true,
                        isError = showNotedPriceError,
                        supportingText = if (showNotedPriceError) {
                            { Text(stringResource(R.string.collection_error_amount_invalid)) }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("collection_noted_price_input")
                    )

                    OutlinedTextField(
                        value = targetBudgetText,
                        onValueChange = {
                            targetBudgetText = it
                            if (showBudgetError) showBudgetError = false
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.collection_field_target_budget_label,
                                    currency.code
                                )
                            )
                        },
                        placeholder = { Text(stringResource(R.string.collection_field_target_budget_placeholder)) },
                        singleLine = true,
                        isError = showBudgetError,
                        supportingText = if (showBudgetError) {
                            { Text(stringResource(R.string.collection_error_amount_invalid)) }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("collection_target_budget_input")
                    )
                }

                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        if (showUrlError) showUrlError = false
                    },
                    label = { Text(stringResource(R.string.collection_field_url_label)) },
                    placeholder = { Text(stringResource(R.string.collection_field_url_placeholder)) },
                    singleLine = true,
                    isError = showUrlError,
                    supportingText = if (showUrlError) {
                        { Text(stringResource(R.string.collection_error_url_invalid)) }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_url_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isPriceTracked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { isPriceTracked = !isPriceTracked }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.collection_track_switch_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.collection_track_switch_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = isPriceTracked,
                            onCheckedChange = { isPriceTracked = it },
                            modifier = Modifier.testTag("collection_dialog_track_switch")
                        )
                    }
                }

                if (isEditMode && onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .align(Alignment.Start)
                            .testTag("collection_dialog_delete_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_remove_from_collection),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    val validUrl = UrlSafetyValidator.isValidOptionalUserUrl(url)
                    val validNoted = UrlSafetyValidator.isValidOptionalTargetPrice(notedPriceText)
                    val validBudget = UrlSafetyValidator.isValidOptionalTargetPrice(targetBudgetText)
                    showNameError = trimmedTitle.isEmpty()
                    showUrlError = !validUrl
                    showNotedPriceError = !validNoted
                    showBudgetError = !validBudget
                    if (!showNameError && !showUrlError && !showNotedPriceError && !showBudgetError) {
                        onConfirm(
                            trimmedTitle,
                            UrlSafetyValidator.normalizeOptionalUrl(url),
                            selectedStatus,
                            UrlSafetyValidator.parseOptionalTargetPrice(notedPriceText),
                            UrlSafetyValidator.parseOptionalTargetPrice(targetBudgetText),
                            isPriceTracked
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("collection_save_button")
            ) {
                Text(
                    stringResource(
                        if (isEditMode) R.string.action_update else R.string.action_save
                    )
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("collection_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun QuickPriceUpdateDialog(
    gameTitle: String,
    initialNotedPrice: Double?,
    initialTargetBudget: Double?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (notedPrice: Double?, targetBudget: Double?) -> Unit
) {
    var notedPriceText by rememberSaveable {
        mutableStateOf(initialNotedPrice?.let { GameCollectionRepository.formatAmount(it) } ?: "")
    }
    var targetBudgetText by rememberSaveable {
        mutableStateOf(initialTargetBudget?.let { GameCollectionRepository.formatAmount(it) } ?: "")
    }
    var showNotedError by rememberSaveable { mutableStateOf(false) }
    var showBudgetError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.collection_quick_price_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = gameTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = notedPriceText,
                    onValueChange = {
                        notedPriceText = it
                        if (showNotedError) showNotedError = false
                    },
                    label = { Text(stringResource(R.string.collection_field_noted_price_label, currencyCode)) },
                    placeholder = { Text(stringResource(R.string.collection_field_noted_price_placeholder)) },
                    singleLine = true,
                    isError = showNotedError,
                    supportingText = if (showNotedError) {
                        { Text(stringResource(R.string.collection_error_amount_invalid)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_price_noted_input")
                )
                OutlinedTextField(
                    value = targetBudgetText,
                    onValueChange = {
                        targetBudgetText = it
                        if (showBudgetError) showBudgetError = false
                    },
                    label = { Text(stringResource(R.string.collection_field_target_budget_label, currencyCode)) },
                    placeholder = { Text(stringResource(R.string.collection_field_target_budget_placeholder)) },
                    singleLine = true,
                    isError = showBudgetError,
                    supportingText = if (showBudgetError) {
                        { Text(stringResource(R.string.collection_error_amount_invalid)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_price_budget_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validNoted = UrlSafetyValidator.isValidOptionalTargetPrice(notedPriceText)
                    val validBudget = UrlSafetyValidator.isValidOptionalTargetPrice(targetBudgetText)
                    showNotedError = !validNoted
                    showBudgetError = !validBudget
                    if (validNoted && validBudget) {
                        onSave(
                            UrlSafetyValidator.parseOptionalTargetPrice(notedPriceText),
                            UrlSafetyValidator.parseOptionalTargetPrice(targetBudgetText)
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("quick_price_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("quick_price_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun MonthlyBudgetDialog(
    initialBudget: Double?,
    currency: SupportedCurrency,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit
) {
    var budgetText by rememberSaveable {
        mutableStateOf(initialBudget?.let { GameCollectionRepository.formatAmount(it) } ?: "")
    }
    var showError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.budget_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.budget_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = {
                        budgetText = it
                        if (showError) showError = false
                    },
                    label = {
                        Text(stringResource(R.string.budget_dialog_input_label, currency.code))
                    },
                    placeholder = { Text(stringResource(R.string.budget_dialog_input_placeholder)) },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.collection_error_amount_invalid)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )
                if (initialBudget != null) {
                    TextButton(
                        onClick = { onSave(null) },
                        modifier = Modifier.testTag("budget_limit_clear_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_clear),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = budgetText.trim()
                    if (trimmed.isEmpty()) {
                        onSave(null)
                        return@Button
                    }
                    val parsed = UrlSafetyValidator.parseOptionalTargetPrice(trimmed)
                    if (parsed == null) {
                        showError = true
                    } else {
                        onSave(parsed)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("budget_limit_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyPickerBottomSheet(
    selectedCurrency: SupportedCurrency,
    onSelectCurrency: (SupportedCurrency) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_currency_label),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(SupportedCurrency.entries) { currency ->
                    val selected = currency == selectedCurrency
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectCurrency(currency)
                                onDismiss()
                            }
                            .testTag("currency_choice_${currency.code}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currency.code,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.width(52.dp)
                            )
                            Text(
                                text = "${currency.displayName} (${currency.symbol})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor
            )
        }
    }
}
