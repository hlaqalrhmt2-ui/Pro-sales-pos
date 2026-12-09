package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.StoreSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب جوجل للمزامنة السحابية.")
    }

    private fun validateId(id: String) {
        require(ID_REGEX.matches(id)) { "معرف السجل غير صالح للمزامنة: $id" }
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    fun observeCategories(userId: String): Flow<List<CloudCategory>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تغير الحساب المسجل." }
        val path = "users/$uid/categories"
        emitAll(
            userRoot(uid).collection("categories")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeProducts(userId: String): Flow<List<CloudProduct>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تغير الحساب المسجل." }
        val path = "users/$uid/products"
        emitAll(
            userRoot(uid).collection("products")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudProduct::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeSales(userId: String): Flow<List<CloudSale>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تغير الحساب المسجل." }
        val path = "users/$uid/sales"
        emitAll(
            userRoot(uid).collection("sales")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudSale::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeSaleItems(userId: String): Flow<List<CloudSaleItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تغير الحساب المسجل." }
        val path = "users/$uid/saleItems"
        emitAll(
            userRoot(uid).collection("saleItems")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudSaleItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeStoreSettings(userId: String): Flow<CloudStoreSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تغير الحساب المسجل." }
        val path = "users/$uid/settings/store"
        emitAll(
            userRoot(uid).collection("settings").document("store")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CloudStoreSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                }
        )
    }

    suspend fun upsertCategory(category: CloudCategory): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/${category.id}"
        return try {
            val uid = requireUserId()
            validateId(category.id)
            val docRef = userRoot(uid).collection("categories").document(category.id)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(category.toUpdateMap()).await()
            } else {
                docRef.set(category.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$categoryId"
        return try {
            val uid = requireUserId()
            validateId(categoryId)
            val docRef = userRoot(uid).collection("categories").document(categoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertProduct(product: CloudProduct): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/${product.id}"
        return try {
            val uid = requireUserId()
            validateId(product.id)
            val docRef = userRoot(uid).collection("products").document(product.id)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(product.toUpdateMap()).await()
            } else {
                docRef.set(product.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            validateId(productId)
            val docRef = userRoot(uid).collection("products").document(productId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordSaleWithItemsAndStock(
        sale: CloudSale,
        items: List<CloudSaleItem>,
        updatedProducts: List<CloudProduct>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sales/${sale.id}"
        return try {
            val uid = requireUserId()
            validateId(sale.id)
            val root = userRoot(uid)
            val batch = db.batch()

            val saleRef = root.collection("sales").document(sale.id)
            docPath = saleRef.path
            batch.set(saleRef, sale.toCreateMap(uid))

            items.forEach { item ->
                validateId(item.id)
                val itemRef = root.collection("saleItems").document(item.id)
                batch.set(itemRef, item.toCreateMap(uid))
            }

            updatedProducts.forEach { product ->
                validateId(product.id)
                val prodRef = root.collection("products").document(product.id)
                val existing = prodRef.get().await()
                if (existing.exists()) {
                    batch.update(prodRef, product.toUpdateMap())
                } else {
                    batch.set(prodRef, product.toCreateMap(uid))
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSaleWithItemsAndStock(
        saleId: String,
        saleItemIds: List<String>,
        restoredProducts: List<CloudProduct>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sales/$saleId"
        return try {
            val uid = requireUserId()
            validateId(saleId)
            val root = userRoot(uid)
            val batch = db.batch()

            val saleRef = root.collection("sales").document(saleId)
            docPath = saleRef.path
            batch.delete(saleRef)

            saleItemIds.forEach { itemId ->
                validateId(itemId)
                batch.delete(root.collection("saleItems").document(itemId))
            }

            restoredProducts.forEach { product ->
                validateId(product.id)
                val prodRef = root.collection("products").document(product.id)
                val existing = prodRef.get().await()
                if (existing.exists()) {
                    batch.update(prodRef, product.toUpdateMap())
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertStoreSettings(settings: StoreSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/store"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("settings").document("store")
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(CloudStoreSettings.updateMap(settings)).await()
            } else {
                docRef.set(CloudStoreSettings.createMap(uid, settings)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchAllCloudIdsSnapshot(userId: String): CloudSnapshotData? {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير الحساب المسجل." }
            val root = userRoot(uid)
            val cats = root.collection("categories").get().await()
                .toObjects(CloudCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val prods = root.collection("products").get().await()
                .toObjects(CloudProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val sales = root.collection("sales").get().await()
                .toObjects(CloudSale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val items = root.collection("saleItems").get().await()
                .toObjects(CloudSaleItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val settingsSnap = root.collection("settings").document("store").get().await()
            val cloudSettings = if (settingsSnap.exists()) {
                settingsSnap.toObject(
                    CloudStoreSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            CloudSnapshotData(
                categories = cats,
                products = prods,
                sales = sales,
                saleItems = items,
                storeSettings = cloudSettings
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            null
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw (firestoreError ?: error)
    }

    companion object {
        private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}

data class CloudSnapshotData(
    val categories: List<CloudCategory>,
    val products: List<CloudProduct>,
    val sales: List<CloudSale>,
    val saleItems: List<CloudSaleItem>,
    val storeSettings: CloudStoreSettings?
)
