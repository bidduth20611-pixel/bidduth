package com.example

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.GoogleAuthHelper
import com.example.data.GoogleSignInResult
import com.example.data.TransactionTypes
import com.example.ui.AddTransactionDialog
import com.example.ui.AppTab
import com.example.ui.BackupRestoreScreen
import com.example.ui.CashMemoReadyDialog
import com.example.ui.CashSaleFormDialog
import com.example.ui.CashSaleScreen
import com.example.ui.CustomerDetailScreen
import com.example.ui.CustomerFormDialog
import com.example.ui.HomeScreen
import com.example.ui.LedgerViewModel
import com.example.ui.ShareIntentEvent
import com.example.ui.ShopProfileScreen
import com.example.ui.StockScreen
import com.example.ui.WelcomeAuthScreen
import com.example.ui.theme.BakirKhataTheme
import com.example.ui.theme.LocalLedgerColors
import com.example.util.BanglaFormatters
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            BakirKhataTheme {
                BakirKhataApp()
            }
        }
    }
}

@Composable
fun BakirKhataApp(
    viewModel: LedgerViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val homeUiState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val detailUiState by viewModel.customerDetailUiState.collectAsStateWithLifecycle()
    val cashSaleUiState by viewModel.cashSaleUiState.collectAsStateWithLifecycle()
    val stockUiState by viewModel.stockUiState.collectAsStateWithLifecycle()
    val backupUiState by viewModel.backupUiState.collectAsStateWithLifecycle()
    val cloudAuthState by viewModel.cloudAuthState.collectAsStateWithLifecycle()
    val showWelcomeScreen by viewModel.showWelcomeScreen.collectAsStateWithLifecycle()
    val cloudRestorePromptMeta by viewModel.cloudRestorePromptMeta.collectAsStateWithLifecycle()
    val selectedCustomerId by viewModel.selectedCustomerId.collectAsStateWithLifecycle()
    val shopProfile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val recentCashSaleForMemo by viewModel.recentCashSaleForMemo.collectAsStateWithLifecycle()

    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showQuickSaleDialog by remember { mutableStateOf(false) }
    var showCashSaleDialog by remember { mutableStateOf(false) }
    var isAuthBusy by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Attempt silent Google Sign-In once on launch for seamless returning auto-backup users
    LaunchedEffect(Unit) {
        val silentUser = GoogleAuthHelper.trySilentSignIn(context)
        if (silentUser != null && showWelcomeScreen) {
            viewModel.onGoogleSignInSuccess(
                displayName = silentUser.displayName,
                email = silentUser.email,
                photoUrl = silentUser.photoUrl?.toString()
            )
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.performBackupToUri(uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareRestoreFromUri(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.shareEvents.collect { event ->
            when (event) {
                is ShareIntentEvent.SendBackupViaGmail -> {
                    launchGmailBackupIntent(
                        context = context,
                        fileUri = event.fileUri,
                        subject = event.subject,
                        body = event.body,
                        onError = {
                            viewModel.showMessage(context.getString(R.string.msg_share_error))
                        }
                    )
                }

                is ShareIntentEvent.SaveBackupToDrive -> {
                    val launchedDrive = launchGoogleDriveBackupIntent(
                        context = context,
                        fileUri = event.fileUri,
                        subject = event.subject
                    )
                    if (!launchedDrive) {
                        createBackupLauncher.launch(BanglaFormatters.defaultBackupFileName())
                    }
                }

                is ShareIntentEvent.ShareReceiptPdf -> {
                    launchSharePdfIntent(
                        context = context,
                        pdfUri = event.pdfUri,
                        title = event.title,
                        onError = {
                            viewModel.showMessage(context.getString(R.string.msg_share_error))
                        }
                    )
                }
            }
        }
    }

    val handleGoogleSignIn: () -> Unit = {
        scope.launch {
            isAuthBusy = true
            when (val result = GoogleAuthHelper.signInInteractive(context)) {
                is GoogleSignInResult.Success -> {
                    viewModel.onGoogleSignInSuccess(
                        displayName = result.user.displayName,
                        email = result.user.email,
                        photoUrl = result.user.photoUrl?.toString()
                    )
                }
                is GoogleSignInResult.Cancelled -> Unit
                is GoogleSignInResult.Error -> {
                    viewModel.showMessage(result.message)
                }
            }
            isAuthBusy = false
        }
    }

    val handleSwitchAccount: () -> Unit = {
        scope.launch {
            isAuthBusy = true
            when (val result = GoogleAuthHelper.switchGoogleAccount(context)) {
                is GoogleSignInResult.Success -> {
                    viewModel.onGoogleSignInSuccess(
                        displayName = result.user.displayName,
                        email = result.user.email,
                        photoUrl = result.user.photoUrl?.toString()
                    )
                }
                is GoogleSignInResult.Cancelled -> {
                    viewModel.onGoogleSignOutDone(returnToWelcome = false)
                }
                is GoogleSignInResult.Error -> {
                    viewModel.showMessage(result.message)
                }
            }
            isAuthBusy = false
        }
    }

    val handleGoogleSignOut: () -> Unit = {
        scope.launch {
            GoogleAuthHelper.signOut(context)
            viewModel.onGoogleSignOutDone(returnToWelcome = true)
        }
    }

    if (showWelcomeScreen) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.surface
                    )
                }
            }
        ) { innerPadding ->
            WelcomeAuthScreen(
                isSigningIn = isAuthBusy,
                onGoogleSignInClick = handleGoogleSignIn,
                onContinueOfflineClick = viewModel::continueOfflineMode,
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    BackHandler(enabled = currentTab != AppTab.KHATA) {
        viewModel.selectTab(AppTab.KHATA)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        val showingFullScreenDetail = !isExpanded && currentTab == AppTab.KHATA && selectedCustomerId != null

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.surface
                    )
                }
            },
            bottomBar = {
                if (!isExpanded && !showingFullScreenDetail) {
                    BakirKhataBottomBar(
                        currentTab = currentTab,
                        lowStockCount = homeUiState.stats.lowStockCount,
                        onTabSelected = viewModel::selectTab
                    )
                }
            }
        ) { innerPadding ->
            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    BakirKhataNavigationRail(
                        currentTab = currentTab,
                        lowStockCount = homeUiState.stats.lowStockCount,
                        onTabSelected = viewModel::selectTab
                    )
                    VerticalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    when (currentTab) {
                        AppTab.KHATA -> {
                            Row(modifier = Modifier.weight(1f)) {
                                HomeScreen(
                                    uiState = homeUiState,
                                    selectedCustomerId = selectedCustomerId,
                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                    onCustomerClick = { viewModel.selectCustomer(it) },
                                    onAddCustomerClick = { showAddCustomerDialog = true },
                                    onOpenStockClick = { viewModel.selectTab(AppTab.STOCK) },
                                    onQuickSaleClick = {
                                        if (homeUiState.allCustomers.isEmpty()) {
                                            showAddCustomerDialog = true
                                        } else {
                                            showQuickSaleDialog = true
                                        }
                                    },
                                    onCashSaleClick = { showCashSaleDialog = true },
                                    onOpenCashSaleTabClick = { viewModel.selectTab(AppTab.CASH_SALE) },
                                    onOpenShopSettingsClick = { viewModel.selectTab(AppTab.SHOP) },
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .fillMaxHeight()
                                )
                                VerticalDivider(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                CustomerDetailScreen(
                                    uiState = detailUiState,
                                    products = stockUiState.allProducts,
                                    shopProfile = shopProfile,
                                    showBackButton = false,
                                    onBack = { viewModel.selectCustomer(null) },
                                    onAddTransaction = { type, amount, dateMillis, note, product, qty ->
                                        val id = selectedCustomerId ?: return@CustomerDetailScreen
                                        viewModel.addTransaction(id, type, amount, dateMillis, note, product, qty)
                                    },
                                    onDeleteTransaction = viewModel::deleteTransaction,
                                    onEditCustomer = viewModel::updateCustomer,
                                    onDeleteCustomer = viewModel::deleteCustomer,
                                    onShareReceiptPdf = viewModel::shareCustomerReceiptPdf,
                                    onShowMessage = viewModel::showMessage,
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .fillMaxHeight()
                                )
                            }
                        }

                        AppTab.CASH_SALE -> {
                            CashSaleScreen(
                                uiState = cashSaleUiState,
                                products = stockUiState.allProducts,
                                shopProfile = shopProfile,
                                onSearchQueryChange = viewModel::onCashSaleSearchQueryChange,
                                onOpenNewCashSaleDialog = { showCashSaleDialog = true },
                                onDeleteCashSale = viewModel::deleteCashSale,
                                onShareCashMemoPdf = viewModel::shareCashMemoPdf,
                                onShowMessage = viewModel::showMessage,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AppTab.STOCK -> {
                            StockScreen(
                                uiState = stockUiState,
                                onSearchQueryChange = viewModel::onProductSearchQueryChange,
                                onAddProduct = viewModel::addProduct,
                                onUpdateProduct = viewModel::updateProduct,
                                onDeleteProduct = viewModel::deleteProduct,
                                onQuickRestock = { viewModel.incrementProductStock(it, 1.0) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AppTab.BACKUP -> {
                            BackupRestoreScreen(
                                uiState = backupUiState,
                                onGoogleSignInClick = handleGoogleSignIn,
                                onGoogleSignOutClick = handleGoogleSignOut,
                                onAutoBackupToggle = viewModel::setAutoBackupEnabled,
                                onCloudBackupNowClick = { viewModel.triggerCloudBackupNow(silent = false) },
                                onCloudRestoreClick = viewModel::prepareRestoreFromCloud,
                                onSendGmailBackupClick = viewModel::sendBackupViaGmail,
                                onSaveDriveBackupClick = viewModel::saveBackupToGoogleDrive,
                                onSaveLocalBackupClick = {
                                    createBackupLauncher.launch(BanglaFormatters.defaultBackupFileName())
                                },
                                onRestoreClick = {
                                    openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onConfirmRestore = { viewModel.confirmPendingRestore() },
                                onCancelRestore = { viewModel.cancelPendingRestore() },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AppTab.SHOP -> {
                            ShopProfileScreen(
                                shopProfile = shopProfile,
                                cloudAuth = cloudAuthState,
                                onSaveProfile = viewModel::saveShopProfile,
                                onGoogleSignInClick = handleGoogleSignIn,
                                onSwitchAccountClick = handleSwitchAccount,
                                onGoogleSignOutClick = handleGoogleSignOut,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showingFullScreenDetail) {
                        CustomerDetailScreen(
                            uiState = detailUiState,
                            products = stockUiState.allProducts,
                            shopProfile = shopProfile,
                            showBackButton = true,
                            onBack = { viewModel.selectCustomer(null) },
                            onAddTransaction = { type, amount, dateMillis, note, product, qty ->
                                val id = selectedCustomerId ?: return@CustomerDetailScreen
                                viewModel.addTransaction(id, type, amount, dateMillis, note, product, qty)
                            },
                            onDeleteTransaction = viewModel::deleteTransaction,
                            onEditCustomer = viewModel::updateCustomer,
                            onDeleteCustomer = viewModel::deleteCustomer,
                            onShareReceiptPdf = viewModel::shareCustomerReceiptPdf,
                            onShowMessage = viewModel::showMessage
                        )
                    } else {
                        when (currentTab) {
                            AppTab.KHATA -> {
                                HomeScreen(
                                    uiState = homeUiState,
                                    selectedCustomerId = null,
                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                    onCustomerClick = { viewModel.selectCustomer(it) },
                                    onAddCustomerClick = { showAddCustomerDialog = true },
                                    onOpenStockClick = { viewModel.selectTab(AppTab.STOCK) },
                                    onQuickSaleClick = {
                                        if (homeUiState.allCustomers.isEmpty()) {
                                            showAddCustomerDialog = true
                                        } else {
                                            showQuickSaleDialog = true
                                        }
                                    },
                                    onCashSaleClick = { showCashSaleDialog = true },
                                    onOpenCashSaleTabClick = { viewModel.selectTab(AppTab.CASH_SALE) },
                                    onOpenShopSettingsClick = { viewModel.selectTab(AppTab.SHOP) }
                                )
                            }

                            AppTab.CASH_SALE -> {
                                CashSaleScreen(
                                    uiState = cashSaleUiState,
                                    products = stockUiState.allProducts,
                                    shopProfile = shopProfile,
                                    onSearchQueryChange = viewModel::onCashSaleSearchQueryChange,
                                    onOpenNewCashSaleDialog = { showCashSaleDialog = true },
                                    onDeleteCashSale = viewModel::deleteCashSale,
                                    onShareCashMemoPdf = viewModel::shareCashMemoPdf,
                                    onShowMessage = viewModel::showMessage
                                )
                            }

                            AppTab.STOCK -> {
                                StockScreen(
                                    uiState = stockUiState,
                                    onSearchQueryChange = viewModel::onProductSearchQueryChange,
                                    onAddProduct = viewModel::addProduct,
                                    onUpdateProduct = viewModel::updateProduct,
                                    onDeleteProduct = viewModel::deleteProduct,
                                    onQuickRestock = { viewModel.incrementProductStock(it, 1.0) }
                                )
                            }

                            AppTab.BACKUP -> {
                                BackupRestoreScreen(
                                    uiState = backupUiState,
                                    onGoogleSignInClick = handleGoogleSignIn,
                                    onGoogleSignOutClick = handleGoogleSignOut,
                                    onAutoBackupToggle = viewModel::setAutoBackupEnabled,
                                    onCloudBackupNowClick = { viewModel.triggerCloudBackupNow(silent = false) },
                                    onCloudRestoreClick = viewModel::prepareRestoreFromCloud,
                                    onSendGmailBackupClick = viewModel::sendBackupViaGmail,
                                    onSaveDriveBackupClick = viewModel::saveBackupToGoogleDrive,
                                    onSaveLocalBackupClick = {
                                        createBackupLauncher.launch(BanglaFormatters.defaultBackupFileName())
                                    },
                                    onRestoreClick = {
                                        openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onConfirmRestore = { viewModel.confirmPendingRestore() },
                                    onCancelRestore = { viewModel.cancelPendingRestore() }
                                )
                            }

                            AppTab.SHOP -> {
                                ShopProfileScreen(
                                    shopProfile = shopProfile,
                                    cloudAuth = cloudAuthState,
                                    onSaveProfile = viewModel::saveShopProfile,
                                    onGoogleSignInClick = handleGoogleSignIn,
                                    onSwitchAccountClick = handleSwitchAccount,
                                    onGoogleSignOutClick = handleGoogleSignOut
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCustomerDialog) {
        CustomerFormDialog(
            initialCustomer = null,
            onDismiss = { showAddCustomerDialog = false },
            onSave = { name, phone, openingDue ->
                viewModel.addCustomer(name, phone, openingDue)
                showAddCustomerDialog = false
            }
        )
    }

    if (showQuickSaleDialog) {
        AddTransactionDialog(
            transactionType = TransactionTypes.CREDIT,
            currentDue = 0.0,
            products = stockUiState.allProducts,
            customers = homeUiState.allCustomers,
            onDismiss = { showQuickSaleDialog = false },
            onSave = { customerId, type, amount, dateMillis, note, product, qty ->
                if (customerId != null) {
                    viewModel.addTransaction(
                        customerId = customerId,
                        type = type,
                        amount = amount,
                        dateMillis = dateMillis,
                        note = note,
                        product = product,
                        quantity = qty
                    )
                    showQuickSaleDialog = false
                }
            }
        )
    }

    if (showCashSaleDialog) {
        CashSaleFormDialog(
            products = stockUiState.allProducts,
            onDismiss = { showCashSaleDialog = false },
            onSave = { product, manualName, qty, unit, buyPrice, sellPrice, total, buyerName, buyerPhone, dateMillis, note ->
                viewModel.addCashSale(
                    product = product,
                    manualProductName = manualName,
                    quantity = qty,
                    unit = unit,
                    unitPurchasePrice = buyPrice,
                    unitSellingPrice = sellPrice,
                    totalAmount = total,
                    customerName = buyerName,
                    customerPhone = buyerPhone,
                    dateMillis = dateMillis,
                    note = note
                )
                showCashSaleDialog = false
            }
        )
    }

    recentCashSaleForMemo?.let { savedSale ->
        CashMemoReadyDialog(
            sale = savedSale,
            shopProfile = shopProfile,
            onDismiss = viewModel::dismissRecentCashSaleMemo,
            onSharePdf = viewModel::shareCashMemoPdf,
            onShowMessage = viewModel::showMessage
        )
    }

    cloudRestorePromptMeta?.let { meta ->
        AlertDialog(
            onDismissRequest = viewModel::dismissCloudRestorePrompt,
            title = {
                Text(
                    text = stringResource(R.string.cloud_backup_found_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column {
                    Text(
                        text = "দোকান: ${meta.shopName}\n" +
                            "• কাস্টমার: ${BanglaFormatters.formatCount(meta.customerCount)} জন\n" +
                            "• পণ্য (স্টক): ${BanglaFormatters.formatCount(meta.productCount)}টি\n" +
                            "• বাকি/জমা লেনদেন: ${BanglaFormatters.formatCount(meta.transactionCount)}টি\n" +
                            "• নগদ বিক্রি: ${BanglaFormatters.formatCount(meta.cashSaleCount)}টি\n" +
                            "• সর্বশেষ ব্যাকআপ: ${BanglaFormatters.formatBanglaRelativeDateTime(meta.lastBackupMillis)}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "আপনি কি আপনার আগের সব হিসাব এখনই এই ফোনে ফিরিয়ে আনতে চান?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::acceptCloudRestorePrompt,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("accept_cloud_restore_prompt_button")
                ) {
                    Text(
                        text = stringResource(R.string.cloud_backup_found_restore_btn),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = viewModel::dismissCloudRestorePrompt,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dismiss_cloud_restore_prompt_button")
                ) {
                    Text(
                        text = stringResource(R.string.cloud_backup_found_keep_local_btn),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }
}

private fun launchGmailBackupIntent(
    context: Context,
    fileUri: Uri,
    subject: String,
    body: String,
    onError: () -> Unit
) {
    val gmailIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        setPackage("com.google.android.gm")
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        putExtra(Intent.EXTRA_STREAM, fileUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    try {
        context.startActivity(gmailIntent)
    } catch (_: ActivityNotFoundException) {
        val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, fileUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            val chooser = Intent.createChooser(fallbackIntent, subject).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            onError()
        }
    }
}

private fun launchGoogleDriveBackupIntent(
    context: Context,
    fileUri: Uri,
    subject: String
): Boolean {
    val driveIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        setPackage("com.google.android.apps.docs")
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_STREAM, fileUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(driveIntent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun launchSharePdfIntent(
    context: Context,
    pdfUri: Uri,
    title: String,
    onError: () -> Unit
) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_STREAM, pdfUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        onError()
    }
}

@Composable
private fun BakirKhataBottomBar(
    currentTab: AppTab,
    lowStockCount: Int,
    onTabSelected: (AppTab) -> Unit
) {
    val ledgerColors = LocalLedgerColors.current

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        windowInsets = WindowInsets.navigationBars
    ) {
        NavigationBarItem(
            selected = currentTab == AppTab.KHATA,
            onClick = { onTabSelected(AppTab.KHATA) },
            modifier = Modifier.testTag("nav_tab_khata"),
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = stringResource(R.string.nav_khata)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.nav_khata),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (currentTab == AppTab.KHATA) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            )
        )

        NavigationBarItem(
            selected = currentTab == AppTab.CASH_SALE,
            onClick = { onTabSelected(AppTab.CASH_SALE) },
            modifier = Modifier.testTag("nav_tab_cash_sale"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.PointOfSale,
                    contentDescription = stringResource(R.string.nav_cash_sale)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.nav_cash_sale),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (currentTab == AppTab.CASH_SALE) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            )
        )

        NavigationBarItem(
            selected = currentTab == AppTab.STOCK,
            onClick = { onTabSelected(AppTab.STOCK) },
            modifier = Modifier.testTag("nav_tab_stock"),
            icon = {
                BadgedBox(
                    badge = {
                        if (lowStockCount > 0) {
                            Badge(
                                containerColor = ledgerColors.creditColor,
                                contentColor = androidx.compose.ui.graphics.Color.White
                            ) {
                                Text(BanglaFormatters.formatCount(lowStockCount))
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = stringResource(R.string.nav_stock)
                    )
                }
            },
            label = {
                Text(
                    text = stringResource(R.string.nav_stock),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (currentTab == AppTab.STOCK) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            )
        )

        NavigationBarItem(
            selected = currentTab == AppTab.BACKUP,
            onClick = { onTabSelected(AppTab.BACKUP) },
            modifier = Modifier.testTag("nav_tab_backup"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Backup,
                    contentDescription = stringResource(R.string.nav_backup)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.nav_backup),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (currentTab == AppTab.BACKUP) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            )
        )

        NavigationBarItem(
            selected = currentTab == AppTab.SHOP,
            onClick = { onTabSelected(AppTab.SHOP) },
            modifier = Modifier.testTag("nav_tab_shop"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = stringResource(R.string.nav_shop)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.nav_shop),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (currentTab == AppTab.SHOP) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            )
        )
    }
}

@Composable
private fun BakirKhataNavigationRail(
    currentTab: AppTab,
    lowStockCount: Int,
    onTabSelected: (AppTab) -> Unit
) {
    val ledgerColors = LocalLedgerColors.current

    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        NavigationRailItem(
            selected = currentTab == AppTab.KHATA,
            onClick = { onTabSelected(AppTab.KHATA) },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = stringResource(R.string.nav_khata)
                )
            },
            label = { Text(stringResource(R.string.nav_khata)) }
        )

        NavigationRailItem(
            selected = currentTab == AppTab.CASH_SALE,
            onClick = { onTabSelected(AppTab.CASH_SALE) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.PointOfSale,
                    contentDescription = stringResource(R.string.nav_cash_sale)
                )
            },
            label = { Text(stringResource(R.string.nav_cash_sale)) }
        )

        NavigationRailItem(
            selected = currentTab == AppTab.STOCK,
            onClick = { onTabSelected(AppTab.STOCK) },
            icon = {
                BadgedBox(
                    badge = {
                        if (lowStockCount > 0) {
                            Badge(
                                containerColor = ledgerColors.creditColor,
                                contentColor = androidx.compose.ui.graphics.Color.White
                            ) {
                                Text(BanglaFormatters.formatCount(lowStockCount))
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = stringResource(R.string.nav_stock)
                    )
                }
            },
            label = { Text(stringResource(R.string.nav_stock)) }
        )

        NavigationRailItem(
            selected = currentTab == AppTab.BACKUP,
            onClick = { onTabSelected(AppTab.BACKUP) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Backup,
                    contentDescription = stringResource(R.string.nav_backup)
                )
            },
            label = { Text(stringResource(R.string.nav_backup)) }
        )

        NavigationRailItem(
            selected = currentTab == AppTab.SHOP,
            onClick = { onTabSelected(AppTab.SHOP) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = stringResource(R.string.nav_shop)
                )
            },
            label = { Text(stringResource(R.string.nav_shop)) }
        )
    }
}
