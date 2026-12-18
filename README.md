<div align="center">

# 🏪 SMART STORE MANAGEMENT

### *An Android Point of Sale (POS), Inventory & Customer Credit Ledger Application*

![Java](https://img.shields.io/badge/JAVA-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![XML](https://img.shields.io/badge/UI-JAVA%20%2B%20XML-007ACC?style=for-the-badge&logo=xml&logoColor=white)
![Backend](https://img.shields.io/badge/BACKEND-FIREBASE-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)
![Platform](https://img.shields.io/badge/PLATFORM-ANDROID-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Status](https://img.shields.io/badge/STATUS-COMPLETE-2EA44F?style=for-the-badge)

**Developed by [M Aman Iftikhar](https://github.com/maman123-hp)**

</div>

---

## 📖 About The Project

**SMART STORE MANAGEMENT** is a native Android retail management application built with a **Modular Hybrid Java + XML** architecture, **Firebase Authentication**, and per-user **Cloud Firestore** data. Designed to replace manual shop registers, it provides real-time Point of Sale (POS) billing, shareable and gallery-saveable digital receipts, automated stock tracking, customer credit ledgers, and live financial analytics.

---

## ✨ Included Features

- Email/password and Google Sign-In registration and login
- Store name, business type, and custom store logo/avatar setup
- Live dashboard with inventory health indicator and quick-action tiles
- Product create, live view, search, low-stock filter, update (price/quantity), and delete
- Low-stock flags based on each product's threshold
- Sales transaction with atomic stock decrement and live bill/paid/balance calculation
- Shareable and gallery-saveable (JPEG) digital receipts for every sale
- Customer records, outstanding credit, partial/full payment collection, and itemized account ledger history
- Revenue, received payments, credit and estimated gross-profit totals with Paid/Credit filters
- Operational store notes manager (create, search, edit, delete)
- Explainable baseline demand/restock estimate and keyword-based category suggestions

---

## ⚙️ Setup & Installation

1. Install **Android Studio** (current stable) and open this folder.
2. Create a Firebase project at [Firebase Console](https://console.firebase.google.com/).
3. Add an Android app with package name `com.example.smartstore` (add your debug SHA-1 fingerprint if using Google Sign-In).
4. Download `google-services.json` and place it in the `app/` directory. It is intentionally excluded from Git via `.gitignore`.
5. In **Firebase Authentication**, enable **Email/Password** and **Google**.
6. Create a **Cloud Firestore** database.
7. Publish the included `firestore.rules` rules.
8. Sync Gradle and run on an Android device or emulator.

---

## 🛠️ Important Implementation Notes

- All store documents are scoped under `users/{uid}/...`; the Firestore rules enforce owner-only access.
- Sales use a Firestore transaction to verify stock, decrement inventory, create the sale, and increment customer credit together.
- Store profile fields (`storeName`, `storeType`) are stored on `users/{uid}`.
- **Modular Hybrid Java + XML Architecture:** Core screen layouts (`activity_main.xml`, `screen_home.xml`, `screen_auth.xml`, `screen_ai.xml`, `screen_setup.xml`, `screen_sale.xml`, `screen_products.xml`, `screen_notes.xml`, `screen_profile.xml`) are defined in XML with full Android Studio layout preview support and styled via `res/values/styles.xml`. Screen logic, receipts, avatars, and vector icons are cleanly separated into dedicated Java modules (`ReportsScreen`, `CustomersScreen`, `ReceiptHelper`, `ProfileHelper`, `AppIcons`).
- Local Gradle caches, build outputs (`.gradle/`, `build/`, `app/build/`), `local.properties`, and `google-services.json` are excluded from version control via `.gitignore`.
- Currency is currently shown as raw numeric values. Add a store currency setting and locale formatting before production.
- This is a functional MVP foundation, not a production-certified POS. Add input validation, pagination, date-range filters, offline conflict handling, audit logs, backups, automated tests and accessibility review before deployment.
- The current forecasting is a transparent heuristic (total historical units / 30) and category suggestion is keyword-based. These are not generative AI or machine-learning models. For real AI, call a Firebase Cloud Function that authenticates the user, aggregates only their store's history, and calls an AI provider using a server-side secret. Never put an AI API key in the Android app.
- For reliable time-based forecasting, add date-window aggregation (7/30/90 days), seasonality, stockout-aware demand correction and model evaluation. The sample's all-time average is intentionally labelled as a rough proxy.

---

## 🗄️ Suggested Firestore Structure

- `users/{uid}` — store profile
- `users/{uid}/products/{productId}` — inventory
- `users/{uid}/customers/{customerId}` — customer balance
- `users/{uid}/customers/{customerId}/ledger/{entryId}` — chronological credit and payment entries
- `users/{uid}/sales/{saleId}` — immutable sale snapshot
- `users/{uid}/notes/{noteId}` — operational store notes

---

## 📂 Key Source Files

### Java Classes (`app/src/main/java/com/example/smartstore/`)
- `MainActivity.java` — core navigation hub, XML layout inflation, dashboard, POS billing, inventory catalog, notes, and profile settings
- `CustomersScreen.java` — customer registration, credit balances, payment collection, and chronological ledger history
- `ReportsScreen.java` — financial analytics KPIs, Paid/Credit filtering, and sales transaction history
- `ReceiptHelper.java` — digital receipt bitmap generation, gallery saving (JPEG), and sharing
- `ProfileHelper.java` — store avatar/DP Base64 storage, loading, clearing, and circular bitmap cropping
- `AppIcons.java` — custom vector drawables for profile, settings, and receipt actions
- `AuthScreen.java` & `AuthManager.java` — email/password and Google Sign-In flows
- `AiScreen.java` & `AiInsights.java` — Store Intelligence assistant and restock heuristics
- `FirebaseRepository.java` — Firestore queries, snapshot listeners, and atomic transactions
- `UiKit.java` & `StoreModels.java` — UI helper methods (`rounded`, `outlined`), vector icons, and data models

### XML Layouts & Styles (`app/src/main/res/`)
- `layout/activity_main.xml` — main application shell and header layout
- `layout/screen_home.xml` — home dashboard layout and quick-action tiles
- `layout/screen_auth.xml` — authentication (login/register) screen layout
- `layout/screen_ai.xml` — Store Intelligence / AI assistant chat layout
- `layout/screen_setup.xml` — initial store setup form layout
- `layout/screen_sale.xml` — Point of Sale (POS) transaction and bill summary layout
- `layout/screen_products.xml` — add new product form and catalog banner layout
- `layout/screen_notes.xml` — operational store notes search and list layout
- `layout/screen_profile.xml` — user profile header, settings, account, and sign-out layout
- `values/styles.xml` — app theme and layout preview styling

---

## 💻 Build Prerequisites

- **JDK:** 17
- **Android Gradle Plugin:** 8.7.3
- **IDE & SDK:** Android Studio with Android SDK 35 (`minSdk 24`)