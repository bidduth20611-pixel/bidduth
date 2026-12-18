package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object TransactionTypes {
    const val CREDIT = "CREDIT"   // বাকি দিলাম
    const val PAYMENT = "PAYMENT" // টাকা পেলাম
}

object ProductUnits {
    val ALL = listOf("পিস", "কেজি", "লিটার", "প্যাকেট", "বস্তা", "বক্স", "ডজন", "পাতা")
}

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val purchasePrice: Double,
    val sellingPrice: Double,
    val stockQuantity: Double,
    val unit: String = "পিস",
    val lowStockThreshold: Double = 5.0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val profitPerUnit: Double
        get() = sellingPrice - purchasePrice

    val stockValue: Double
        get() = purchasePrice * stockQuantity

    val isOutOfStock: Boolean
        get() = stockQuantity <= 0.0001

    val isLowStock: Boolean
        get() = stockQuantity <= lowStockThreshold
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["dateMillis"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val type: String, // TransactionTypes.CREDIT or TransactionTypes.PAYMENT
    val amount: Double,
    val dateMillis: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val productId: Long? = null,
    val productName: String? = null,
    val quantity: Double? = null,
    val unit: String? = null,
    val profit: Double = 0.0
)

@Entity(
    tableName = "cash_sales",
    indices = [Index(value = ["dateMillis"])]
)
data class CashSaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val productId: Long? = null,
    val productName: String,
    val quantity: Double,
    val unit: String = "পিস",
    val unitPurchasePrice: Double = 0.0,
    val unitSellingPrice: Double,
    val totalAmount: Double,
    val profit: Double = 0.0,
    val customerName: String = "",
    val customerPhone: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class CustomerSummary(
    val id: Long,
    val name: String,
    val phone: String,
    val createdAt: Long,
    val totalCredit: Double,
    val totalPayment: Double,
    val totalDue: Double,
    val transactionCount: Int,
    val lastTransactionDate: Long?
)

data class HomeDashboardStats(
    val totalDue: Double = 0.0,
    val todayCredit: Double = 0.0,
    val todayCollection: Double = 0.0,
    val todayCashSales: Double = 0.0,
    val totalStockValue: Double = 0.0,
    val todayProfit: Double = 0.0,
    val customerCount: Int = 0,
    val transactionCount: Int = 0,
    val productCount: Int = 0,
    val cashSaleCount: Int = 0,
    val lowStockCount: Int = 0
)

data class ShopProfile(
    val shopName: String = DEFAULT_SHOP_NAME,
    val ownerName: String = "",
    val phone: String = "",
    val address: String = ""
) {
    val displayShopName: String
        get() = shopName.trim().ifEmpty { DEFAULT_SHOP_NAME }

    val hasCustomDetails: Boolean
        get() = ownerName.isNotBlank() || phone.isNotBlank() || address.isNotBlank()

    companion object {
        const val DEFAULT_SHOP_NAME = "বাকির খাতা"
    }
}
