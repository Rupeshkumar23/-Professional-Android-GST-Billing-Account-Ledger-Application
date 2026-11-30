package com.example

import android.app.Application
import com.example.data.local.GstLedgerDatabase
import com.example.data.repository.LedgerRepository

class GstLedgerApp : Application() {

    val database: GstLedgerDatabase by lazy {
        GstLedgerDatabase.create(this)
    }

    val repository: LedgerRepository by lazy {
        LedgerRepository(
            context = this,
            database = database
        )
    }
}
