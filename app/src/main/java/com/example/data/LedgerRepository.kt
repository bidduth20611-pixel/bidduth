package com.example.data

import android.content.Context
import android.net.Uri
import com.example.util.BanglaFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class BackupStatsResult(
    val customerCount: Int,
    val transactionCount: Int,
    val productCount: Int,
    val cashSaleCount: Int = 0
)

data class FullShopSnapshot(
    val shopProfile: ShopProfile,
    val customers: List<CustomerEntity>,
    val products: List<ProductEntity>,
    val transactions: List<TransactionEntity>,
    val cashSales: List<CashSaleEntity>
)

class LedgerRepository(
    private val context: Context,
    private val dao: LedgerDao
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val customerSummaries: Flow<List<CustomerSummary>> = dao.observeCustomerSummaries()
    val allTransactions: Flow<List<TransactionEntity>> = dao.observeAllTransactions()
    val allProducts: Flow<List<ProductEntity>> = dao.observeAllProducts()
    val allCashSales: Flow<List<CashSaleEntity>> = dao.observeAllCashSales()

    fun observeCustomerSummary(customerId: Long): Flow<CustomerSummary?> =
        dao.observeCustomerSummary(customerId)

    fun observeCustomerTransactions(customerId: Long): Flow<List<TransactionEntity>> =
        dao.observeTransactionsForCustomer(customerId)

    fun getShopProfile(): ShopProfile = BackupManager.getShopProfile(context)

    fun saveShopProfile(profile: ShopProfile) {
        BackupManager.saveShopProfile(context, profile)
    }

    fun isAutoBackupEnabled(): Boolean = BackupManager.isAutoBackupEnabled(context)

    fun setAutoBackupEnabled(enabled: Boolean) {
        BackupManager.setAutoBackupEnabled(context, enabled)
    }

    fun isOfflineModeAccepted(): Boolean = BackupManager.isOfflineModeAccepted(context)

    fun setOfflineModeAccepted(accepted: Boolean) {
        BackupManager.setOfflineModeAccepted(context, accepted)
    }

    fun getLastBackupMillis(): Long? = BackupManager.getLastBackupMillis(context)

    fun getLastCloudBackupMillis(): Long? = BackupManager.getLastCloudBackupMillis(context)

    fun saveLastCloudBackupMillis(millis: Long) {
        BackupManager.saveLastCloudBackupMillis(context, millis)
    }

    suspend fun ensureSampleDataSeeded() = withContext(Dispatchers.IO) {
        val customersSeeded = prefs.getBoolean(KEY_SEEDED_CUSTOMERS, false)
        val productsSeeded = prefs.getBoolean(KEY_SEEDED_PRODUCTS, false)
        val cashSalesSeeded = prefs.getBoolean(KEY_SEEDED_CASH_SALES, false)

        if (!productsSeeded) {
            if (dao.getProductCount() == 0) {
                seedSampleProducts()
            }
            prefs.edit().putBoolean(KEY_SEEDED_PRODUCTS, true).apply()
        }

        if (!customersSeeded) {
            if (dao.getCustomerCount() == 0) {
                seedFiveBangladeshiCustomers()
            }
            prefs.edit().putBoolean(KEY_SEEDED_CUSTOMERS, true).apply()
        }

        if (!cashSalesSeeded) {
            if (dao.getCashSaleCount() == 0) {
                seedSampleCashSales()
            }
            prefs.edit().putBoolean(KEY_SEEDED_CASH_SALES, true).apply()
        }
    }

    private suspend fun seedSampleProducts() {
        val now = System.currentTimeMillis()
        dao.insertProducts(
            listOf(
                ProductEntity(
                    name = "মিনিকেট চাল",
                    purchasePrice = 68.0,
                    sellingPrice = 75.0,
                    stockQuantity = 45.0,
                    unit = "কেজি",
                    lowStockThreshold = 10.0,
                    createdAt = now - 86_400_000L * 10
                ),
                ProductEntity(
                    name = "সয়াবিন তেল (১ লিটার)",
                    purchasePrice = 165.0,
                    sellingPrice = 178.0,
                    stockQuantity = 18.0,
                    unit = "লিটার",
                    lowStockThreshold = 6.0,
                    createdAt = now - 86_400_000L * 9
                ),
                ProductEntity(
                    name = "মসুর ডাল (দেশি)",
                    purchasePrice = 125.0,
                    sellingPrice = 140.0,
                    stockQuantity = 4.0,
                    unit = "কেজি",
                    lowStockThreshold = 5.0,
                    createdAt = now - 86_400_000L * 8
                ),
                ProductEntity(
                    name = "আটা (২ কেজি প্যাকেট)",
                    purchasePrice = 108.0,
                    sellingPrice = 120.0,
                    stockQuantity = 14.0,
                    unit = "প্যাকেট",
                    lowStockThreshold = 5.0,
                    createdAt = now - 86_400_000L * 7
                ),
                ProductEntity(
                    name = "ফটোকপি কাগজ (A4 রিম)",
                    purchasePrice = 380.0,
                    sellingPrice = 450.0,
                    stockQuantity = 3.0,
                    unit = "প্যাকেট",
                    lowStockThreshold = 5.0,
                    createdAt = now - 86_400_000L * 6
                ),
                ProductEntity(
                    name = "নাপা / প্যারাসিটামল পাতা",
                    purchasePrice = 10.0,
                    sellingPrice = 12.0,
                    stockQuantity = 30.0,
                    unit = "পাতা",
                    lowStockThreshold = 8.0,
                    createdAt = now - 86_400_000L * 5
                )
            )
        )
    }

    private suspend fun seedSampleCashSales() {
        val now = System.currentTimeMillis()
        val products = dao.getAllProductsOnce()
        val rice = products.firstOrNull { it.name.contains("চাল") }
        val oil = products.firstOrNull { it.name.contains("তেল") }
        dao.insertCashSales(
            listOf(
                CashSaleEntity(
                    productId = rice?.id,
                    productName = rice?.name ?: "মিনিকেট চাল",
                    quantity = 5.0,
                    unit = "কেজি",
                    unitPurchasePrice = rice?.purchasePrice ?: 68.0,
                    unitSellingPrice = rice?.sellingPrice ?: 75.0,
                    totalAmount = 375.0,
                    profit = 35.0,
                    customerName = "নগদ ক্রেতা",
                    customerPhone = "",
                    dateMillis = now - 2L * 60L * 60L * 1000L,
                    note = "দোকানে এসে নগদ ক্রয়",
                    createdAt = now - 2L * 60L * 60L * 1000L
                ),
                CashSaleEntity(
                    productId = oil?.id,
                    productName = oil?.name ?: "সয়াবিন তেল (১ লিটার)",
                    quantity = 2.0,
                    unit = "লিটার",
                    unitPurchasePrice = oil?.purchasePrice ?: 165.0,
                    unitSellingPrice = oil?.sellingPrice ?: 178.0,
                    totalAmount = 356.0,
                    profit = 26.0,
                    customerName = "আলী হোসেন",
                    customerPhone = "০১৭৫৫-৬৬৭৭৮৮",
                    dateMillis = now - 40L * 60L * 1000L,
                    note = "নগদ পরিশোধ",
                    createdAt = now - 40L * 60L * 1000L
                )
            )
        )
    }

    private suspend fun seedFiveBangladeshiCustomers() {
        val now = System.currentTimeMillis()
        val products = dao.getAllProductsOnce()
        val rice = products.firstOrNull { it.name.contains("চাল") }
        val oil = products.firstOrNull { it.name.contains("তেল") }
        val flour = products.firstOrNull { it.name.contains("আটা") }

        val rafiqId = dao.insertCustomer(
            CustomerEntity(
                name = "মোঃ রফিকুল ইসলাম",
                phone = "০১৭১১-২৩৪৫৬৭",
                createdAt = BanglaFormatters.daysAgoMillis(14)
            )
        )
        dao.insertTransactions(
            listOf(
                TransactionEntity(
                    customerId = rafiqId,
                    type = TransactionTypes.CREDIT,
                    amount = 3200.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(10, 10, 30),
                    note = "মিনিকেট চাল ও সয়াবিন তেল",
                    createdAt = BanglaFormatters.daysAgoMillis(10, 10, 30),
                    profit = 240.0
                ),
                TransactionEntity(
                    customerId = rafiqId,
                    type = TransactionTypes.CREDIT,
                    amount = 1900.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(4, 17, 15),
                    note = "মসুর ডাল, পেঁয়াজ, রসুন ও আলু",
                    createdAt = BanglaFormatters.daysAgoMillis(4, 17, 15),
                    profit = 160.0
                ),
                TransactionEntity(
                    customerId = rafiqId,
                    type = TransactionTypes.PAYMENT,
                    amount = 1000.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(2, 19, 0),
                    note = "নগদ জমা দিলেন",
                    createdAt = BanglaFormatters.daysAgoMillis(2, 19, 0)
                ),
                TransactionEntity(
                    customerId = rafiqId,
                    type = TransactionTypes.CREDIT,
                    amount = 750.0,
                    dateMillis = now - 3L * 60L * 60L * 1000L,
                    note = "মিনিকেট চাল — ১০ কেজি",
                    createdAt = now - 3L * 60L * 60L * 1000L,
                    productId = rice?.id,
                    productName = rice?.name ?: "মিনিকেট চাল",
                    quantity = 10.0,
                    unit = "কেজি",
                    profit = 70.0
                )
            )
        )

        val karimId = dao.insertCustomer(
            CustomerEntity(
                name = "হাজী আব্দুল করিম",
                phone = "০১৮১৯-৮৭৬৫৪৩",
                createdAt = BanglaFormatters.daysAgoMillis(12)
            )
        )
        dao.insertTransactions(
            listOf(
                TransactionEntity(
                    customerId = karimId,
                    type = TransactionTypes.CREDIT,
                    amount = 4700.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(7, 9, 45),
                    note = "মাসিক বাজার (চাল, তেল, ডাল, মসলা)",
                    createdAt = BanglaFormatters.daysAgoMillis(7, 9, 45),
                    profit = 380.0
                ),
                TransactionEntity(
                    customerId = karimId,
                    type = TransactionTypes.PAYMENT,
                    amount = 1500.0,
                    dateMillis = now - 2L * 60L * 60L * 1000L,
                    note = "আজকে নগদ পরিশোধ",
                    createdAt = now - 2L * 60L * 60L * 1000L
                )
            )
        )

        val salmaId = dao.insertCustomer(
            CustomerEntity(
                name = "সালমা বেগম",
                phone = "০১৯১২-৩৪৫৬৭৮",
                createdAt = BanglaFormatters.daysAgoMillis(9)
            )
        )
        dao.insertTransactions(
            listOf(
                TransactionEntity(
                    customerId = salmaId,
                    type = TransactionTypes.CREDIT,
                    amount = 1800.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(5, 16, 20),
                    note = "গুঁড়া দুধ, বিস্কুট ও সাবান",
                    createdAt = BanglaFormatters.daysAgoMillis(5, 16, 20),
                    profit = 150.0
                ),
                TransactionEntity(
                    customerId = salmaId,
                    type = TransactionTypes.CREDIT,
                    amount = 712.0,
                    dateMillis = now - 1L * 60L * 60L * 1000L,
                    note = "সয়াবিন তেল (১ লিটার) — ৪ লিটার",
                    createdAt = now - 1L * 60L * 60L * 1000L,
                    productId = oil?.id,
                    productName = oil?.name ?: "সয়াবিন তেল (১ লিটার)",
                    quantity = 4.0,
                    unit = "লিটার",
                    profit = 52.0
                )
            )
        )

        val kamalId = dao.insertCustomer(
            CustomerEntity(
                name = "কামাল উদ্দিন",
                phone = "০১৬১৫-৯৮৭৬৫৪",
                createdAt = BanglaFormatters.daysAgoMillis(8)
            )
        )
        dao.insertTransactions(
            listOf(
                TransactionEntity(
                    customerId = kamalId,
                    type = TransactionTypes.CREDIT,
                    amount = 2100.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(6, 12, 10),
                    note = "সরিষার তেল, লবণ, হলুদ ও মরিচ গুঁড়া",
                    createdAt = BanglaFormatters.daysAgoMillis(6, 12, 10),
                    profit = 190.0
                ),
                TransactionEntity(
                    customerId = kamalId,
                    type = TransactionTypes.PAYMENT,
                    amount = 800.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(1, 18, 30),
                    note = "বিকাশে পাঠিয়েছেন",
                    createdAt = BanglaFormatters.daysAgoMillis(1, 18, 30)
                )
            )
        )

        val nazrulId = dao.insertCustomer(
            CustomerEntity(
                name = "নজরুল মিয়া",
                phone = "০১৫৫২-১১২২৩৩",
                createdAt = BanglaFormatters.daysAgoMillis(6)
            )
        )
        dao.insertTransactions(
            listOf(
                TransactionEntity(
                    customerId = nazrulId,
                    type = TransactionTypes.CREDIT,
                    amount = 900.0,
                    dateMillis = BanglaFormatters.daysAgoMillis(3, 15, 0),
                    note = "সেমাই, দুধ ও চিনি",
                    createdAt = BanglaFormatters.daysAgoMillis(3, 15, 0),
                    profit = 85.0
                ),
                TransactionEntity(
                    customerId = nazrulId,
                    type = TransactionTypes.CREDIT,
                    amount = 240.0,
                    dateMillis = now - 90L * 60L * 1000L,
                    note = "আটা (২ কেজি প্যাকেট) — ২ প্যাকেট",
                    createdAt = now - 90L * 60L * 1000L,
                    productId = flour?.id,
                    productName = flour?.name ?: "আটা (২ কেজি প্যাকেট)",
                    quantity = 2.0,
                    unit = "প্যাকেট",
                    profit = 24.0
                ),
                TransactionEntity(
                    customerId = nazrulId,
                    type = TransactionTypes.PAYMENT,
                    amount = 500.0,
                    dateMillis = now - 45L * 60L * 1000L,
                    note = "দোকানে এসে নগদ দিলেন",
                    createdAt = now - 45L * 60L * 1000L
                )
            )
        )
    }

    suspend fun addCustomer(
        name: String,
        phone: String,
        openingDue: Double?
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = dao.insertCustomer(
            CustomerEntity(
                name = name.trim(),
                phone = phone.trim(),
                createdAt = now
            )
        )
        if (openingDue != null && openingDue > 0.0) {
            dao.insertTransaction(
                TransactionEntity(
                    customerId = id,
                    type = TransactionTypes.CREDIT,
                    amount = openingDue,
                    dateMillis = now,
                    note = "আগের বাকি",
                    createdAt = now
                )
            )
        }
        id
    }

    suspend fun updateCustomer(id: Long, name: String, phone: String, createdAt: Long) =
        withContext(Dispatchers.IO) {
            dao.updateCustomer(
                CustomerEntity(
                    id = id,
                    name = name.trim(),
                    phone = phone.trim(),
                    createdAt = createdAt
                )
            )
        }

    suspend fun deleteCustomer(customerId: Long) = withContext(Dispatchers.IO) {
        dao.deleteCustomerById(customerId)
    }

    suspend fun addTransaction(
        customerId: Long,
        type: String,
        amount: Double,
        dateMillis: Long,
        note: String,
        product: ProductEntity? = null,
        quantity: Double? = null
    ) = withContext(Dispatchers.IO) {
        val effectiveQty = if (type == TransactionTypes.CREDIT && product != null && quantity != null && quantity > 0.0) {
            quantity
        } else {
            null
        }
        val computedProfit = if (product != null && effectiveQty != null) {
            amount - (product.purchasePrice * effectiveQty)
        } else {
            0.0
        }
        val finalNote = note.trim().ifEmpty {
            if (product != null && effectiveQty != null) {
                "${product.name} — ${BanglaFormatters.formatQuantity(effectiveQty)} ${product.unit}"
            } else {
                ""
            }
        }

        val txn = TransactionEntity(
            customerId = customerId,
            type = type,
            amount = amount,
            dateMillis = dateMillis,
            note = finalNote,
            createdAt = System.currentTimeMillis(),
            productId = if (effectiveQty != null) product?.id else null,
            productName = if (effectiveQty != null) product?.name else null,
            quantity = effectiveQty,
            unit = if (effectiveQty != null) product?.unit else null,
            profit = computedProfit
        )
        dao.insertTransactionAndDeductStock(txn)
    }

    suspend fun deleteTransaction(transactionId: Long) = withContext(Dispatchers.IO) {
        dao.deleteTransactionAndRestoreStock(transactionId)
    }

    suspend fun addCashSale(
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
    ): CashSaleEntity = withContext(Dispatchers.IO) {
        val effectiveName = product?.name ?: manualProductName.trim()
        val effectiveUnit = product?.unit ?: unit.ifBlank { "পিস" }
        val effectivePurchase = product?.purchasePrice ?: unitPurchasePrice
        val profit = if (effectivePurchase > 0.0) {
            totalAmount - (effectivePurchase * quantity)
        } else {
            0.0
        }
        val sale = CashSaleEntity(
            productId = product?.id,
            productName = effectiveName,
            quantity = quantity,
            unit = effectiveUnit,
            unitPurchasePrice = effectivePurchase,
            unitSellingPrice = unitSellingPrice,
            totalAmount = totalAmount,
            profit = profit,
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            dateMillis = dateMillis,
            note = note.trim(),
            createdAt = System.currentTimeMillis()
        )
        val insertedId = dao.insertCashSaleAndDeductStock(sale)
        sale.copy(id = insertedId)
    }

    suspend fun deleteCashSale(cashSaleId: Long) = withContext(Dispatchers.IO) {
        dao.deleteCashSaleAndRestoreStock(cashSaleId)
    }

    suspend fun addProduct(
        name: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Double,
        unit: String,
        lowStockThreshold: Double
    ): Long = withContext(Dispatchers.IO) {
        dao.insertProduct(
            ProductEntity(
                name = name.trim(),
                purchasePrice = purchasePrice,
                sellingPrice = sellingPrice,
                stockQuantity = stockQuantity,
                unit = unit,
                lowStockThreshold = lowStockThreshold,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        dao.updateProduct(product.copy(name = product.name.trim()))
    }

    suspend fun deleteProduct(productId: Long) = withContext(Dispatchers.IO) {
        dao.deleteProductById(productId)
    }

    suspend fun incrementProductStock(productId: Long, amount: Double = 1.0) =
        withContext(Dispatchers.IO) {
            dao.addProductStock(productId, amount)
        }

    suspend fun getFullShopSnapshot(): FullShopSnapshot = withContext(Dispatchers.IO) {
        FullShopSnapshot(
            shopProfile = BackupManager.getShopProfile(context),
            customers = dao.getAllCustomersOnce(),
            products = dao.getAllProductsOnce(),
            transactions = dao.getAllTransactionsOnce(),
            cashSales = dao.getAllCashSalesOnce()
        )
    }

    suspend fun backupToUri(uri: Uri): Result<BackupStatsResult> = withContext(Dispatchers.IO) {
        val snapshot = getFullShopSnapshot()
        val now = System.currentTimeMillis()
        val json = BackupManager.serializeToJson(
            customers = snapshot.customers,
            transactions = snapshot.transactions,
            products = snapshot.products,
            cashSales = snapshot.cashSales,
            shopProfile = snapshot.shopProfile,
            exportedAt = now
        )
        BackupManager.writeBackupToUri(context, uri, json).map {
            BackupManager.saveLastBackupMillis(context, now)
            BackupStatsResult(
                customerCount = snapshot.customers.size,
                transactionCount = snapshot.transactions.size,
                productCount = snapshot.products.size,
                cashSaleCount = snapshot.cashSales.size
            )
        }
    }

    suspend fun createShareableBackupUri(): Result<Pair<Uri, BackupStatsResult>> =
        withContext(Dispatchers.IO) {
            val snapshot = getFullShopSnapshot()
            val now = System.currentTimeMillis()
            val json = BackupManager.serializeToJson(
                customers = snapshot.customers,
                transactions = snapshot.transactions,
                products = snapshot.products,
                cashSales = snapshot.cashSales,
                shopProfile = snapshot.shopProfile,
                exportedAt = now
            )
            val fileName = BanglaFormatters.defaultBackupFileName(now)
            BackupManager.createShareableBackupFileUri(context, json, fileName).map { uri ->
                BackupManager.saveLastBackupMillis(context, now)
                uri to BackupStatsResult(
                    customerCount = snapshot.customers.size,
                    transactionCount = snapshot.transactions.size,
                    productCount = snapshot.products.size,
                    cashSaleCount = snapshot.cashSales.size
                )
            }
        }

    suspend fun generateCustomerReceiptPdf(
        customer: CustomerSummary,
        transactions: List<TransactionEntity>
    ): Result<Uri> {
        val shopProfile = BackupManager.getShopProfile(context)
        return com.example.util.ReceiptPdfGenerator.generateCustomerReceiptPdf(
            context = context,
            shopProfile = shopProfile,
            customer = customer,
            transactions = transactions
        )
    }

    suspend fun generateCashMemoPdf(cashSale: CashSaleEntity): Result<Uri> {
        val shopProfile = BackupManager.getShopProfile(context)
        return com.example.util.ReceiptPdfGenerator.generateCashMemoPdf(
            context = context,
            shopProfile = shopProfile,
            cashSale = cashSale
        )
    }

    suspend fun readBackupPreview(uri: Uri): Result<BackupPayload> = withContext(Dispatchers.IO) {
        BackupManager.readBackupFromUri(context, uri).mapCatching { content ->
            BackupManager.parseFromJson(content).getOrThrow()
        }
    }

    suspend fun restoreFromPayload(payload: BackupPayload): Result<BackupStatsResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                dao.replaceAllData(
                    customers = payload.customers,
                    transactions = payload.transactions,
                    products = payload.products,
                    cashSales = payload.cashSales
                )
                if (payload.shopProfile != null) {
                    BackupManager.saveShopProfile(context, payload.shopProfile)
                }
                prefs.edit()
                    .putBoolean(KEY_SEEDED_CUSTOMERS, true)
                    .putBoolean(KEY_SEEDED_PRODUCTS, true)
                    .putBoolean(KEY_SEEDED_CASH_SALES, true)
                    .apply()
                BackupStatsResult(
                    customerCount = payload.customers.size,
                    transactionCount = payload.transactions.size,
                    productCount = payload.products.size,
                    cashSaleCount = payload.cashSales.size
                )
            }
        }

    companion object {
        private const val PREFS_NAME = "bakir_khata_prefs"
        private const val KEY_SEEDED_CUSTOMERS = "has_seeded_sample_data_v1"
        private const val KEY_SEEDED_PRODUCTS = "has_seeded_sample_products_v2"
        private const val KEY_SEEDED_CASH_SALES = "has_seeded_sample_cash_sales_v3"
    }
}
