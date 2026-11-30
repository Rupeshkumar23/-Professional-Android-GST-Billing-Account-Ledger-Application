package com.example.data.backup

import com.example.data.local.BillTransactionEntity
import com.example.data.local.BusinessSettingsEntity
import com.example.data.local.CustomerEntity
import com.example.domain.model.BackupPreview
import org.json.JSONArray
import org.json.JSONObject

data class ParsedBackupData(
    val settings: BusinessSettingsEntity?,
    val customers: List<CustomerEntity>,
    val transactions: List<BillTransactionEntity>
)

class DatabaseBackupManager {

    fun serializeToJson(
        settings: BusinessSettingsEntity,
        customers: List<CustomerEntity>,
        transactions: List<BillTransactionEntity>
    ): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAtMillis", System.currentTimeMillis())
            put("settings", JSONObject().apply {
                put("businessName", settings.businessName)
                put("businessAddress", settings.businessAddress)
                put("gstin", settings.gstin)
                put("phoneNumber", settings.phoneNumber)
                put("invoicePrefix", settings.invoicePrefix)
                put("defaultSgstRateBps", settings.defaultSgstRateBps)
                put("defaultCgstRateBps", settings.defaultCgstRateBps)
                put("currencyCode", settings.currencyCode)
                put("currencySymbol", settings.currencySymbol)
                put("pdfFooterNote", settings.pdfFooterNote)
                put("pdfShowAccountNumber", settings.pdfShowAccountNumber)
                put("pdfShowSerialNumber", settings.pdfShowSerialNumber)
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("accountNumber", c.accountNumber)
                        put("phone", c.phone)
                        put("notes", c.notes)
                        put("createdAt", c.createdAt)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("serialNumber", t.serialNumber)
                        put("invoiceNumber", t.invoiceNumber)
                        put("customerId", t.customerId ?: JSONObject.NULL)
                        put("customerNameSnapshot", t.customerNameSnapshot)
                        put("accountNumberSnapshot", t.accountNumberSnapshot)
                        put("billingDateIso", t.billingDateIso)
                        put("taxableAmountPaise", t.taxableAmountPaise)
                        put("sgstRateBps", t.sgstRateBps)
                        put("sgstAmountPaise", t.sgstAmountPaise)
                        put("cgstRateBps", t.cgstRateBps)
                        put("cgstAmountPaise", t.cgstAmountPaise)
                        put("grandTotalPaise", t.grandTotalPaise)
                        put("description", t.description)
                        put("createdAt", t.createdAt)
                        put("updatedAt", t.updatedAt)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun inspectBackupJson(rawJson: String): BackupPreview {
        val root = JSONObject(rawJson)
        val exportedAt = root.optLong("exportedAtMillis", 0L)
        val customers = root.optJSONArray("customers")?.length() ?: 0
        val transactions = root.optJSONArray("transactions")?.length() ?: 0
        val hasSettings = root.has("settings") && !root.isNull("settings")
        return BackupPreview(
            exportedAtMillis = exportedAt,
            customerCount = customers,
            transactionCount = transactions,
            hasSettings = hasSettings,
            rawJson = rawJson
        )
    }

    fun parseBackupJson(rawJson: String): ParsedBackupData {
        val root = JSONObject(rawJson)
        val settingsObj = root.optJSONObject("settings")
        val settings = settingsObj?.let { s ->
            BusinessSettingsEntity(
                id = 1,
                businessName = s.optString("businessName", ""),
                businessAddress = s.optString("businessAddress", ""),
                gstin = s.optString("gstin", ""),
                phoneNumber = s.optString("phoneNumber", ""),
                invoicePrefix = s.optString("invoicePrefix", "INV-"),
                defaultSgstRateBps = s.optInt("defaultSgstRateBps", 900),
                defaultCgstRateBps = s.optInt("defaultCgstRateBps", 900),
                currencyCode = s.optString("currencyCode", "INR"),
                currencySymbol = s.optString("currencySymbol", "₹"),
                pdfFooterNote = s.optString("pdfFooterNote", "Thank you for your business!"),
                pdfShowAccountNumber = s.optBoolean("pdfShowAccountNumber", true),
                pdfShowSerialNumber = s.optBoolean("pdfShowSerialNumber", true)
            )
        }

        val customers = mutableListOf<CustomerEntity>()
        val customersArr = root.optJSONArray("customers") ?: JSONArray()
        for (i in 0 until customersArr.length()) {
            val obj = customersArr.getJSONObject(i)
            customers.add(
                CustomerEntity(
                    id = obj.optLong("id", 0L),
                    name = obj.getString("name"),
                    accountNumber = obj.getString("accountNumber"),
                    phone = obj.optString("phone", ""),
                    notes = obj.optString("notes", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val transactions = mutableListOf<BillTransactionEntity>()
        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val obj = txArr.getJSONObject(i)
            val custId = if (obj.isNull("customerId")) null else obj.optLong("customerId")
            transactions.add(
                BillTransactionEntity(
                    id = obj.optLong("id", 0L),
                    serialNumber = obj.getLong("serialNumber"),
                    invoiceNumber = obj.getString("invoiceNumber"),
                    customerId = custId,
                    customerNameSnapshot = obj.getString("customerNameSnapshot"),
                    accountNumberSnapshot = obj.getString("accountNumberSnapshot"),
                    billingDateIso = obj.getString("billingDateIso"),
                    taxableAmountPaise = obj.getLong("taxableAmountPaise"),
                    sgstRateBps = obj.optInt("sgstRateBps", 900),
                    sgstAmountPaise = obj.getLong("sgstAmountPaise"),
                    cgstRateBps = obj.optInt("cgstRateBps", 900),
                    cgstAmountPaise = obj.getLong("cgstAmountPaise"),
                    grandTotalPaise = obj.getLong("grandTotalPaise"),
                    description = obj.optString("description", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        return ParsedBackupData(
            settings = settings,
            customers = customers,
            transactions = transactions
        )
    }
}
