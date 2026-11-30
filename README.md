# GST Ledger — Offline Android GST Billing & Account Ledger

An offline-first Android billing and account ledger application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room Database**, **Navigation Compose**, native **Android PDF generation**, and pure-Kotlin **Excel (.xlsx) import/export**.

## Features

- **Dashboard**: Real-time totals for Today's Billing, Today's Transactions, Monthly Billing, Total Taxable Amount, Total SGST, Total CGST, Grand Total, Total Customers, recent daily bar chart, and latest transactions.
- **Create / Edit Bill**: Auto-incrementing Serial Number (continues at `32001` after importing `31823–32000`), Invoice Number, editable Billing Date (`DD.MM.YYYY`), searchable Customer picker (Tamil & English) with auto-populated Account Number, instant SGST/CGST calculation using exact integer-paise `BigDecimal` math (`HALF_UP`), duplicate serial/invoice prevention, and post-save PDF/Print actions.
- **Account Ledger**: Search by customer name (Tamil/English), account number, or serial number; filter by date or account; sort newest/oldest; toggle between card and 8-column table view; live bottom totals bar for filtered records.
- **Customer & Account Management**: Add/edit/remove customers while preserving historical bill snapshots, view customer transaction histories, counts, and total billing.
- **Reports & Analytics**: Daily Reports (with day transaction drill-down), Account-Wise Reports (with billing share %), and Monthly & Yearly Reports with date-range filtering.
- **Excel (.xlsx) Import & Export**:
  - Reads the `Account Ledger` sheet (`S.No`, `Date`, `Name (In Tamil)`, `Account No`, `Amount 1`, `Amount 2`, `Amount 3`, `Total`).
  - Excludes summary/total rows, validates dates (`DD.MM.YYYY` & Excel serials) and amounts, prevents duplicate serials, previews totals & invalid rows before saving.
  - Exports All Transactions, Date-Filtered Transactions, Daily Summaries, or Account-Wise Summaries to `.xlsx`.
- **PDF Invoice Generation**: Download, share, or print A4 GST tax invoices with configurable business profile, GSTIN, and Tamil Unicode rendering.
- **Database Backup & Restore**: Offline JSON backup and restore (Merge or Replace All).

## Setup & Build

1. Open the project in Android Studio (AGP 9.1+, JDK 17/21, compileSdk 36, minSdk 24 / Android 8.0+ target usage).
2. Run unit & Robolectric tests:
   ```bash
   gradle :app:testDebugUnitTest
   ```
3. Build the debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
   The APK is output at `app/build/outputs/apk/debug/app-debug.apk`.
