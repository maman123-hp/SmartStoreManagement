# Smart Store Management — Android (Java + Firebase)

A Java Android Studio starter application with Firebase Authentication and per-user Cloud Firestore data.

## Included
- Email/password registration and login
- Store name and business type setup
- Product create, live view, update (price/quantity), delete
- Low-stock flags based on each product's threshold
- Sales transaction with atomic stock decrement
- Customer records, outstanding credit, payment collection
- Revenue, received payments, credit and estimated gross-profit totals
- Explainable baseline demand/restock estimate and keyword-based category suggestions

## Setup
1. Install Android Studio (current stable) and open this folder.
2. Create a Firebase project at https://console.firebase.google.com/.
3. Add an Android app with package name `com.example.smartstore`.
4. Download `google-services.json` and place it in the `app/` directory. It is intentionally not included.
5. In Firebase Authentication, enable **Email/Password**.
6. Create a Cloud Firestore database.
7. Publish the included `firestore.rules` rules.
8. Sync Gradle and run on an Android device/emulator.

## Important implementation notes
- All store documents are under `users/{uid}/...`; the Firestore rules enforce owner-only access.
- Sales use a Firestore transaction to verify stock, decrement inventory, create the sale, and increment customer credit together.
- Store profile fields are stored on `users/{uid}`.
- Currency is currently shown as raw numeric values. Add a store currency setting and locale formatting before production.
- This is a functional MVP foundation, not a production-certified POS. Add input validation, pagination, date-range filters, offline conflict handling, audit logs, backups, automated tests and accessibility review before deployment.
- The current forecasting is a transparent heuristic (total historical units / 30) and category suggestion is keyword-based. These are not generative AI or machine-learning models. For real AI, call a Firebase Cloud Function that authenticates the user, aggregates only their store's history, and calls an AI provider using a server-side secret. Never put an AI API key in the Android app.
- For reliable time-based forecasting, add date-window aggregation (7/30/90 days), seasonality, stockout-aware demand correction and model evaluation. The sample's all-time average is intentionally labelled as a rough proxy.

## Suggested Firestore structure
`users/{uid}` — store profile
`users/{uid}/products/{productId}` — inventory
`users/{uid}/customers/{customerId}` — customer balance
`users/{uid}/sales/{saleId}` — immutable sale snapshot

## Build prerequisites
- JDK 17
- Android Gradle Plugin 8.7.3
- Android Studio with Android SDK 35
