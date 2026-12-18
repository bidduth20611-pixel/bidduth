package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppDatabase
import com.example.data.BackupPayload
import com.example.data.CashSaleEntity
import com.example.data.CloudBackupMeta
import com.example.data.CloudBackupRepository
import com.example.data.CustomerSummary
import com.example.data.HomeDashboardStats
import com.example.data.LedgerRepository
import com.example.data.ProductEntity
import com.example.data.ShopProfile
import com.example.data.TransactionEntity
import com.example.data.TransactionTypes
import com.example.data.authStateFlow
import com.example.util.BanglaFormatters
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    KHATA,
    CASH_SALE,
    STOCK,
    BACKUP,
    SHOP
}

sealed interface ShareIntentEvent {
    data class SendBackupViaGmail(
        val fileUri: Uri,
        val subject: String,
        val body: String
    ) : ShareIntentEvent

    data class SaveBackupToDrive(
        val fileUri: Uri,
        val subject: String
    ) : ShareIntentEvent

    data class ShareReceiptPdf(
        val pdfUri: Uri,
        val title: String
    ) : ShareIntentEvent
}

data class HomeUiState(
    val stats: HomeDashboardStats = HomeDashboardStats(),
    val customers: List<CustomerSummary> = emptyList(),
    val allCustomers: List<CustomerSummary> = emptyList(),
    val totalCustomerCount: Int = 0,
    val searchQuery: String = "",
    val shopProfile: ShopProfile = ShopProfile(),
    val isLoading: Boolean = true
)

data class CustomerDetailUiState(
    val customer: CustomerSummary? = null,
    val transactions: List<TransactionEntity> = emptyList()
)

data class CashSaleUiState(
    val cashSales: List<CashSaleEntity> = emptyList(),
    val searchQuery: String = "",
    val todayCashSales: Double = 0.0,
    val todayCashProfit: Double = 0.0,
    val allTimeCashSales: Double = 0.0,
    val isLoading: Boolean = true
)

data class StockUiState(
    val products: List<ProductEntity> = emptyList(),
    val allProducts: List<ProductEntity> = emptyList(),
    val searchQuery: String = "",
    val totalStockValue: Double = 0.0,
    val lowStockCount: Int = 0,
    val isLoading: Boolean = true
)

data class CloudAuthUiState(
    val isSignedIn: Boolean = false,
    val userEmail: String? = null,
    val userName: String? = null,
    val userPhotoUrl: String? = null,
    val autoBackupEnabled: Boolean = true,
    val isSyncingCloud: Boolean = false,
    val lastCloudBackupMillis: Long? = null,
    val remoteCloudMeta: CloudBackupMeta? = null
)

data class BackupUiState(
    val lastBackupMillis: Long? = null,
    val shopProfile: ShopProfile = ShopProfile(),
    val customerCount: Int = 0,
    val transactionCount: Int = 0,
    val productCount: Int = 0,
    val cashSaleCount: Int = 0,
    val isBusy: Boolean = false,
    val pendingRestorePayload: BackupPayload? = null,
    val cloudAuth: CloudAuthUiState = CloudAuthUiState()
)

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: LedgerRepository
    private val cloudBackupRepository: CloudBackupRepository
    private val firebaseAuth = Firebase.auth

    private val _currentTab = MutableStateFlow(AppTab.KHATA)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _productSearchQuery = MutableStateFlow("")
    private val _cashSaleSearchQuery = MutableStateFlow("")

    private val _selectedCustomerId = MutableStateFlow<Long?>(null)
    val selectedCustomerId: StateFlow<Long?> = _selectedCustomerId.asStateFlow()

    private val _shopProfile = MutableStateFlow(ShopProfile())
    val shopProfile: StateFlow<ShopProfile> = _shopProfile.asStateFlow()

    private val _recentCashSaleForMemo = MutableStateFlow<CashSaleEntity?>(null)
    val recentCashSaleForMemo: StateFlow<CashSaleEntity?> = _recentCashSaleForMemo.asStateFlow()

    private val _lastBackupMillis = MutableStateFlow<Long?>(null)
    private val _backupBusy = MutableStateFlow(false)
    private val _pendingRestorePayload = MutableStateFlow<BackupPayload?>(null)

    private val _cloudAuthState = MutableStateFlow(CloudAuthUiState())
    val cloudAuthState: StateFlow<CloudAuthUiState> = _cloudAuthState.asStateFlow()

    private val _showWelcomeScreen = MutableStateFlow(false)
    val showWelcomeScreen: StateFlow<Boolean> = _showWelcomeScreen.asStateFlow()

    private val _cloudRestorePromptMeta = MutableStateFlow<CloudBackupMeta?>(null)
    val cloudRestorePromptMeta: StateFlow<CloudBackupMeta?> = _cloudRestorePromptMeta.asStateFlow()

    private var autoBackupJob: Job? = null

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _shareEvents = MutableSharedFlow<ShareIntentEvent>(extraBufferCapacity = 4)
    val shareEvents: SharedFlow<ShareIntentEvent> = _shareEvents.asSharedFlow()

    val homeUiState: StateFlow<HomeUiState>
    val customerDetailUiState: StateFlow<CustomerDetailUiState>
    val cashSaleUiState: StateFlow<CashSaleUiState>
    val stockUiState: StateFlow<StockUiState>
    val backupUiState: StateFlow<BackupUiState>

    init {
        val db = AppDatabase.getInstance(application)
        repository = LedgerRepository(application, db.ledgerDao())
        cloudBackupRepository = CloudBackupRepository(application)

        _lastBackupMillis.value = repository.getLastBackupMillis()
        _shopProfile.value = repository.getShopProfile()
        val initialUser = firebaseAuth.currentUser
        _cloudAuthState.value = CloudAuthUiState(
            isSignedIn = initialUser != null,
            userEmail = initialUser?.email,
            userName = initialUser?.displayName,
            userPhotoUrl = initialUser?.photoUrl?.toString(),
            autoBackupEnabled = repository.isAutoBackupEnabled(),
            lastCloudBackupMillis = repository.getLastCloudBackupMillis()
        )
        _showWelcomeScreen.value = initialUser == null && !repository.isOfflineModeAccepted()

        viewModelScope.launch {
            repository.ensureSampleDataSeeded()
        }

        // Observe Firebase Auth state reactively (persists session across restarts)
        viewModelScope.launch {
            firebaseAuth.authStateFlow().collect { user ->
                _cloudAuthState.value = _cloudAuthState.value.copy(
                    isSignedIn = user != null,
                    userEmail = user?.email,
                    userName = user?.displayName,
                    userPhotoUrl = user?.photoUrl?.toString(),
                    remoteCloudMeta = if (user == null) null else _cloudAuthState.value.remoteCloudMeta
                )
                if (user != null) {
                    _showWelcomeScreen.value = false
                    refreshRemoteCloudMeta()
                }
            }
        }

        val combinedLedgerFlows = combine(
            repository.customerSummaries,
            repository.allTransactions,
            repository.allProducts,
            repository.allCashSales
        ) { customers, txns, products, cashSales ->
            LedgerRawData(customers, txns, products, cashSales)
        }

        homeUiState = combine(
            combinedLedgerFlows,
            _searchQuery,
            _shopProfile
        ) { raw, query, profile ->
            val todayStart = BanglaFormatters.startOfDayMillis()
            val todayEnd = BanglaFormatters.endOfDayMillis()

            val totalDue = raw.customers.sumOf { if (it.totalDue > 0.0) it.totalDue else 0.0 }
            var todayCredit = 0.0
            var todayCollection = 0.0
            var todayCreditProfit = 0.0
            for (txn in raw.transactions) {
                if (txn.dateMillis in todayStart..todayEnd) {
                    if (txn.type == TransactionTypes.CREDIT) {
                        todayCredit += txn.amount
                        todayCreditProfit += txn.profit
                    } else if (txn.type == TransactionTypes.PAYMENT) {
                        todayCollection += txn.amount
                    }
                }
            }

            var todayCashSales = 0.0
            var todayCashProfit = 0.0
            for (sale in raw.cashSales) {
                if (sale.dateMillis in todayStart..todayEnd) {
                    todayCashSales += sale.totalAmount
                    todayCashProfit += sale.profit
                }
            }

            val totalStockValue = raw.products.sumOf { it.stockValue }
            val lowStockCount = raw.products.count { it.isLowStock }

            val trimmed = query.trim()
            val normalizedQueryDigits = BanglaFormatters.normalizePhoneDigits(trimmed)
            val filtered = if (trimmed.isEmpty()) {
                raw.customers
            } else {
                raw.customers.filter { customer ->
                    val nameMatch = customer.name.contains(trimmed, ignoreCase = true)
                    val phoneRawMatch = customer.phone.contains(trimmed, ignoreCase = true)
                    val phoneDigitsMatch = normalizedQueryDigits.isNotEmpty() &&
                        BanglaFormatters.normalizePhoneDigits(customer.phone)
                            .contains(normalizedQueryDigits)
                    nameMatch || phoneRawMatch || phoneDigitsMatch
                }
            }

            HomeUiState(
                stats = HomeDashboardStats(
                    totalDue = totalDue,
                    todayCredit = todayCredit,
                    todayCollection = todayCollection,
                    todayCashSales = todayCashSales,
                    totalStockValue = totalStockValue,
                    todayProfit = todayCreditProfit + todayCashProfit,
                    customerCount = raw.customers.size,
                    transactionCount = raw.transactions.size,
                    productCount = raw.products.size,
                    cashSaleCount = raw.cashSales.size,
                    lowStockCount = lowStockCount
                ),
                customers = filtered,
                allCustomers = raw.customers,
                totalCustomerCount = raw.customers.size,
                searchQuery = query,
                shopProfile = profile,
                isLoading = false
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HomeUiState(shopProfile = _shopProfile.value)
        )

        cashSaleUiState = combine(
            repository.allCashSales,
            _cashSaleSearchQuery
        ) { allSales, query ->
            val todayStart = BanglaFormatters.startOfDayMillis()
            val todayEnd = BanglaFormatters.endOfDayMillis()
            var todaySales = 0.0
            var todayProfit = 0.0
            for (sale in allSales) {
                if (sale.dateMillis in todayStart..todayEnd) {
                    todaySales += sale.totalAmount
                    todayProfit += sale.profit
                }
            }
            val trimmed = query.trim()
            val filtered = if (trimmed.isEmpty()) {
                allSales
            } else {
                allSales.filter {
                    it.productName.contains(trimmed, ignoreCase = true) ||
                        it.customerName.contains(trimmed, ignoreCase = true) ||
                        it.customerPhone.contains(trimmed, ignoreCase = true) ||
                        it.note.contains(trimmed, ignoreCase = true)
                }
            }
            CashSaleUiState(
                cashSales = filtered,
                searchQuery = query,
                todayCashSales = todaySales,
                todayCashProfit = todayProfit,
                allTimeCashSales = allSales.sumOf { it.totalAmount },
                isLoading = false
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CashSaleUiState()
        )

        stockUiState = combine(
            repository.allProducts,
            _productSearchQuery
        ) { allProducts, query ->
            val trimmed = query.trim()
            val filtered = if (trimmed.isEmpty()) {
                allProducts
            } else {
                allProducts.filter { it.name.contains(trimmed, ignoreCase = true) }
            }
            StockUiState(
                products = filtered,
                allProducts = allProducts,
                searchQuery = query,
                totalStockValue = allProducts.sumOf { it.stockValue },
                lowStockCount = allProducts.count { it.isLowStock },
                isLoading = false
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StockUiState()
        )

        customerDetailUiState = _selectedCustomerId.flatMapLatest { customerId ->
            if (customerId == null) {
                flowOf(CustomerDetailUiState())
            } else {
                combine(
                    repository.observeCustomerSummary(customerId),
                    repository.observeCustomerTransactions(customerId)
                ) { customer, transactions ->
                    CustomerDetailUiState(
                        customer = customer,
                        transactions = transactions
                    )
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CustomerDetailUiState()
        )

        backupUiState = combine(
            _lastBackupMillis,
            homeUiState,
            _backupBusy,
            _pendingRestorePayload,
            _cloudAuthState
        ) { lastMillis, home, isBusy, pendingRestore, cloudAuth ->
            BackupUiState(
                lastBackupMillis = lastMillis,
                shopProfile = home.shopProfile,
                customerCount = home.stats.customerCount,
                transactionCount = home.stats.transactionCount,
                productCount = home.stats.productCount,
                cashSaleCount = home.stats.cashSaleCount,
                isBusy = isBusy,
                pendingRestorePayload = pendingRestore,
                cloudAuth = cloudAuth
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = BackupUiState(
                lastBackupMillis = _lastBackupMillis.value,
                shopProfile = _shopProfile.value,
                cloudAuth = _cloudAuthState.value
            )
        )
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab != AppTab.KHATA) {
            _selectedCustomerId.value = null
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onProductSearchQueryChange(query: String) {
        _productSearchQuery.value = query
    }

    fun onCashSaleSearchQueryChange(query: String) {
        _cashSaleSearchQuery.value = query
    }

    fun selectCustomer(customerId: Long?) {
        _selectedCustomerId.value = customerId
        if (customerId != null) {
            _currentTab.value = AppTab.KHATA
        }
    }

    fun saveShopProfile(profile: ShopProfile) {
        repository.saveShopProfile(profile)
        _shopProfile.value = repository.getShopProfile()
        emitMessage(getApplication<Application>().getString(R.string.msg_shop_profile_saved))
        scheduleAutoCloudBackup()
    }

    fun addCustomer(name: String, phone: String, openingDue: Double?) {
        viewModelScope.launch {
            val newId = repository.addCustomer(name, phone, openingDue)
            emitMessage(getApplication<Application>().getString(R.string.msg_customer_added))
            _currentTab.value = AppTab.KHATA
            _selectedCustomerId.value = newId
            scheduleAutoCloudBackup()
        }
    }

    fun updateCustomer(customer: CustomerSummary, newName: String, newPhone: String) {
        viewModelScope.launch {
            repository.updateCustomer(customer.id, newName, newPhone, customer.createdAt)
            emitMessage(getApplication<Application>().getString(R.string.msg_customer_updated))
            scheduleAutoCloudBackup()
        }
    }

    fun deleteCustomer(customerId: Long) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            if (_selectedCustomerId.value == customerId) {
                _selectedCustomerId.value = null
            }
            emitMessage(getApplication<Application>().getString(R.string.msg_customer_deleted))
            scheduleAutoCloudBackup()
        }
    }

    fun addTransaction(
        customerId: Long,
        type: String,
        amount: Double,
        dateMillis: Long,
        note: String,
        product: ProductEntity? = null,
        quantity: Double? = null
    ) {
        viewModelScope.launch {
            repository.addTransaction(
                customerId = customerId,
                type = type,
                amount = amount,
                dateMillis = dateMillis,
                note = note,
                product = product,
                quantity = quantity
            )
            val msgRes = if (type == TransactionTypes.CREDIT) {
                R.string.msg_credit_added
            } else {
                R.string.msg_payment_added
            }
            emitMessage(getApplication<Application>().getString(msgRes))
            scheduleAutoCloudBackup()
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
            emitMessage(getApplication<Application>().getString(R.string.msg_txn_deleted))
            scheduleAutoCloudBackup()
        }
    }

    fun addCashSale(
        product: ProductEntity?,
        manualProductName: String,
        quantity: Double,
        unit: String,
        unitPurchasePrice: Double,
        unitSellingPrice: Double,
        totalAmount: Double,
        customerName: String,
        customerPhone: String,
        dateMillis: Long,
        note: String
    ) {
        viewModelScope.launch {
            val savedSale = repository.addCashSale(
                product = product,
                manualProductName = manualProductName,
                quantity = quantity,
                unit = unit,
                unitPurchasePrice = unitPurchasePrice,
                unitSellingPrice = unitSellingPrice,
                totalAmount = totalAmount,
                customerName = customerName,
                customerPhone = customerPhone,
                dateMillis = dateMillis,
                note = note
            )
            _recentCashSaleForMemo.value = savedSale
            emitMessage(getApplication<Application>().getString(R.string.msg_cash_sale_added))
            scheduleAutoCloudBackup()
        }
    }

    fun dismissRecentCashSaleMemo() {
        _recentCashSaleForMemo.value = null
    }

    fun deleteCashSale(cashSaleId: Long) {
        viewModelScope.launch {
            repository.deleteCashSale(cashSaleId)
            emitMessage(getApplication<Application>().getString(R.string.msg_cash_sale_deleted))
            scheduleAutoCloudBackup()
        }
    }

    fun addProduct(
        name: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Double,
        unit: String,
        lowStockThreshold: Double
    ) {
        viewModelScope.launch {
            repository.addProduct(
                name = name,
                purchasePrice = purchasePrice,
                sellingPrice = sellingPrice,
                stockQuantity = stockQuantity,
                unit = unit,
                lowStockThreshold = lowStockThreshold
            )
            emitMessage(getApplication<Application>().getString(R.string.msg_product_added))
            scheduleAutoCloudBackup()
        }
    }

    fun updateProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.updateProduct(product)
            emitMessage(getApplication<Application>().getString(R.string.msg_product_updated))
            scheduleAutoCloudBackup()
        }
    }

    fun deleteProduct(productId: Long) {
        viewModelScope.launch {
            repository.deleteProduct(productId)
            emitMessage(getApplication<Application>().getString(R.string.msg_product_deleted))
            scheduleAutoCloudBackup()
        }
    }

    fun incrementProductStock(productId: Long, amount: Double = 1.0) {
        viewModelScope.launch {
            repository.incrementProductStock(productId, amount)
            scheduleAutoCloudBackup()
        }
    }

    // --- Welcome Onboarding & Cloud Auto-Backup ---

    fun continueOfflineMode() {
        repository.setOfflineModeAccepted(true)
        _showWelcomeScreen.value = false
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        repository.setAutoBackupEnabled(enabled)
        _cloudAuthState.value = _cloudAuthState.value.copy(autoBackupEnabled = enabled)
        if (enabled && firebaseAuth.currentUser != null) {
            triggerCloudBackupNow(silent = true)
        }
    }

    fun onGoogleSignInSuccess(
        displayName: String?,
        email: String?,
        photoUrl: String?
    ) {
        repository.setOfflineModeAccepted(true)
        _showWelcomeScreen.value = false

        // Automatically populate shop owner name from Google account if not set yet
        val currentProfile = repository.getShopProfile()
        if (currentProfile.ownerName.isBlank() && !displayName.isNullOrBlank()) {
            val updated = currentProfile.copy(ownerName = displayName.trim())
            repository.saveShopProfile(updated)
            _shopProfile.value = repository.getShopProfile()
        }

        _cloudAuthState.value = _cloudAuthState.value.copy(
            isSignedIn = true,
            userName = displayName,
            userEmail = email,
            userPhotoUrl = photoUrl
        )

        emitMessage(
            if (!email.isNullOrBlank()) {
                "লগইন সফল: $email"
            } else {
                getApplication<Application>().getString(R.string.msg_google_signin_success)
            }
        )

        viewModelScope.launch {
            val metaResult = cloudBackupRepository.fetchCloudMeta()
            val remoteMeta = metaResult.getOrNull()
            _cloudAuthState.value = _cloudAuthState.value.copy(
                remoteCloudMeta = remoteMeta,
                lastCloudBackupMillis = remoteMeta?.lastBackupMillis ?: _cloudAuthState.value.lastCloudBackupMillis
            )
            if (remoteMeta != null &&
                (remoteMeta.customerCount > 0 || remoteMeta.productCount > 0 || remoteMeta.cashSaleCount > 0)
            ) {
                // Existing cloud backup found for this Gmail — offer instant 1-tap restore!
                _cloudRestorePromptMeta.value = remoteMeta
            } else if (_cloudAuthState.value.autoBackupEnabled) {
                // First time signing in on this Gmail account — auto-upload initial backup
                triggerCloudBackupNow(silent = true)
            }
        }
    }

    fun acceptCloudRestorePrompt() {
        _cloudRestorePromptMeta.value = null
        viewModelScope.launch {
            _backupBusy.value = true
            val payloadResult = cloudBackupRepository.fetchCloudBackupPayload()
            val payload = payloadResult.getOrNull()
            if (payload != null) {
                val restoreResult = repository.restoreFromPayload(payload)
                _backupBusy.value = false
                restoreResult.onSuccess { stats ->
                    _selectedCustomerId.value = null
                    _shopProfile.value = repository.getShopProfile()
                    val msg = "জিমেইল থেকে সব হিসাব ফিরে এসেছে (${BanglaFormatters.formatCount(stats.customerCount)} কাস্টমার, ${BanglaFormatters.formatCount(stats.productCount)} পণ্য, ${BanglaFormatters.formatCount(stats.cashSaleCount)} নগদ বিক্রি)"
                    emitMessage(msg)
                }.onFailure {
                    emitMessage(getApplication<Application>().getString(R.string.msg_cloud_restore_failed))
                }
            } else {
                _backupBusy.value = false
                emitMessage(getApplication<Application>().getString(R.string.msg_cloud_restore_failed))
            }
        }
    }

    fun dismissCloudRestorePrompt() {
        _cloudRestorePromptMeta.value = null
    }

    fun onGoogleSignOutDone(returnToWelcome: Boolean = true) {
        autoBackupJob?.cancel()
        _cloudRestorePromptMeta.value = null
        _cloudAuthState.value = _cloudAuthState.value.copy(
            isSignedIn = false,
            userEmail = null,
            userName = null,
            userPhotoUrl = null,
            remoteCloudMeta = null,
            isSyncingCloud = false
        )
        if (returnToWelcome) {
            repository.setOfflineModeAccepted(false)
            _showWelcomeScreen.value = true
        }
        emitMessage(getApplication<Application>().getString(R.string.msg_google_signout_success))
    }

    private fun refreshRemoteCloudMeta() {
        viewModelScope.launch {
            val result = cloudBackupRepository.fetchCloudMeta()
            result.onSuccess { meta ->
                _cloudAuthState.value = _cloudAuthState.value.copy(
                    remoteCloudMeta = meta,
                    lastCloudBackupMillis = meta?.lastBackupMillis ?: _cloudAuthState.value.lastCloudBackupMillis
                )
            }
        }
    }

    private fun scheduleAutoCloudBackup() {
        val state = _cloudAuthState.value
        if (!state.isSignedIn || !state.autoBackupEnabled) return
        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch {
            delay(1500L)
            triggerCloudBackupNow(silent = true)
        }
    }

    fun triggerCloudBackupNow(silent: Boolean = false) {
        if (firebaseAuth.currentUser == null) return
        viewModelScope.launch {
            _cloudAuthState.value = _cloudAuthState.value.copy(isSyncingCloud = true)
            val snapshot = repository.getFullShopSnapshot()
            val result = cloudBackupRepository.uploadFullBackup(
                snapshot = snapshot,
                autoBackupEnabled = _cloudAuthState.value.autoBackupEnabled
            )
            result.onSuccess { meta ->
                repository.saveLastCloudBackupMillis(meta.lastBackupMillis)
                _lastBackupMillis.value = meta.lastBackupMillis
                _cloudAuthState.value = _cloudAuthState.value.copy(
                    isSyncingCloud = false,
                    lastCloudBackupMillis = meta.lastBackupMillis,
                    remoteCloudMeta = meta
                )
                if (!silent) {
                    emitMessage(getApplication<Application>().getString(R.string.msg_cloud_backup_success))
                }
            }.onFailure {
                _cloudAuthState.value = _cloudAuthState.value.copy(isSyncingCloud = false)
                if (!silent) {
                    emitMessage(getApplication<Application>().getString(R.string.msg_cloud_backup_failed))
                }
            }
        }
    }

    fun prepareRestoreFromCloud() {
        if (firebaseAuth.currentUser == null) return
        viewModelScope.launch {
            _backupBusy.value = true
            val result = cloudBackupRepository.fetchCloudBackupPayload()
            _backupBusy.value = false
            result.onSuccess { payload ->
                if (payload == null) {
                    emitMessage(getApplication<Application>().getString(R.string.msg_cloud_no_backup_found))
                } else {
                    _pendingRestorePayload.value = payload
                }
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_cloud_restore_failed))
            }
        }
    }

    // --- PDF Receipts & Cash Memos ---

    fun shareCustomerReceiptPdf(
        customer: CustomerSummary,
        transactions: List<TransactionEntity>
    ) {
        viewModelScope.launch {
            val result = repository.generateCustomerReceiptPdf(customer, transactions)
            result.onSuccess { pdfUri ->
                _shareEvents.tryEmit(
                    ShareIntentEvent.ShareReceiptPdf(
                        pdfUri = pdfUri,
                        title = "রিসিট — ${customer.name}"
                    )
                )
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_pdf_failed))
            }
        }
    }

    fun shareCashMemoPdf(cashSale: CashSaleEntity) {
        viewModelScope.launch {
            val result = repository.generateCashMemoPdf(cashSale)
            result.onSuccess { pdfUri ->
                _shareEvents.tryEmit(
                    ShareIntentEvent.ShareReceiptPdf(
                        pdfUri = pdfUri,
                        title = "নগদ ক্যাশ মেমো — ${cashSale.productName}"
                    )
                )
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_pdf_failed))
            }
        }
    }

    // --- Manual Gmail / Drive / Local JSON File Backup & Restore ---

    fun sendBackupViaGmail() {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = repository.createShareableBackupUri()
            _backupBusy.value = false
            result.onSuccess { (uri, stats) ->
                _lastBackupMillis.value = repository.getLastBackupMillis()
                val shop = _shopProfile.value.displayShopName
                val dateStr = BanglaFormatters.formatBanglaDateFull(System.currentTimeMillis())
                val subject = "বাকির খাতা ব্যাকআপ — $shop ($dateStr)"
                val body = "আসসালামু আলাইকুম,\n\n" +
                    "সংযুক্ত ফাইলে \"$shop\"-এর সম্পূর্ণ ব্যাকআপ রয়েছে:\n" +
                    "• মোট কাস্টমার: ${BanglaFormatters.formatCount(stats.customerCount)} জন\n" +
                    "• মোট পণ্য (স্টক): ${BanglaFormatters.formatCount(stats.productCount)}টি\n" +
                    "• মোট বাকি/জমা লেনদেন: ${BanglaFormatters.formatCount(stats.transactionCount)}টি\n" +
                    "• মোট নগদ বিক্রি: ${BanglaFormatters.formatCount(stats.cashSaleCount)}টি\n\n" +
                    "নতুন ফোনে রিস্টোর করতে এই .json ফাইলটি ডাউনলোড করে অ্যাপের \"ব্যাকআপ ও রিস্টোর\" থেকে সিলেক্ট করুন।"
                emitMessage(getApplication<Application>().getString(R.string.msg_gmail_ready))
                _shareEvents.tryEmit(
                    ShareIntentEvent.SendBackupViaGmail(
                        fileUri = uri,
                        subject = subject,
                        body = body
                    )
                )
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_backup_failed))
            }
        }
    }

    fun saveBackupToGoogleDrive() {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = repository.createShareableBackupUri()
            _backupBusy.value = false
            result.onSuccess { (uri, _) ->
                _lastBackupMillis.value = repository.getLastBackupMillis()
                val shop = _shopProfile.value.displayShopName
                val dateStr = BanglaFormatters.formatBanglaDateFull(System.currentTimeMillis())
                emitMessage(getApplication<Application>().getString(R.string.msg_drive_ready))
                _shareEvents.tryEmit(
                    ShareIntentEvent.SaveBackupToDrive(
                        fileUri = uri,
                        subject = "বাকির খাতা ব্যাকআপ — $shop ($dateStr)"
                    )
                )
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_backup_failed))
            }
        }
    }

    fun performBackupToUri(uri: Uri) {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = repository.backupToUri(uri)
            _backupBusy.value = false
            result.onSuccess { stats ->
                _lastBackupMillis.value = repository.getLastBackupMillis()
                val summary = "ব্যাকআপ সফল হয়েছে (${BanglaFormatters.formatCount(stats.customerCount)} কাস্টমার, ${BanglaFormatters.formatCount(stats.productCount)} পণ্য, ${BanglaFormatters.formatCount(stats.cashSaleCount)} নগদ বিক্রি)"
                emitMessage(summary)
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_backup_failed))
            }
        }
    }

    fun prepareRestoreFromUri(uri: Uri) {
        viewModelScope.launch {
            _backupBusy.value = true
            val result = repository.readBackupPreview(uri)
            _backupBusy.value = false
            result.onSuccess { payload ->
                _pendingRestorePayload.value = payload
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_restore_failed))
            }
        }
    }

    fun cancelPendingRestore() {
        _pendingRestorePayload.value = null
    }

    fun confirmPendingRestore() {
        val payload = _pendingRestorePayload.value ?: return
        viewModelScope.launch {
            _backupBusy.value = true
            val result = repository.restoreFromPayload(payload)
            _backupBusy.value = false
            _pendingRestorePayload.value = null
            result.onSuccess { stats ->
                _selectedCustomerId.value = null
                _shopProfile.value = repository.getShopProfile()
                val msg = "রিস্টোর সফল হয়েছে (${BanglaFormatters.formatCount(stats.customerCount)} কাস্টমার, ${BanglaFormatters.formatCount(stats.productCount)} পণ্য, ${BanglaFormatters.formatCount(stats.cashSaleCount)} নগদ বিক্রি)"
                emitMessage(msg)
            }.onFailure {
                emitMessage(getApplication<Application>().getString(R.string.msg_restore_failed))
            }
        }
    }

    fun showMessage(message: String) {
        emitMessage(message)
    }

    private fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private data class LedgerRawData(
        val customers: List<CustomerSummary>,
        val transactions: List<TransactionEntity>,
        val products: List<ProductEntity>,
        val cashSales: List<CashSaleEntity>
    )
}
