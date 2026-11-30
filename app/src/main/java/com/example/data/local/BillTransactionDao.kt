package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class DailySummaryRow(
    val billingDateIso: String,
    val transactionCount: Int,
    val totalTaxablePaise: Long,
    val totalSgstPaise: Long,
    val totalCgstPaise: Long,
    val grandTotalPaise: Long
)

data class AccountSummaryRow(
    val accountNumberSnapshot: String,
    val transactionCount: Int,
    val totalTaxablePaise: Long,
    val totalSgstPaise: Long,
    val totalCgstPaise: Long,
    val grandTotalPaise: Long
)

@Dao
interface BillTransactionDao {
    @Query("SELECT * FROM bill_transactions ORDER BY billingDateIso DESC, serialNumber DESC")
    fun observeAllTransactions(): Flow<List<BillTransactionEntity>>

    @Query("SELECT * FROM bill_transactions ORDER BY serialNumber ASC")
    suspend fun getAllOnce(): List<BillTransactionEntity>

    @Query("SELECT * FROM bill_transactions WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<BillTransactionEntity?>

    @Query("SELECT * FROM bill_transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BillTransactionEntity?

    @Query("SELECT * FROM bill_transactions WHERE customerId = :customerId ORDER BY billingDateIso DESC, serialNumber DESC")
    fun observeByCustomerId(customerId: Long): Flow<List<BillTransactionEntity>>

    @Query("SELECT * FROM bill_transactions WHERE accountNumberSnapshot = :accountNumber ORDER BY billingDateIso DESC, serialNumber DESC")
    fun observeByAccountNumber(accountNumber: String): Flow<List<BillTransactionEntity>>

    @Query("SELECT * FROM bill_transactions WHERE billingDateIso = :dateIso ORDER BY serialNumber DESC")
    fun observeByDate(dateIso: String): Flow<List<BillTransactionEntity>>

    @Query(
        """
        SELECT billingDateIso,
               COUNT(*) AS transactionCount,
               COALESCE(SUM(taxableAmountPaise), 0) AS totalTaxablePaise,
               COALESCE(SUM(sgstAmountPaise), 0) AS totalSgstPaise,
               COALESCE(SUM(cgstAmountPaise), 0) AS totalCgstPaise,
               COALESCE(SUM(grandTotalPaise), 0) AS grandTotalPaise
        FROM bill_transactions
        GROUP BY billingDateIso
        ORDER BY billingDateIso DESC
        """
    )
    fun observeDailySummaries(): Flow<List<DailySummaryRow>>

    @Query(
        """
        SELECT accountNumberSnapshot,
               COUNT(*) AS transactionCount,
               COALESCE(SUM(taxableAmountPaise), 0) AS totalTaxablePaise,
               COALESCE(SUM(sgstAmountPaise), 0) AS totalSgstPaise,
               COALESCE(SUM(cgstAmountPaise), 0) AS totalCgstPaise,
               COALESCE(SUM(grandTotalPaise), 0) AS grandTotalPaise
        FROM bill_transactions
        GROUP BY accountNumberSnapshot
        ORDER BY grandTotalPaise DESC, accountNumberSnapshot ASC
        """
    )
    fun observeAccountSummaries(): Flow<List<AccountSummaryRow>>

    @Query("SELECT COALESCE(MAX(serialNumber), 0) FROM bill_transactions")
    fun observeMaxSerialNumber(): Flow<Long>

    @Query("SELECT COALESCE(MAX(serialNumber), 0) FROM bill_transactions")
    suspend fun getMaxSerialNumber(): Long

    @Query("SELECT serialNumber FROM bill_transactions")
    suspend fun getAllSerialNumbers(): List<Long>

    @Query("SELECT COUNT(*) FROM bill_transactions WHERE serialNumber = :serialNumber AND id != :excludeId")
    suspend fun countBySerialExcludingId(serialNumber: Long, excludeId: Long): Int

    @Query("SELECT COUNT(*) FROM bill_transactions WHERE invoiceNumber = :invoiceNumber AND id != :excludeId")
    suspend fun countByInvoiceExcludingId(invoiceNumber: String, excludeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: BillTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreBatch(transactions: List<BillTransactionEntity>): List<Long>

    @Update
    suspend fun update(transaction: BillTransactionEntity)

    @Query("DELETE FROM bill_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bill_transactions")
    suspend fun deleteAll()
}
