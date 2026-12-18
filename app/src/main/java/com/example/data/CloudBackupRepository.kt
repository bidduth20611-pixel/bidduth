package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class FirestoreOperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

data class CloudBackupMeta(
    val shopName: String,
    val lastBackupMillis: Long,
    val customerCount: Int,
    val productCount: Int,
    val transactionCount: Int,
    val cashSaleCount: Int
)

/**
 * User-scoped Cloud Auto-Backup & Restore repository backed by Firebase Firestore
 * (authenticated via Google Sign-In / Gmail).
 *
 * NOTE ON OPTIONAL GOOGLE DRIVE REST API EXTENSION:
 * Currently, automatic cloud backup syncs structured records directly to the user's
 * isolated Firestore cloud space under `/users/{uid}/...` (requiring zero extra OAuth
 * scopes), while Drive file export is supported via Android's native Google Drive share
 * & SAF Storage Access Framework.
 *
 * To optionally upload raw `.json` files directly via the Google Drive REST API v3:
 * 1. Enable "Google Drive API" in Google Cloud Console for this project.
 * 2. Request the `https://www.googleapis.com/auth/drive.file` scope using
 *    `AuthorizationClient` (`com.google.android.gms:play-services-auth`).
 * 3. Send a multipart POST to `https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart`
 *    with the JSON string produced by `BackupManager.serializeToJson(...)`.
 */
class CloudBackupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun handleFirestoreError(
        error: Exception,
        operationType: FirestoreOperationType,
        path: String
    ) {
        val user = auth.currentUser
        val providerArray = JSONArray()
        user?.providerData?.forEach { info ->
            providerArray.put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("email", info.email ?: "")
                }
            )
        }
        val payload = JSONObject().apply {
            put("error", error.message ?: error.toString())
            put("operationType", operationType.name.lowercase())
            put("path", path)
            put("authInfo", JSONObject().apply {
                put("userId", user?.uid ?: "")
                put("email", user?.email ?: "")
                put("providerInfo", providerArray)
            })
        }
        Log.e(TAG, "Firestore Error: $payload", error)
    }

    suspend fun uploadFullBackup(
        snapshot: FullShopSnapshot,
        autoBackupEnabled: Boolean
    ): Result<CloudBackupMeta> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("User not signed in"))
        val userRoot = db.collection("users").document(uid)
        val basePath = "users/$uid"

        try {
            val pendingOps = mutableListOf<BatchOp>()

            // 1. Sync customers & remove deleted local customers from cloud
            val customerCol = userRoot.collection("customers")
            val existingCustomerIds = customerCol.get().await().documents.map { it.id }.toSet()
            val targetCustomerIds = snapshot.customers.map { "c_${it.id}" }.toSet()
            for (staleId in existingCustomerIds - targetCustomerIds) {
                pendingOps.add(BatchOp.Delete(customerCol.document(staleId)))
            }
            for (c in snapshot.customers) {
                val safeName = c.name.trim().ifEmpty { "কাস্টমার" }.take(120)
                pendingOps.add(
                    BatchOp.Set(
                        ref = customerCol.document("c_${c.id}"),
                        data = mapOf(
                            "localId" to c.id,
                            "name" to safeName,
                            "phone" to c.phone.trim().take(40),
                            "createdAtMillis" to maxOf(0L, c.createdAt),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            // 2. Sync products & remove deleted local products from cloud
            val productCol = userRoot.collection("products")
            val existingProductIds = productCol.get().await().documents.map { it.id }.toSet()
            val targetProductIds = snapshot.products.map { "p_${it.id}" }.toSet()
            for (staleId in existingProductIds - targetProductIds) {
                pendingOps.add(BatchOp.Delete(productCol.document(staleId)))
            }
            for (p in snapshot.products) {
                val safeName = p.name.trim().ifEmpty { "পণ্য" }.take(120)
                val safeUnit = p.unit.trim().ifEmpty { "পিস" }.take(30)
                pendingOps.add(
                    BatchOp.Set(
                        ref = productCol.document("p_${p.id}"),
                        data = mapOf(
                            "localId" to p.id,
                            "name" to safeName,
                            "purchasePrice" to maxOf(0.0, p.purchasePrice),
                            "sellingPrice" to maxOf(0.0, p.sellingPrice),
                            "stockQuantity" to maxOf(0.0, p.stockQuantity),
                            "unit" to safeUnit,
                            "lowStockThreshold" to maxOf(0.0, p.lowStockThreshold),
                            "createdAtMillis" to maxOf(0L, p.createdAt),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            // 3. Sync credit/payment transactions & remove deleted ones
            val txnCol = userRoot.collection("transactions")
            val existingTxnIds = txnCol.get().await().documents.map { it.id }.toSet()
            val targetTxnIds = snapshot.transactions.map { "t_${it.id}" }.toSet()
            for (staleId in existingTxnIds - targetTxnIds) {
                pendingOps.add(BatchOp.Delete(txnCol.document(staleId)))
            }
            for (t in snapshot.transactions) {
                if (t.amount <= 0.0 || t.customerId < 1L) continue
                val unitPrice = if (t.quantity != null && t.quantity > 0.0) {
                    maxOf(0.0, t.amount / t.quantity)
                } else {
                    0.0
                }
                pendingOps.add(
                    BatchOp.Set(
                        ref = txnCol.document("t_${t.id}"),
                        data = mapOf(
                            "localId" to t.id,
                            "customerLocalId" to t.customerId,
                            "type" to if (t.type == TransactionTypes.PAYMENT) TransactionTypes.PAYMENT else TransactionTypes.CREDIT,
                            "amount" to t.amount,
                            "dateMillis" to maxOf(0L, t.dateMillis),
                            "note" to t.note.take(300),
                            "productLocalId" to maxOf(0L, t.productId ?: 0L),
                            "productName" to (t.productName ?: "").take(120),
                            "quantity" to maxOf(0.0, t.quantity ?: 0.0),
                            "unitPrice" to unitPrice,
                            "profit" to t.profit,
                            "createdAtMillis" to maxOf(0L, t.createdAt),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            // 4. Sync cash sales & remove deleted ones
            val cashCol = userRoot.collection("cash_sales")
            val existingCashIds = cashCol.get().await().documents.map { it.id }.toSet()
            val targetCashIds = snapshot.cashSales.map { "s_${it.id}" }.toSet()
            for (staleId in existingCashIds - targetCashIds) {
                pendingOps.add(BatchOp.Delete(cashCol.document(staleId)))
            }
            for (s in snapshot.cashSales) {
                if (s.totalAmount <= 0.0 || s.quantity <= 0.0) continue
                pendingOps.add(
                    BatchOp.Set(
                        ref = cashCol.document("s_${s.id}"),
                        data = mapOf(
                            "localId" to s.id,
                            "productLocalId" to maxOf(0L, s.productId ?: 0L),
                            "productName" to s.productName.trim().ifEmpty { "নগদ বিক্রি" }.take(120),
                            "quantity" to s.quantity,
                            "unit" to s.unit.trim().ifEmpty { "পিস" }.take(30),
                            "unitPurchasePrice" to maxOf(0.0, s.unitPurchasePrice),
                            "unitSellingPrice" to maxOf(0.0, s.unitSellingPrice),
                            "totalAmount" to s.totalAmount,
                            "profit" to s.profit,
                            "customerName" to s.customerName.trim().take(120),
                            "customerPhone" to s.customerPhone.trim().take(40),
                            "dateMillis" to maxOf(0L, s.dateMillis),
                            "note" to s.note.take(300),
                            "createdAtMillis" to maxOf(0L, s.createdAt),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            // 5. Commit metadata & shop profile document last
            val profileRef = userRoot.collection("meta").document("shop_profile")
            pendingOps.add(
                BatchOp.Set(
                    ref = profileRef,
                    data = mapOf(
                        "shopName" to snapshot.shopProfile.displayShopName.take(120),
                        "ownerName" to snapshot.shopProfile.ownerName.trim().take(120),
                        "phone" to snapshot.shopProfile.phone.trim().take(40),
                        "address" to snapshot.shopProfile.address.trim().take(250),
                        "autoBackupEnabled" to autoBackupEnabled,
                        "customerCount" to snapshot.customers.size,
                        "transactionCount" to snapshot.transactions.size,
                        "productCount" to snapshot.products.size,
                        "cashSaleCount" to snapshot.cashSales.size,
                        "lastBackupAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            // Execute in safe chunks of 400 operations (Firestore limit is 500 per batch)
            for (chunk in pendingOps.chunked(400)) {
                val batch = db.batch()
                for (op in chunk) {
                    when (op) {
                        is BatchOp.Set -> batch.set(op.ref, op.data)
                        is BatchOp.Delete -> batch.delete(op.ref)
                    }
                }
                batch.commit().await()
            }

            val now = System.currentTimeMillis()
            Result.success(
                CloudBackupMeta(
                    shopName = snapshot.shopProfile.displayShopName,
                    lastBackupMillis = now,
                    customerCount = snapshot.customers.size,
                    productCount = snapshot.products.size,
                    transactionCount = snapshot.transactions.size,
                    cashSaleCount = snapshot.cashSales.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudMeta(): Result<CloudBackupMeta?> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("User not signed in"))
        val path = "users/$uid/meta/shop_profile"
        try {
            val snap = db.collection("users").document(uid)
                .collection("meta").document("shop_profile")
                .get()
                .await()
            if (!snap.exists()) {
                return@withContext Result.success(null)
            }
            val lastBackupTs = snap.getTimestamp("lastBackupAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(
                CloudBackupMeta(
                    shopName = snap.getString("shopName")?.ifBlank { ShopProfile.DEFAULT_SHOP_NAME }
                        ?: ShopProfile.DEFAULT_SHOP_NAME,
                    lastBackupMillis = lastBackupTs?.toDate()?.time ?: System.currentTimeMillis(),
                    customerCount = (snap.getLong("customerCount") ?: 0L).toInt(),
                    productCount = (snap.getLong("productCount") ?: 0L).toInt(),
                    transactionCount = (snap.getLong("transactionCount") ?: 0L).toInt(),
                    cashSaleCount = (snap.getLong("cashSaleCount") ?: 0L).toInt()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudBackupPayload(): Result<BackupPayload?> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("User not signed in"))
        val userRoot = db.collection("users").document(uid)
        val basePath = "users/$uid"
        try {
            val profileSnap = userRoot.collection("meta").document("shop_profile").get().await()
            val customerSnaps = userRoot.collection("customers").get().await()
            val productSnaps = userRoot.collection("products").get().await()
            val txnSnaps = userRoot.collection("transactions").get().await()
            val cashSnaps = userRoot.collection("cash_sales").get().await()

            if (!profileSnap.exists() &&
                customerSnaps.isEmpty &&
                productSnaps.isEmpty &&
                txnSnaps.isEmpty &&
                cashSnaps.isEmpty
            ) {
                return@withContext Result.success(null)
            }

            val shopProfile = if (profileSnap.exists()) {
                ShopProfile(
                    shopName = profileSnap.getString("shopName")?.ifBlank { ShopProfile.DEFAULT_SHOP_NAME }
                        ?: ShopProfile.DEFAULT_SHOP_NAME,
                    ownerName = profileSnap.getString("ownerName") ?: "",
                    phone = profileSnap.getString("phone") ?: "",
                    address = profileSnap.getString("address") ?: ""
                )
            } else {
                null
            }

            val customers = customerSnaps.documents.mapNotNull { doc ->
                val localId = doc.getLong("localId") ?: return@mapNotNull null
                val name = doc.getString("name")?.trim().orEmpty()
                if (localId < 1L || name.isBlank()) return@mapNotNull null
                CustomerEntity(
                    id = localId,
                    name = name,
                    phone = doc.getString("phone") ?: "",
                    createdAt = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()
                )
            }.sortedBy { it.id }

            val validCustomerIds = customers.map { it.id }.toSet()

            val products = productSnaps.documents.mapNotNull { doc ->
                val localId = doc.getLong("localId") ?: return@mapNotNull null
                val name = doc.getString("name")?.trim().orEmpty()
                if (localId < 1L || name.isBlank()) return@mapNotNull null
                ProductEntity(
                    id = localId,
                    name = name,
                    purchasePrice = doc.getDouble("purchasePrice") ?: 0.0,
                    sellingPrice = doc.getDouble("sellingPrice") ?: 0.0,
                    stockQuantity = doc.getDouble("stockQuantity") ?: 0.0,
                    unit = doc.getString("unit")?.ifBlank { "পিস" } ?: "পিস",
                    lowStockThreshold = doc.getDouble("lowStockThreshold") ?: 5.0,
                    createdAt = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()
                )
            }.sortedBy { it.id }

            val productUnitById = products.associate { it.id to it.unit }

            val transactions = txnSnaps.documents.mapNotNull { doc ->
                val localId = doc.getLong("localId") ?: return@mapNotNull null
                val customerLocalId = doc.getLong("customerLocalId") ?: return@mapNotNull null
                val amount = doc.getDouble("amount") ?: return@mapNotNull null
                val type = doc.getString("type") ?: return@mapNotNull null
                if (localId < 1L || customerLocalId !in validCustomerIds || amount <= 0.0) {
                    return@mapNotNull null
                }
                val productLocalId = (doc.getLong("productLocalId") ?: 0L).takeIf { it > 0L }
                val qty = (doc.getDouble("quantity") ?: 0.0).takeIf { it > 0.0 }
                val prodName = doc.getString("productName")?.takeIf { it.isNotBlank() }
                TransactionEntity(
                    id = localId,
                    customerId = customerLocalId,
                    type = if (type == TransactionTypes.PAYMENT) TransactionTypes.PAYMENT else TransactionTypes.CREDIT,
                    amount = amount,
                    dateMillis = doc.getLong("dateMillis") ?: System.currentTimeMillis(),
                    note = doc.getString("note") ?: "",
                    createdAt = doc.getLong("createdAtMillis") ?: System.currentTimeMillis(),
                    productId = productLocalId,
                    productName = prodName,
                    quantity = qty,
                    unit = productLocalId?.let { productUnitById[it] },
                    profit = doc.getDouble("profit") ?: 0.0
                )
            }.sortedBy { it.id }

            val cashSales = cashSnaps.documents.mapNotNull { doc ->
                val localId = doc.getLong("localId") ?: return@mapNotNull null
                val totalAmount = doc.getDouble("totalAmount") ?: return@mapNotNull null
                val qty = doc.getDouble("quantity") ?: return@mapNotNull null
                if (localId < 1L || totalAmount <= 0.0 || qty <= 0.0) return@mapNotNull null
                val productLocalId = (doc.getLong("productLocalId") ?: 0L).takeIf { it > 0L }
                CashSaleEntity(
                    id = localId,
                    productId = productLocalId,
                    productName = doc.getString("productName")?.ifBlank { "নগদ বিক্রি" } ?: "নগদ বিক্রি",
                    quantity = qty,
                    unit = doc.getString("unit")?.ifBlank { "পিস" } ?: "পিস",
                    unitPurchasePrice = doc.getDouble("unitPurchasePrice") ?: 0.0,
                    unitSellingPrice = doc.getDouble("unitSellingPrice") ?: 0.0,
                    totalAmount = totalAmount,
                    profit = doc.getDouble("profit") ?: 0.0,
                    customerName = doc.getString("customerName") ?: "",
                    customerPhone = doc.getString("customerPhone") ?: "",
                    dateMillis = doc.getLong("dateMillis") ?: System.currentTimeMillis(),
                    note = doc.getString("note") ?: "",
                    createdAt = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()
                )
            }.sortedBy { it.id }

            val exportedAt = profileSnap
                .getTimestamp("lastBackupAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: System.currentTimeMillis()

            Result.success(
                BackupPayload(
                    customers = customers,
                    transactions = transactions,
                    products = products,
                    cashSales = cashSales,
                    shopProfile = shopProfile,
                    exportedAt = exportedAt,
                    sourceLabel = "জিমেইল ক্লাউড ব্যাকআপ"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.LIST, basePath)
            Result.failure(e)
        }
    }

    private sealed interface BatchOp {
        data class Set(val ref: DocumentReference, val data: Map<String, Any>) : BatchOp
        data class Delete(val ref: DocumentReference) : BatchOp
    }

    private companion object {
        const val TAG = "CloudBackupRepo"
    }
}
