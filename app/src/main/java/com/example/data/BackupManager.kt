package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupPayload(
    val customers: List<CustomerEntity>,
    val transactions: List<TransactionEntity>,
    val products: List<ProductEntity>,
    val cashSales: List<CashSaleEntity> = emptyList(),
    val shopProfile: ShopProfile?,
    val exportedAt: Long,
    val sourceLabel: String = "ফাইল"
)

object BackupManager {

    private const val PREFS_NAME = "bakir_khata_prefs"
    private const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"
    private const val KEY_LAST_CLOUD_BACKUP_MILLIS = "last_cloud_backup_millis"
    private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
    private const val KEY_OFFLINE_MODE_ACCEPTED = "offline_mode_accepted"
    private const val KEY_SHOP_NAME = "shop_name"
    private const val KEY_OWNER_NAME = "shop_owner_name"
    private const val KEY_SHOP_PHONE = "shop_phone"
    private const val KEY_SHOP_ADDRESS = "shop_address"
    private const val CURRENT_SCHEMA_VERSION = 4

    fun isOfflineModeAccepted(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_OFFLINE_MODE_ACCEPTED, false)
    }

    fun setOfflineModeAccepted(context: Context, accepted: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_OFFLINE_MODE_ACCEPTED, accepted)
            .apply()
    }

    fun getLastBackupMillis(context: Context): Long? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getLong(KEY_LAST_BACKUP_MILLIS, -1L)
        return if (value > 0L) value else null
    }

    fun saveLastBackupMillis(context: Context, millis: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKUP_MILLIS, millis)
            .apply()
    }

    fun getLastCloudBackupMillis(context: Context): Long? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getLong(KEY_LAST_CLOUD_BACKUP_MILLIS, -1L)
        return if (value > 0L) value else null
    }

    fun saveLastCloudBackupMillis(context: Context, millis: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CLOUD_BACKUP_MILLIS, millis)
            .putLong(KEY_LAST_BACKUP_MILLIS, millis)
            .apply()
    }

    fun isAutoBackupEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_BACKUP_ENABLED, true)
    }

    fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled)
            .apply()
    }

    fun getShopProfile(context: Context): ShopProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val shopName = prefs.getString(KEY_SHOP_NAME, ShopProfile.DEFAULT_SHOP_NAME)
            ?.takeIf { it.isNotBlank() } ?: ShopProfile.DEFAULT_SHOP_NAME
        return ShopProfile(
            shopName = shopName,
            ownerName = prefs.getString(KEY_OWNER_NAME, "") ?: "",
            phone = prefs.getString(KEY_SHOP_PHONE, "") ?: "",
            address = prefs.getString(KEY_SHOP_ADDRESS, "") ?: ""
        )
    }

    fun saveShopProfile(context: Context, profile: ShopProfile) {
        val cleanName = profile.shopName.trim().ifEmpty { ShopProfile.DEFAULT_SHOP_NAME }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SHOP_NAME, cleanName)
            .putString(KEY_OWNER_NAME, profile.ownerName.trim())
            .putString(KEY_SHOP_PHONE, profile.phone.trim())
            .putString(KEY_SHOP_ADDRESS, profile.address.trim())
            .apply()
    }

    fun serializeToJson(
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        products: List<ProductEntity>,
        cashSales: List<CashSaleEntity>,
        shopProfile: ShopProfile,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("appName", "বাকির খাতা")
            put("shopName", shopProfile.displayShopName)
            put("shopProfile", JSONObject().apply {
                put("shopName", shopProfile.displayShopName)
                put("ownerName", shopProfile.ownerName)
                put("phone", shopProfile.phone)
                put("address", shopProfile.address)
            })
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAt", exportedAt)
        }

        val customersArray = JSONArray()
        for (customer in customers) {
            customersArray.put(
                JSONObject().apply {
                    put("id", customer.id)
                    put("name", customer.name)
                    put("phone", customer.phone)
                    put("createdAt", customer.createdAt)
                }
            )
        }
        root.put("customers", customersArray)

        val productsArray = JSONArray()
        for (product in products) {
            productsArray.put(
                JSONObject().apply {
                    put("id", product.id)
                    put("name", product.name)
                    put("purchasePrice", product.purchasePrice)
                    put("sellingPrice", product.sellingPrice)
                    put("stockQuantity", product.stockQuantity)
                    put("unit", product.unit)
                    put("lowStockThreshold", product.lowStockThreshold)
                    put("createdAt", product.createdAt)
                }
            )
        }
        root.put("products", productsArray)

        val txnsArray = JSONArray()
        for (txn in transactions) {
            txnsArray.put(
                JSONObject().apply {
                    put("id", txn.id)
                    put("customerId", txn.customerId)
                    put("type", txn.type)
                    put("amount", txn.amount)
                    put("dateMillis", txn.dateMillis)
                    put("note", txn.note)
                    put("createdAt", txn.createdAt)
                    if (txn.productId != null) put("productId", txn.productId)
                    if (txn.productName != null) put("productName", txn.productName)
                    if (txn.quantity != null) put("quantity", txn.quantity)
                    if (txn.unit != null) put("unit", txn.unit)
                    put("profit", txn.profit)
                }
            )
        }
        root.put("transactions", txnsArray)

        val cashSalesArray = JSONArray()
        for (sale in cashSales) {
            cashSalesArray.put(
                JSONObject().apply {
                    put("id", sale.id)
                    if (sale.productId != null) put("productId", sale.productId)
                    put("productName", sale.productName)
                    put("quantity", sale.quantity)
                    put("unit", sale.unit)
                    put("unitPurchasePrice", sale.unitPurchasePrice)
                    put("unitSellingPrice", sale.unitSellingPrice)
                    put("totalAmount", sale.totalAmount)
                    put("profit", sale.profit)
                    put("customerName", sale.customerName)
                    put("customerPhone", sale.customerPhone)
                    put("dateMillis", sale.dateMillis)
                    put("note", sale.note)
                    put("createdAt", sale.createdAt)
                }
            )
        }
        root.put("cashSales", cashSalesArray)

        return root.toString(2)
    }

    fun parseFromJson(jsonString: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(jsonString)
        val customersArray = root.getJSONArray("customers")
        val txnsArray = root.getJSONArray("transactions")
        val productsArray = root.optJSONArray("products")
        val cashSalesArray = root.optJSONArray("cashSales")

        val customers = mutableListOf<CustomerEntity>()
        val validCustomerIds = mutableSetOf<Long>()

        for (i in 0 until customersArray.length()) {
            val obj = customersArray.getJSONObject(i)
            val id = obj.getLong("id")
            val name = obj.getString("name").trim()
            val phone = obj.optString("phone", "").trim()
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            require(id > 0L && name.isNotBlank()) { "Invalid customer entry" }
            customers.add(
                CustomerEntity(
                    id = id,
                    name = name,
                    phone = phone,
                    createdAt = createdAt
                )
            )
            validCustomerIds.add(id)
        }

        val products = mutableListOf<ProductEntity>()
        if (productsArray != null) {
            for (i in 0 until productsArray.length()) {
                val obj = productsArray.getJSONObject(i)
                val id = obj.getLong("id")
                val name = obj.getString("name").trim()
                val purchasePrice = obj.optDouble("purchasePrice", 0.0)
                val sellingPrice = obj.optDouble("sellingPrice", 0.0)
                val stockQuantity = obj.optDouble("stockQuantity", 0.0)
                val unit = obj.optString("unit", "পিস").ifBlank { "পিস" }
                val lowStockThreshold = obj.optDouble("lowStockThreshold", 5.0)
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())

                require(id > 0L && name.isNotBlank()) { "Invalid product entry" }
                require(!purchasePrice.isNaN() && purchasePrice >= 0.0) { "Invalid purchase price" }
                require(!sellingPrice.isNaN() && sellingPrice >= 0.0) { "Invalid selling price" }
                require(!stockQuantity.isNaN() && stockQuantity >= 0.0) { "Invalid stock qty" }

                products.add(
                    ProductEntity(
                        id = id,
                        name = name,
                        purchasePrice = purchasePrice,
                        sellingPrice = sellingPrice,
                        stockQuantity = stockQuantity,
                        unit = unit,
                        lowStockThreshold = lowStockThreshold,
                        createdAt = createdAt
                    )
                )
            }
        }

        val transactions = mutableListOf<TransactionEntity>()
        for (i in 0 until txnsArray.length()) {
            val obj = txnsArray.getJSONObject(i)
            val id = obj.getLong("id")
            val customerId = obj.getLong("customerId")
            val type = obj.getString("type")
            val amount = obj.getDouble("amount")
            val dateMillis = obj.getLong("dateMillis")
            val note = obj.optString("note", "")
            val createdAt = obj.optLong("createdAt", dateMillis)
            val productId = if (obj.has("productId") && !obj.isNull("productId")) {
                obj.optLong("productId")
            } else null
            val productName = if (obj.has("productName") && !obj.isNull("productName")) {
                obj.optString("productName").takeIf { it.isNotBlank() }
            } else null
            val quantity = if (obj.has("quantity") && !obj.isNull("quantity")) {
                obj.optDouble("quantity").takeIf { !it.isNaN() && it > 0.0 }
            } else null
            val unit = if (obj.has("unit") && !obj.isNull("unit")) {
                obj.optString("unit").takeIf { it.isNotBlank() }
            } else null
            val profit = obj.optDouble("profit", 0.0).takeIf { !it.isNaN() } ?: 0.0

            require(customerId in validCustomerIds) { "Orphan transaction" }
            require(type == TransactionTypes.CREDIT || type == TransactionTypes.PAYMENT) {
                "Invalid transaction type"
            }
            require(!amount.isNaN() && !amount.isInfinite() && amount > 0.0) {
                "Invalid transaction amount"
            }

            transactions.add(
                TransactionEntity(
                    id = id,
                    customerId = customerId,
                    type = type,
                    amount = amount,
                    dateMillis = dateMillis,
                    note = note,
                    createdAt = createdAt,
                    productId = productId,
                    productName = productName,
                    quantity = quantity,
                    unit = unit,
                    profit = profit
                )
            )
        }

        val cashSales = mutableListOf<CashSaleEntity>()
        if (cashSalesArray != null) {
            for (i in 0 until cashSalesArray.length()) {
                val obj = cashSalesArray.getJSONObject(i)
                val id = obj.getLong("id")
                val productId = if (obj.has("productId") && !obj.isNull("productId")) {
                    obj.optLong("productId").takeIf { it > 0L }
                } else null
                val productName = obj.optString("productName", "").trim().ifEmpty { "নগদ বিক্রি" }
                val quantity = obj.optDouble("quantity", 1.0).takeIf { !it.isNaN() && it > 0.0 } ?: 1.0
                val unit = obj.optString("unit", "পিস").ifBlank { "পিস" }
                val unitPurchasePrice = obj.optDouble("unitPurchasePrice", 0.0).takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                val unitSellingPrice = obj.optDouble("unitSellingPrice", 0.0).takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                val totalAmount = obj.optDouble("totalAmount", 0.0)
                val profit = obj.optDouble("profit", 0.0).takeIf { !it.isNaN() } ?: 0.0
                val customerName = obj.optString("customerName", "")
                val customerPhone = obj.optString("customerPhone", "")
                val dateMillis = obj.optLong("dateMillis", System.currentTimeMillis())
                val note = obj.optString("note", "")
                val createdAt = obj.optLong("createdAt", dateMillis)

                require(id > 0L && !totalAmount.isNaN() && totalAmount > 0.0) { "Invalid cash sale" }
                cashSales.add(
                    CashSaleEntity(
                        id = id,
                        productId = productId,
                        productName = productName,
                        quantity = quantity,
                        unit = unit,
                        unitPurchasePrice = unitPurchasePrice,
                        unitSellingPrice = unitSellingPrice,
                        totalAmount = totalAmount,
                        profit = profit,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        dateMillis = dateMillis,
                        note = note,
                        createdAt = createdAt
                    )
                )
            }
        }

        val shopProfileObj = root.optJSONObject("shopProfile")
        val parsedProfile = if (shopProfileObj != null) {
            ShopProfile(
                shopName = shopProfileObj.optString("shopName", ShopProfile.DEFAULT_SHOP_NAME)
                    .ifBlank { ShopProfile.DEFAULT_SHOP_NAME },
                ownerName = shopProfileObj.optString("ownerName", ""),
                phone = shopProfileObj.optString("phone", ""),
                address = shopProfileObj.optString("address", "")
            )
        } else {
            val legacyShopName = root.optString("shopName", "").takeIf { it.isNotBlank() }
            legacyShopName?.let { ShopProfile(shopName = it) }
        }

        BackupPayload(
            customers = customers,
            transactions = transactions,
            products = products,
            cashSales = cashSales,
            shopProfile = parsedProfile,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            sourceLabel = "ফাইল"
        )
    }

    suspend fun createShareableBackupFileUri(
        context: Context,
        json: String,
        fileName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
            val file = File(backupDir, fileName)
            file.writeText(json, Charsets.UTF_8)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    suspend fun writeBackupToUri(context: Context, uri: Uri, json: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: error("Cannot open output stream")
                outputStream.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                    stream.flush()
                }
            }
        }

    suspend fun readBackupFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: error("Cannot open input stream")
                inputStream.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                }
            }
        }
}
