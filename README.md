# GST Ledger — Offline Android GST Billing & Account Ledger

An offline-first Android billing and account ledger application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room Database**, **Navigation Compose**, native **Android PDF generation**, and pure-Kotlin **Excel (.xlsx) import/export**.

## Features

- **Dashboard**: Real-time totals for Today's Billing, Today's Transactions, Monthly Billing, Total Taxable Amount, Total CGST, Total SGST, Total Billing, Total Buyers, recent daily bar chart, and latest transactions.
- **Create / Edit Bill**: Auto-incrementing Bill No (continues at `32001` after importing `31823–32000`), Invoice Number, editable Date (`DD.MM.YYYY`), searchable Buyer picker (Tamil & English) with auto-populated Code, instant CGST/SGST calculation using exact integer-paise `BigDecimal` math (`HALF_UP`), duplicate Bill No/invoice prevention, and post-save PDF/Print actions.
- **Account Ledger**: Search by Buyer's Name (Tamil/English), Code, or Bill No; filter by Date or Code; sort newest/oldest; toggle between card and 8-column table view (`Bill No`, `Date`, `Buyer's Name`, `Code`, `Taxable Amount`, `CGST`, `SGST`, `Total`); live bottom totals bar for filtered records.
- **Buyers & Codes Management**: Add/edit/remove buyers while preserving historical bill snapshots, view buyer transaction histories, counts, and total billing.
- **Reports & Analytics**: Daily Reports (with day transaction drill-down), Code-Wise Reports (with billing share %), and Monthly & Yearly Reports with date-range filtering.
- **Excel (.xlsx) Import & Export**:
  - Reads the `Account Ledger` sheet (`Bill No`, `Date`, `Buyer's Name`, `Code`, `Taxable Amount`, `CGST`, `SGST`, `Total`, with fallback support for legacy `S.No` / `Account No` / `Amount 1–3` columns).
  - Excludes summary/total rows, validates dates (`DD.MM.YYYY` & Excel serials) and amounts, prevents duplicate Bill Nos, previews totals & invalid rows before saving.
  - Exports All Transactions, Date-Filtered Transactions, Daily Summaries, or Code-Wise Summaries to `.xlsx`.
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
