package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CustomerSummary
import com.example.data.ProductEntity
import com.example.data.TransactionTypes
import com.example.ui.theme.LocalLedgerColors
import com.example.util.BanglaFormatters

@Composable
fun CustomerFormDialog(
    initialCustomer: CustomerSummary? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, openingDue: Double?) -> Unit
) {
    val isEditing = initialCustomer != null
    var name by remember { mutableStateOf(initialCustomer?.name ?: "") }
    var phone by remember { mutableStateOf(initialCustomer?.phone ?: "") }
    var openingDueText by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }
    var phoneError by remember { mutableStateOf(false) }
    var dueError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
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
                            stringResource(R.string.edit_customer_title)
                        } else {
                            stringResource(R.string.add_customer_title)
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
                            .testTag("customer_name_input"),
                        label = { Text(stringResource(R.string.customer_name_label)) },
                        placeholder = { Text(stringResource(R.string.customer_name_hint)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Person, contentDescription = null)
                        },
                        isError = nameError,
                        supportingText = if (nameError) {
                            { Text(stringResource(R.string.error_name_required)) }
                        } else null,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            phoneError = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_phone_input"),
                        label = { Text(stringResource(R.string.customer_phone_label)) },
                        placeholder = { Text(stringResource(R.string.customer_phone_hint)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Phone, contentDescription = null)
                        },
                        isError = phoneError,
                        supportingText = if (phoneError) {
                            { Text(stringResource(R.string.error_phone_required)) }
                        } else null,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = if (isEditing) ImeAction.Done else ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    if (!isEditing) {
                        OutlinedTextField(
                            value = openingDueText,
                            onValueChange = {
                                openingDueText = it
                                dueError = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("opening_due_input"),
                            label = { Text(stringResource(R.string.opening_due_label)) },
                            placeholder = { Text(stringResource(R.string.opening_due_hint)) },
                            prefix = {
                                Text(
                                    text = "৳ ",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            },
                            isError = dueError,
                            supportingText = if (dueError) {
                                { Text(stringResource(R.string.error_amount_invalid)) }
                            } else null,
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
                                .height(56.dp)
                                .testTag("cancel_customer_dialog_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cancel_button),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Button(
                            onClick = {
                                val trimmedName = name.trim()
                                val trimmedPhone = phone.trim()
                                val parsedDue = if (openingDueText.isBlank()) {
                                    null
                                } else {
                                    BanglaFormatters.parseTakaAmount(openingDueText)
                                }

                                nameError = trimmedName.isEmpty()
                                phoneError = trimmedPhone.isEmpty()
                                dueError = !isEditing && openingDueText.isNotBlank() && parsedDue == null

                                if (!nameError && !phoneError && !dueError) {
                                    onSave(trimmedName, trimmedPhone, parsedDue)
                                }
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(56.dp)
                                .testTag("save_customer_button"),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionDialog(
    transactionType: String,
    currentDue: Double,
    products: List<ProductEntity>,
    customers: List<CustomerSummary>? = null, // Non-null for Quick Sale/Credit Entry from Home
    onDismiss: () -> Unit,
    onSave: (
        customerId: Long?,
        type: String,
        amount: Double,
        dateMillis: Long,
        note: String,
        product: ProductEntity?,
        quantity: Double?
    ) -> Unit
) {
    val ledgerColors = LocalLedgerColors.current
    val isQuickMode = customers != null

    var activeType by remember { mutableStateOf(transactionType) }
    val isCredit = activeType == TransactionTypes.CREDIT
    val accentColor = if (isCredit) ledgerColors.creditColor else ledgerColors.paymentColor

    var selectedCustomer by remember { mutableStateOf(customers?.firstOrNull()) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var customerError by remember { mutableStateOf(false) }

    var selectedProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductPicker by remember { mutableStateOf(false) }
    var quantityText by remember { mutableStateOf(BanglaFormatters.toBanglaDigits("1")) }

    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var amountError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val effectiveDue = if (isQuickMode) (selectedCustomer?.totalDue ?: 0.0) else currentDue
    val parsedQty = BanglaFormatters.parseTakaAmount(quantityText)
    val parsedAmount = BanglaFormatters.parseTakaAmount(amountText)

    val estimatedProfit = if (isCredit && selectedProduct != null && parsedQty != null && parsedAmount != null) {
        parsedAmount - (selectedProduct!!.purchasePrice * parsedQty)
    } else null

    val exceedsStock = isCredit && selectedProduct != null && parsedQty != null &&
        parsedQty > selectedProduct!!.stockQuantity + 0.0001

    fun recalcFromProduct(product: ProductEntity, qty: Double) {
        val total = product.sellingPrice * qty
        amountText = BanglaFormatters.formatInputNumber(total)
        amountError = false
    }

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
                // Header Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(accentColor)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isCredit) Icons.Rounded.AddCircle else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isQuickMode) {
                            stringResource(R.string.quick_sale_title)
                        } else if (isCredit) {
                            stringResource(R.string.action_give_credit)
                        } else {
                            stringResource(R.string.action_receive_payment)
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Quick Mode: Toggle Credit vs Payment + Customer Selector
                    if (isQuickMode && customers != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = { activeType = TransactionTypes.CREDIT },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCredit) ledgerColors.creditColor else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isCredit) Color.White else MaterialTheme.colorScheme.onSurface
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(R.string.action_give_credit),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    activeType = TransactionTypes.PAYMENT
                                    selectedProduct = null
                                    showProductPicker = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (!isCredit) ledgerColors.paymentColor else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (!isCredit) Color.White else MaterialTheme.colorScheme.onSurface
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(R.string.action_receive_payment),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }

                        // Customer Selector
                        Surface(
                            onClick = { showCustomerPicker = !showCustomerPicker },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("quick_select_customer_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.2.dp,
                                if (customerError) ledgerColors.creditColor else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.select_customer_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = selectedCustomer?.name ?: stringResource(R.string.error_customer_required),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (showCustomerPicker) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }

                        AnimatedVisibility(visible = showCustomerPicker) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    customers.forEachIndexed { idx, cust ->
                                        Surface(
                                            onClick = {
                                                selectedCustomer = cust
                                                customerError = false
                                                showCustomerPicker = false
                                            },
                                            color = if (selectedCustomer?.id == cust.id) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                Color.Transparent
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = cust.name,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = BanglaFormatters.formatTaka(cust.totalDue),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = ledgerColors.creditColor
                                                )
                                            }
                                        }
                                        if (idx < customers.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Auto Stock Selection for Credit / Sale
                    if (isCredit && products.isNotEmpty()) {
                        Surface(
                            onClick = { showProductPicker = !showProductPicker },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .testTag("select_stock_product_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selectedProduct != null) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                1.2.dp,
                                if (selectedProduct != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.select_product_optional),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = selectedProduct?.let {
                                                "${it.name} (${BanglaFormatters.formatTaka(it.sellingPrice)}/${it.unit})"
                                            } ?: stringResource(R.string.no_product_selected),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (selectedProduct != null) {
                                    IconButton(
                                        onClick = {
                                            selectedProduct = null
                                            showProductPicker = false
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.clear_product_selection)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (showProductPicker) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showProductPicker) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 210.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    products.forEachIndexed { idx, prod ->
                                        Surface(
                                            onClick = {
                                                selectedProduct = prod
                                                showProductPicker = false
                                                val qty = BanglaFormatters.parseTakaAmount(quantityText) ?: 1.0
                                                quantityText = BanglaFormatters.formatInputNumber(qty)
                                                recalcFromProduct(prod, qty)
                                            },
                                            color = if (selectedProduct?.id == prod.id) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                Color.Transparent
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 54.dp)
                                                .testTag("pick_product_${prod.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = prod.name,
                                                        style = MaterialTheme.typography.bodyLarge.copy(
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${stringResource(R.string.stock_available_label)}: ${BanglaFormatters.formatQuantity(prod.stockQuantity)} ${prod.unit}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (prod.isLowStock) {
                                                            ledgerColors.creditColor
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        }
                                                    )
                                                }
                                                Text(
                                                    text = "${BanglaFormatters.formatTaka(prod.sellingPrice)}/${prod.unit}",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        if (idx < products.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        }
                                    }
                                }
                            }
                        }

                        // Quantity Stepper + Live Profit Banner when a Product is selected
                        selectedProduct?.let { prod ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${stringResource(R.string.quantity_sold_label)} (${prod.unit})",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Text(
                                            text = "${stringResource(R.string.stock_available_label)}: ${BanglaFormatters.formatQuantity(prod.stockQuantity)} ${prod.unit}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            onClick = {
                                                val current = BanglaFormatters.parseTakaAmount(quantityText) ?: 1.0
                                                val next = maxOf(0.5, current - 1.0)
                                                quantityText = BanglaFormatters.formatInputNumber(next)
                                                recalcFromProduct(prod, next)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.size(52.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Remove,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = quantityText,
                                            onValueChange = { input ->
                                                quantityText = input
                                                val qty = BanglaFormatters.parseTakaAmount(input)
                                                if (qty != null) {
                                                    recalcFromProduct(prod, qty)
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("sale_quantity_input"),
                                            singleLine = true,
                                            suffix = { Text(prod.unit) },
                                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Decimal,
                                                imeAction = ImeAction.Next
                                            ),
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        Surface(
                                            onClick = {
                                                val current = BanglaFormatters.parseTakaAmount(quantityText) ?: 0.0
                                                val next = current + 1.0
                                                quantityText = BanglaFormatters.formatInputNumber(next)
                                                recalcFromProduct(prod, next)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(52.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    tint = Color.White
                                                )
                                            }
                                        }
                                    }

                                    if (exceedsStock) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = ledgerColors.creditColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.stock_exceeded_warning),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ledgerColors.creditColor
                                            )
                                        }
                                    }

                                    if (estimatedProfit != null) {
                                        Surface(
                                            color = ledgerColors.paymentContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.estimated_profit_label),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = BanglaFormatters.formatTaka(estimatedProfit),
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = ledgerColors.paymentColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Amount Input
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            amountError = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transaction_amount_input"),
                        label = { Text(stringResource(R.string.amount_label)) },
                        placeholder = { Text(stringResource(R.string.amount_hint)) },
                        prefix = {
                            Text(
                                text = "৳ ",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accentColor
                            )
                        },
                        isError = amountError,
                        supportingText = if (amountError) {
                            { Text(stringResource(R.string.error_amount_invalid)) }
                        } else null,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Quick Amount Buttons (when not using auto product calc)
                    if (selectedProduct == null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val quickAmounts = listOf(100.0, 200.0, 500.0, 1000.0)
                            quickAmounts.forEach { preset ->
                                Surface(
                                    onClick = {
                                        val current = BanglaFormatters.parseTakaAmount(amountText) ?: 0.0
                                        val next = current + preset
                                        amountText = BanglaFormatters.formatInputNumber(next)
                                        amountError = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = "+${BanglaFormatters.formatTaka(preset, includeSymbol = false)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            if (!isCredit && effectiveDue > 0.004) {
                                Surface(
                                    onClick = {
                                        amountText = BanglaFormatters.formatInputNumber(effectiveDue)
                                        amountError = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = ledgerColors.paymentContainer,
                                    border = BorderStroke(1.dp, ledgerColors.paymentBorder),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("pay_full_due_chip")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = "${stringResource(R.string.pay_full_due)} (${BanglaFormatters.formatTaka(effectiveDue)})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ledgerColors.paymentColor
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Date Picker Row
                    Surface(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("pick_date_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.date_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = BanglaFormatters.formatBanglaDateFull(selectedDateMillis),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.pick_date_action),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Note Input
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transaction_note_input"),
                        label = { Text(stringResource(R.string.note_label)) },
                        placeholder = {
                            Text(
                                if (isCredit) {
                                    stringResource(R.string.note_credit_hint)
                                } else {
                                    stringResource(R.string.note_payment_hint)
                                }
                            )
                        },
                        maxLines = 3,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("cancel_transaction_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cancel_button),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Button(
                            onClick = {
                                val parsed = BanglaFormatters.parseTakaAmount(amountText)
                                val missingCustomer = isQuickMode && selectedCustomer == null
                                customerError = missingCustomer
                                amountError = parsed == null
                                if (!missingCustomer && parsed != null) {
                                    onSave(
                                        selectedCustomer?.id,
                                        activeType,
                                        parsed,
                                        selectedDateMillis,
                                        noteText.trim(),
                                        if (isCredit) selectedProduct else null,
                                        if (isCredit && selectedProduct != null) parsedQty else null
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .height(56.dp)
                                .testTag("save_transaction_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            )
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            selectedDateMillis = picked
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.confirm_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(
                        text = stringResource(R.string.cancel_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun ConfirmDangerDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalLedgerColors.current.creditColor,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_danger_button")
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("dismiss_danger_button")
            ) {
                Text(
                    text = stringResource(R.string.cancel_button),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}
