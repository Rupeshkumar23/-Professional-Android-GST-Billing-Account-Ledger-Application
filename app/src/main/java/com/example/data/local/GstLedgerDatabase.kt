package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CustomerEntity::class,
        BillTransactionEntity::class,
        BusinessSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GstLedgerDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun billTransactionDao(): BillTransactionDao
    abstract fun businessSettingsDao(): BusinessSettingsDao

    companion object {
        const val DATABASE_NAME = "gst_ledger.db"

        fun create(context: Context): GstLedgerDatabase {
            lateinit var instance: GstLedgerDatabase
            instance = Room.databaseBuilder(
                context.applicationContext,
                GstLedgerDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            instance.businessSettingsDao().upsert(BusinessSettingsEntity())
                        }
                    }
                })
                .build()
            return instance
        }
    }
}
