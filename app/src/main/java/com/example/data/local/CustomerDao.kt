package com.example.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CustomerStatsRow(
    @Embedded val customer: CustomerEntity,
    val transactionCount: Int,
    val totalBillingPaise: Long
)

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE ASC")
    fun observeAllCustomers(): Flow<List<CustomerEntity>>

    @Query(
        """
        SELECT c.*, 
               COUNT(b.id) AS transactionCount, 
               COALESCE(SUM(b.grandTotalPaise), 0) AS totalBillingPaise
        FROM customers c
        LEFT JOIN bill_transactions b ON b.customerId = c.id
        GROUP BY c.id
        ORDER BY totalBillingPaise DESC, c.name COLLATE NOCASE ASC
        """
    )
    fun observeCustomersWithStats(): Flow<List<CustomerStatsRow>>

    @Query("SELECT * FROM customers")
    suspend fun getAllOnce(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomerEntity?

    @Query(
        "SELECT * FROM customers WHERE name = :name AND accountNumber = :accountNumber LIMIT 1"
    )
    suspend fun findByNameAndAccount(name: String, accountNumber: String): CustomerEntity?

    @Query("SELECT COUNT(*) FROM customers")
    fun observeCustomerCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM customers")
    suspend fun deleteAll()
}
