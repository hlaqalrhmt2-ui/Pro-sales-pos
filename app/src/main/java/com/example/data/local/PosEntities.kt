package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Category
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.SaleItem

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val createdAtMillis: Long
) {
    fun toDomain(): Category = Category(
        id = id,
        name = name,
        colorHex = colorHex,
        createdAtMillis = createdAtMillis
    )
}

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sku: String?,
    val categoryId: String,
    val categoryName: String,
    val unit: String,
    val price: Double,
    val costPrice: Double,
    val quantity: Long,
    val minStockThreshold: Long,
    val totalSold: Long,
    val imagePath: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): Product = Product(
        id = id,
        name = name,
        sku = sku,
        categoryId = categoryId,
        categoryName = categoryName,
        unit = unit,
        price = price,
        costPrice = costPrice,
        quantity = quantity,
        minStockThreshold = minStockThreshold,
        totalSold = totalSold,
        imagePath = imagePath,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(
    tableName = "sales",
    indices = [Index(value = ["createdAtMillis"])]
)
data class SaleEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val orderNumber: String = "",
    val orderType: String = "TAKEAWAY",
    val customerName: String? = null,
    val subtotalAmount: Double,
    val discountAmount: Double,
    val taxAmount: Double,
    val totalAmount: Double,
    val estimatedProfit: Double,
    val currencyCode: String,
    val itemCount: Long,
    val totalUnits: Long,
    val paymentMethod: String,
    val note: String?,
    val createdAtMillis: Long
) {
    fun toDomain(): Sale = Sale(
        id = id,
        invoiceNumber = invoiceNumber,
        orderNumber = orderNumber,
        orderType = orderType,
        customerName = customerName,
        subtotalAmount = subtotalAmount,
        discountAmount = discountAmount,
        taxAmount = taxAmount,
        totalAmount = totalAmount,
        estimatedProfit = estimatedProfit,
        currencyCode = currencyCode,
        itemCount = itemCount,
        totalUnits = totalUnits,
        paymentMethod = paymentMethod,
        note = note,
        createdAtMillis = createdAtMillis
    )
}

@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["saleId"])]
)
data class SaleItemEntity(
    @PrimaryKey val id: String,
    val saleId: String,
    val productId: String,
    val productName: String,
    val unitPrice: Double,
    val costPrice: Double,
    val quantity: Long,
    val lineTotal: Double,
    val addOns: String? = null,
    val createdAtMillis: Long
) {
    fun toDomain(): SaleItem = SaleItem(
        id = id,
        saleId = saleId,
        productId = productId,
        productName = productName,
        unitPrice = unitPrice,
        costPrice = costPrice,
        quantity = quantity,
        lineTotal = lineTotal,
        addOns = addOns,
        createdAtMillis = createdAtMillis
    )
}
