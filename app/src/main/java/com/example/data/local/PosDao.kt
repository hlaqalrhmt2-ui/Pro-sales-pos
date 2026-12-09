package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PosDao {
    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategoryById(categoryId: String)

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Query(
        """
        UPDATE products SET
            name = :name,
            sku = :sku,
            categoryId = :categoryId,
            categoryName = :categoryName,
            unit = :unit,
            price = :price,
            costPrice = :costPrice,
            quantity = :quantity,
            minStockThreshold = :minStockThreshold,
            imagePath = :imagePath,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :productId
        """
    )
    suspend fun updateProductDetails(
        productId: String,
        name: String,
        sku: String?,
        categoryId: String,
        categoryName: String,
        unit: String,
        price: Double,
        costPrice: Double,
        quantity: Long,
        minStockThreshold: Long,
        imagePath: String?,
        updatedAtMillis: Long
    )

    @Query("UPDATE products SET quantity = :quantity, updatedAtMillis = :updatedAtMillis WHERE id = :productId")
    suspend fun updateProductQuantity(productId: String, quantity: Long, updatedAtMillis: Long)

    @Query(
        "UPDATE products SET quantity = :quantity, totalSold = :totalSold, updatedAtMillis = :updatedAtMillis WHERE id = :productId"
    )
    suspend fun updateStockAfterSale(
        productId: String,
        quantity: Long,
        totalSold: Long,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProductById(productId: String)

    @Query("SELECT * FROM sales ORDER BY createdAtMillis DESC")
    fun observeSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE createdAtMillis >= :startMillis ORDER BY createdAtMillis DESC")
    fun observeSalesSince(startMillis: Long): Flow<List<SaleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId ORDER BY createdAtMillis ASC")
    suspend fun getSaleItems(saleId: String): List<SaleItemEntity>

    @Query("SELECT COUNT(*) FROM sales WHERE createdAtMillis >= :startMillis")
    suspend fun countSalesSince(startMillis: Long): Int

    @Query(
        """
        UPDATE products SET
            quantity = quantity + :qtyDelta,
            totalSold = CASE WHEN totalSold >= :qtyDelta THEN totalSold - :qtyDelta ELSE 0 END,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :productId
        """
    )
    suspend fun restoreStockAfterSaleDelete(
        productId: String,
        qtyDelta: Long,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM sales WHERE id = :saleId")
    suspend fun deleteSaleById(saleId: String)

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM products")
    suspend fun getAllProductsOnce(): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Query("SELECT * FROM sales")
    suspend fun getAllSalesOnce(): List<SaleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(sales: List<SaleEntity>)

    @Query("SELECT * FROM sale_items")
    suspend fun getAllSaleItemsOnce(): List<SaleItemEntity>

    @Query("DELETE FROM sale_items WHERE saleId = :saleId")
    suspend fun deleteSaleItemsBySaleId(saleId: String)
}
