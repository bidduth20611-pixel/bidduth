package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ProductEntity
import com.example.data.ProductUnits
import com.example.ui.theme.LocalLedgerColors
import com.example.util.BanglaFormatters

@Composable
fun StockScreen(
    uiState: StockUiState,
    onSearchQueryChange: (String) -> Unit,
    onAddProduct: (name: String, purchase: Double, selling: Double, stock: Double, unit: String, threshold: Double) -> Unit,
    onUpdateProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (Long) -> Unit,
    onQuickRestock: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .height(58.dp)
                    .testTag("add_product_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.AddBox,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.add_product_button),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            item(key = "stock_header") {
                StockHeaderHero(uiState = uiState)
            }

            item(key = "stock_search") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("product_search_input"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_products_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    trailingIcon = {
                        AnimatedVisibility(visible = uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_product_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.clear_search_cd)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            if (!uiState.isLoading && uiState.products.isEmpty()) {
                item(key = "empty_products") {
                    EmptyStockCard(
                        isSearching = uiState.searchQuery.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else {
                items(
                    items = uiState.products,
                    key = { it.id }
                ) { product ->
                    ProductInventoryCard(
                        product = product,
                        onEditClick = { editingProduct = product },
                        onDeleteClick = { deletingProduct = product },
                        onQuickRestock = { onQuickRestock(product.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        ProductFormDialog(
            initialProduct = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, purchase, selling, stock, unit, threshold ->
                onAddProduct(name, purchase, selling, stock, unit, threshold)
                showAddDialog = false
            }
        )
    }

    editingProduct?.let { product ->
        ProductFormDialog(
            initialProduct = product,
            onDismiss = { editingProduct = null },
            onSave = { name, purchase, selling, stock, unit, threshold ->
                onUpdateProduct(
                    product.copy(
                        name = name,
                        purchasePrice = purchase,
                        sellingPrice = selling,
                        stockQuantity = stock,
                        unit = unit,
                        lowStockThreshold = threshold
                    )
                )
                editingProduct = null
            }
        )
    }

    deletingProduct?.let { product ->
        ConfirmDangerDialog(
            title = stringResource(R.string.confirm_delete_product_title),
            message = stringResource(R.string.confirm_delete_product_msg),
            confirmLabel = stringResource(R.string.delete_button),
            onConfirm = {
                onDeleteProduct(product.id)
                deletingProduct = null
            },
            onDismiss = { deletingProduct = null }
        )
    }
}

@Composable
private fun StockHeaderHero(uiState: StockUiState) {
    val ledgerColors = LocalLedgerColors.current
    val gradient = Brush.verticalGradient(
        colors = listOf(
            ledgerColors.headerGradientStart,
            ledgerColors.headerGradientEnd
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = gradient,
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.stock_screen_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.stock_screen_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.total_stock_value_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = BanglaFormatters.formatTaka(uiState.totalStockValue),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("stock_screen_total_value")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.total_products_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${BanglaFormatters.formatCount(uiState.allProducts.size)}টি",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        color = if (uiState.lowStockCount > 0) {
                            ledgerColors.creditContainer
                        } else {
                            ledgerColors.paymentContainer
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.low_stock_count_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (uiState.lowStockCount > 0) {
                                    ledgerColors.creditColor
                                } else {
                                    ledgerColors.paymentColor
                                }
                            )
                            Text(
                                text = "${BanglaFormatters.formatCount(uiState.lowStockCount)}টি",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (uiState.lowStockCount > 0) {
                                    ledgerColors.creditColor
                                } else {
                                    ledgerColors.paymentColor
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductInventoryCard(
    product: ProductEntity,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onQuickRestock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val isLow = product.isLowStock
    val isOut = product.isOutOfStock

    Card(
        modifier = modifier.testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isLow) 1.5.dp else 1.dp,
            color = if (isLow) ledgerColors.creditBorder else ledgerColors.cardBorder
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            // Top Row: Product Name + Stock Badge + Action icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (isLow) ledgerColors.creditContainer else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.current_stock_label)}: ${BanglaFormatters.formatQuantity(product.stockQuantity)} ${product.unit}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isLow) ledgerColors.creditColor else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }

                        if (isLow) {
                            Surface(
                                color = ledgerColors.creditColor,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = if (isOut) {
                                            stringResource(R.string.out_of_stock_badge)
                                        } else {
                                            stringResource(R.string.low_stock_badge)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onQuickRestock,
                    modifier = Modifier.testTag("restock_product_${product.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.restock_plus_one_cd),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_product_${product.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.edit_product_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_product_${product.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_product_cd),
                        tint = ledgerColors.creditColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Price & Profit Breakdown Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ProductMetricColumn(
                    label = stringResource(R.string.purchase_price_label),
                    value = BanglaFormatters.formatTaka(product.purchasePrice),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                ProductMetricColumn(
                    label = stringResource(R.string.selling_price_label),
                    value = BanglaFormatters.formatTaka(product.sellingPrice),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                ProductMetricColumn(
                    label = "${stringResource(R.string.profit_badge_prefix)}/${product.unit}",
                    value = BanglaFormatters.formatTaka(product.profitPerUnit),
                    valueColor = if (product.profitPerUnit >= 0.0) {
                        ledgerColors.paymentColor
                    } else {
                        ledgerColors.creditColor
                    },
                    modifier = Modifier.weight(1f)
                )
                ProductMetricColumn(
                    label = stringResource(R.string.stock_value_label),
                    value = BanglaFormatters.formatTaka(product.stockValue),
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProductMetricColumn(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyStockCard(
    isSearching: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ledger_empty_1797514614216),
                contentDescription = stringResource(R.string.no_products_title),
                modifier = Modifier
                    .size(width = 176.dp, height = 132.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.no_products_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isSearching) {
                    stringResource(R.string.no_products_search_desc)
                } else {
                    stringResource(R.string.no_products_empty_desc)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductFormDialog(
    initialProduct: ProductEntity?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Double,
        unit: String,
        lowStockThreshold: Double
    ) -> Unit
) {
    val isEditing = initialProduct != null
    val ledgerColors = LocalLedgerColors.current

    var name by remember { mutableStateOf(initialProduct?.name ?: "") }
    var purchaseText by remember {
        mutableStateOf(initialProduct?.let { BanglaFormatters.formatInputNumber(it.purchasePrice) } ?: "")
    }
    var sellingText by remember {
        mutableStateOf(initialProduct?.let { BanglaFormatters.formatInputNumber(it.sellingPrice) } ?: "")
    }
    var stockText by remember {
        mutableStateOf(initialProduct?.let { BanglaFormatters.formatInputNumber(it.stockQuantity) } ?: "")
    }
    var thresholdText by remember {
        mutableStateOf(
            initialProduct?.let { BanglaFormatters.formatInputNumber(it.lowStockThreshold) }
                ?: BanglaFormatters.toBanglaDigits("5")
        )
    }
    var selectedUnit by remember { mutableStateOf(initialProduct?.unit ?: ProductUnits.ALL.first()) }

    var nameError by remember { mutableStateOf(false) }
    var purchaseError by remember { mutableStateOf(false) }
    var sellingError by remember { mutableStateOf(false) }
    var stockError by remember { mutableStateOf(false) }

    val parsedPurchasePreview = BanglaFormatters.parseNonNegativeNumber(purchaseText)
    val parsedSellingPreview = BanglaFormatters.parseNonNegativeNumber(sellingText)
    val liveUnitProfit = if (parsedPurchasePreview != null && parsedSellingPreview != null) {
        parsedSellingPreview - parsedPurchasePreview
    } else null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Text(
                        text = if (isEditing) {
                            stringResource(R.string.edit_product_title)
                        } else {
                            stringResource(R.string.add_product_title)
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            nameError = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_name_input"),
                        label = { Text(stringResource(R.string.product_name_label)) },
                        placeholder = { Text(stringResource(R.string.product_name_hint)) },
                        isError = nameError,
                        supportingText = if (nameError) {
                            { Text(stringResource(R.string.error_product_name_required)) }
                        } else null,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Unit Selector Chips
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.product_unit_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProductUnits.ALL.forEach { unit ->
                                val isSelected = selectedUnit == unit
                                Surface(
                                    onClick = { selectedUnit = unit },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = unit,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Purchase Price & Selling Price Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = purchaseText,
                            onValueChange = {
                                purchaseText = it
                                purchaseError = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_purchase_price_input"),
                            label = { Text("${stringResource(R.string.purchase_price_label)} *") },
                            prefix = { Text("৳ ") },
                            isError = purchaseError,
                            supportingText = if (purchaseError) {
                                { Text(stringResource(R.string.error_price_invalid)) }
                            } else null,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp)
                        )

                        OutlinedTextField(
                            value = sellingText,
                            onValueChange = {
                                sellingText = it
                                sellingError = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_selling_price_input"),
                            label = { Text("${stringResource(R.string.selling_price_label)} *") },
                            prefix = { Text("৳ ") },
                            isError = sellingError,
                            supportingText = if (sellingError) {
                                { Text(stringResource(R.string.error_price_invalid)) }
                            } else null,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    // Live Unit Profit Preview
                    if (liveUnitProfit != null) {
                        Surface(
                            color = if (liveUnitProfit >= 0.0) {
                                ledgerColors.paymentContainer
                            } else {
                                ledgerColors.creditContainer
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${stringResource(R.string.profit_per_unit_label)} ($selectedUnit)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = BanglaFormatters.formatTaka(liveUnitProfit),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (liveUnitProfit >= 0.0) {
                                        ledgerColors.paymentColor
                                    } else {
                                        ledgerColors.creditColor
                                    }
                                )
                            }
                        }
                    }

                    // Stock Quantity & Low-Stock Threshold
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = {
                                stockText = it
                                stockError = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_stock_input"),
                            label = { Text("${stringResource(R.string.current_stock_label)} *") },
                            suffix = { Text(selectedUnit) },
                            isError = stockError,
                            supportingText = if (stockError) {
                                { Text(stringResource(R.string.error_stock_invalid)) }
                            } else null,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp)
                        )

                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { thresholdText = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_threshold_input"),
                            label = { Text(stringResource(R.string.low_stock_limit_label)) },
                            suffix = { Text(selectedUnit) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cancel_button),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Button(
                            onClick = {
                                val cleanName = name.trim()
                                val purchase = BanglaFormatters.parseNonNegativeNumber(purchaseText)
                                val selling = BanglaFormatters.parseNonNegativeNumber(sellingText)
                                val stock = BanglaFormatters.parseNonNegativeNumber(stockText)
                                val threshold = BanglaFormatters.parseNonNegativeNumber(thresholdText) ?: 5.0

                                nameError = cleanName.isEmpty()
                                purchaseError = purchase == null
                                sellingError = selling == null
                                stockError = stock == null

                                if (!nameError && !purchaseError && !sellingError && !stockError) {
                                    onSave(
                                        cleanName,
                                        purchase!!,
                                        selling!!,
                                        stock!!,
                                        selectedUnit,
                                        threshold
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(56.dp)
                                .testTag("save_product_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.save_button),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
