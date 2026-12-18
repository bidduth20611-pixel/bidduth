package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {

    @Query(
        """
        SELECT 
            c.id AS id,
            c.name AS name,
            c.phone AS phone,
            c.createdAt AS createdAt,
            COALESCE(SUM(CASE WHEN t.type = 'CREDIT' THEN t.amount ELSE 0 END), 0.0) AS totalCredit,
            COALESCE(SUM(CASE WHEN t.type = 'PAYMENT' THEN t.amount ELSE 0 END), 0.0) AS totalPayment,
            COALESCE(SUM(CASE WHEN t.type = 'CREDIT' THEN t.amount WHEN t.type = 'PAYMENT' THEN -t.amount ELSE 0 END), 0.0) AS totalDue,
            COUNT(t.id) AS transactionCount,
            MAX(t.dateMillis) AS lastTransactionDate
        FROM customers c
        LEFT JOIN transactions t ON c.id = t.customerId
        GROUP BY c.id
        ORDER BY totalDue DESC, c.name ASC
        """
    )
    fun observeCustomerSummaries(): Flow<List<CustomerSummary>>

    @Query(
        """
        SELECT 
            c.id AS id,
            c.name AS name,
            c.phone AS phone,
            c.createdAt AS createdAt,
            COALESCE(SUM(CASE WHEN t.type = 'CREDIT' THEN t.amount ELSE 0 END), 0.0) AS totalCredit,
            COALESCE(SUM(CASE WHEN t.type = 'PAYMENT' THEN t.amount ELSE 0 END), 0.0) AS totalPayment,
            COALESCE(SUM(CASE WHEN t.type = 'CREDIT' THEN t.amount WHEN t.type = 'PAYMENT' THEN -t.amount ELSE 0 END), 0.0) AS totalDue,
            COUNT(t.id) AS transactionCount,
            MAX(t.dateMillis) AS lastTransactionDate
        FROM customers c
        LEFT JOIN transactions t ON c.id = t.customerId
        WHERE c.id = :customerId
        GROUP BY c.id
        """
    )
    fun observeCustomerSummary(customerId: Long): Flow<CustomerSummary?>

    @Query("SELECT * FROM transactions WHERE customerId = :customerId ORDER BY dateMillis DESC, createdAt DESC, id DESC")
    fun observeTransactionsForCustomer(customerId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM cash_sales ORDER BY dateMillis DESC, createdAt DESC, id DESC")
    fun observeAllCashSales(): Flow<List<CashSaleEntity>>

    @Query("SELECT * FROM products ORDER BY (stockQuantity <= lowStockThreshold) DESC, name ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: Long): ProductEntity?

    @Query("SELECT * FROM transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getTransactionById(transactionId: Long): TransactionEntity?

    @Query("SELECT * FROM cash_sales WHERE id = :cashSaleId LIMIT 1")
    suspend fun getCashSaleById(cashSaleId: Long): CashSaleEntity?

    @Query("SELECT COUNT(*) FROM customers")
    suspend fun getCustomerCount(): Int

    @Query("SELECT COUNT(*) FROM products")
    suspend fun getProductCount(): Int

    @Query("SELECT COUNT(*) FROM cash_sales")
    suspend fun getCashSaleCount(): Int

    @Query("SELECT * FROM customers ORDER BY id ASC")
    suspend fun getAllCustomersOnce(): List<CustomerEntity>

    @Query("SELECT * FROM transactions ORDER BY id ASC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM cash_sales ORDER BY id ASC")
    suspend fun getAllCashSalesOnce(): List<CashSaleEntity>

    @Query("SELECT * FROM products ORDER BY id ASC")
    suspend fun getAllProductsOnce(): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomerById(customerId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProductById(productId: Long)

    @Query("UPDATE products SET stockQuantity = MAX(0.0, stockQuantity - :deductQty) WHERE id = :productId")
    suspend fun deductProductStock(productId: Long, deductQty: Double)

    @Query("UPDATE products SET stockQuantity = stockQuantity + :addQty WHERE id = :productId")
    suspend fun addProductStock(productId: Long, addQty: Double)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransactionById(transactionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashSale(cashSale: CashSaleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashSales(cashSales: List<CashSaleEntity>)

    @Query("DELETE FROM cash_sales WHERE id = :cashSaleId")
    suspend fun deleteCashSaleById(cashSaleId: Long)

    @Transaction
    suspend fun insertTransactionAndDeductStock(transaction: TransactionEntity) {
        insertTransaction(transaction)
        val pid = transaction.productId
        val qty = transaction.quantity
        if (transaction.type == TransactionTypes.CREDIT && pid != null && qty != null && qty > 0.0) {
            deductProductStock(pid, qty)
        }
    }

    @Transaction
    suspend fun deleteTransactionAndRestoreStock(transactionId: Long) {
        val existing = getTransactionById(transactionId)
        deleteTransactionById(transactionId)
        val pid = existing?.productId
        val qty = existing?.quantity
        if (existing != null && existing.type == TransactionTypes.CREDIT && pid != null && qty != null && qty > 0.0) {
            addProductStock(pid, qty)
        }
    }

    @Transaction
    suspend fun insertCashSaleAndDeductStock(cashSale: CashSaleEntity): Long {
        val insertedId = insertCashSale(cashSale)
        val pid = cashSale.productId
        if (pid != null && cashSale.quantity > 0.0) {
            deductProductStock(pid, cashSale.quantity)
        }
        return insertedId
    }

    @Transaction
    suspend fun deleteCashSaleAndRestoreStock(cashSaleId: Long) {
        val existing = getCashSaleById(cashSaleId)
        deleteCashSaleById(cashSaleId)
        val pid = existing?.productId
        if (existing != null && pid != null && existing.quantity > 0.0) {
            addProductStock(pid, existing.quantity)
        }
    }

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Query("DELETE FROM cash_sales")
    suspend fun deleteAllCashSales()

    @Query("DELETE FROM customers")
    suspend fun deleteAllCustomers()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(customers: List<CustomerEntity>)

    @Transaction
    suspend fun replaceAllData(
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        products: List<ProductEntity>,
        cashSales: List<CashSaleEntity>
    ) {
        deleteAllTransactions()
        deleteAllCashSales()
        deleteAllCustomers()
        deleteAllProducts()
        insertCustomers(customers)
        insertProducts(products)
        insertTransactions(transactions)
        insertCashSales(cashSales)
    }
}
