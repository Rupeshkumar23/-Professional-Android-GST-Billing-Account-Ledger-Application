package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bill_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["serialNumber"], unique = true),
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["billingDateIso"]),
        Index(value = ["accountNumberSnapshot"])
    ]
)
data class BillTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val serialNumber: Long,
    val invoiceNumber: String,
    val customerId: Long?,
    val customerNameSnapshot: String,
    val accountNumberSnapshot: String,
    val billingDateIso: String,
    val taxableAmountPaise: Long,
    val sgstRateBps: Int,
    val sgstAmountPaise: Long,
    val cgstRateBps: Int,
    val cgstAmountPaise: Long,
    val grandTotalPaise: Long,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
