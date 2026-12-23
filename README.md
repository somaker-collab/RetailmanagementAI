# RetailFlow AI

Multi-retailer AI-powered retail management platform for Android (Kotlin, Jetpack Compose, Material 3).

## Key Features
- **Business Accounts & 7-Step Onboarding:** Email/password registration, sign in, password reset, unique `retailerId` data isolation, and guided store setup wizard.
- **Real-Time Dashboard:** Live KPIs for total & today's revenue, total/pending/accepted/delivered orders, products, low-stock alerts, unread messages, AI conversations, recent orders, and recent chats.
- **Product Management:** Add/edit/delete/archive products with local Photo Picker images, selling/original/discount prices, NPR/USD/INR currency, SKU, stock, sizes, colours, variants, availability toggles, search, and filters.
- **AI Assistant Studio:** 12 structured business info fields, editable custom AI instructions, custom knowledge notes, active toggle, and a live Gemini AI sandbox powered by Firebase AI Logic (`gemini-4-hydrogen` with failover to `gemini-3.5-flash-lite`) supporting English, Nepali, and mixed Nepali-English conversations.
- **Conversational AI Order Collection:** Multi-turn structured JSON actions with backend-validated pricing, inventory checks, delivery charges, explicit confirmation, idempotency protection, atomic stock decrements, and unique `ORD-xxxx` tracking codes.
- **Unified Customer Inbox:** WhatsApp, Instagram, and Facebook Messenger conversations with platform filters, unread badges, manual replies, Generate AI Reply, AI pause / human takeover, and linked orders.
- **Orders & Tracking:** 9 order statuses (`Pending confirmation`, `Accepted`, `Rejected`, `Processing`, `Ready for dispatch`, `Shipped`, `Out for delivery`, `Delivered`, `Cancelled`), accept/reject reasons, status history timeline, notification logs, JSON export, and public tracking lookup.
- **Customer CRM & Analytics:** Customer spending/order history, date-filtered analytics (`7d` / `30d` / `All`), daily revenue bar chart, status/platform/top-product breakdowns, and AI vs human conversation ratios.
- **Social Integrations:** On-device Notification Access auto-reply for WhatsApp, Instagram, and Facebook Messenger (`NotificationListenerService`), plus optional official Meta Cloud API credentials stored locally in DataStore.

## Platform Notes
- Runs natively on **Android** using **Room** (isolated per `retailerId`), **DataStore**, zero-permission Android **Photo Picker** (images saved under app storage), and **Firebase AI Logic** (`Firebase.ai` + App Check — no Gemini API key needed in client code).
- Official Meta Cloud API webhooks and cloud multi-device sync require a hosted backend and Firebase Realtime Database / Storage / Auth if deployed across multiple devices.

## Google Play Internal Testing
- Create the app in Google Play Console with package name `com.aistudio.retailflow.vktrnq`, enable Play App Signing, and configure a service account with permission to manage releases.
- Add these repository Actions secrets: `GOOGLE_SERVICES_JSON`, `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`, `ANDROID_UPLOAD_KEYSTORE_BASE64`, `ANDROID_UPLOAD_KEYSTORE_PASSWORD`, `ANDROID_UPLOAD_KEY_ALIAS`, and `ANDROID_UPLOAD_KEY_PASSWORD`. Use the same persistent upload key for every release; never commit the keystore or Firebase config.
- Push a version tag such as `v1.0.1`, or run **Upload Android app to Play internal testing** from the Actions tab and enter a version. The workflow uploads a release-signed Android App Bundle to the internal-testing track; invite testers through Play Console.

## GitHub APK Downloads
- Run **Build and publish GitHub APK** from the Actions tab with a version such as `1.0.1` to attach a debug-signed APK to a GitHub Release.
- Directly installed APKs may still receive a Play Protect warning. Use Google Play internal testing for Play-verified distribution.
