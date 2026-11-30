package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "business_settings")
data class BusinessSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "",
    val businessAddress: String = "",
    val gstin: String = "",
    val phoneNumber: String = "",
    val invoicePrefix: String = "INV-",
    val defaultSgstRateBps: Int = 900,
    val defaultCgstRateBps: Int = 900,
    val currencyCode: String = "INR",
    val currencySymbol: String = "₹",
    val pdfFooterNote: String = "Thank you for your business!",
    val pdfShowAccountNumber: Boolean = true,
    val pdfShowSerialNumber: Boolean = true
)
