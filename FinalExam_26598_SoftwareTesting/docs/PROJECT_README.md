# Event Ticketing System v1.0

Spring Boot + MongoDB backend and Vue 3 frontend, aligned with the approved SRS (Event Ticketing System v1.0, 2026-11-03).
This project was previously a "Campus Event Booking" app (students register for free events); it now implements the SRS.

## Run it
1. Start MongoDB on `localhost:27017` (database `event_ticketing` is created automatically).
2. Backend: open `backend/` in IntelliJ (Lombok plugin + annotation processing on) or run `mvn spring-boot:run`. API: http://localhost:8080, Swagger: http://localhost:8080/swagger-ui.html
3. Frontend: `cd frontend && npm install && npm run dev` then open http://localhost:5173
4. Unit tests: `cd backend && mvn test`

Demo accounts (created on first start, `app.seed=true`):

| Role | Login | Password |
|---|---|---|
| Admin | admin@tickets.local | Admin@123 |
| Organizer (verified) | organizer@tickets.local | Organizer@123 |
| Staff / scanner | staff@tickets.local | Staff@1234 |
| Attendee | attendee@tickets.local | Attendee@123 |

Promo code `WELCOME10` (10%) and a sample event "Campus Tech Conference 2027" are seeded.
Sandbox payment tokens: card ending `0002` is declined, `9995` has insufficient funds, anything else succeeds.

## SRS requirement coverage

| SRS | Where |
|---|---|
| REQ-1..5 registration (email/phone/social), verification, reset, RBAC (Attendee/Organizer/Staff/Admin), suspend/delete, audit log | `AuthService`, `UserService`, `AuthInterceptor`, `AuditService` |
| REQ-6..10 events, recurring events, ticket types, publish/unpublish/cancel, search + filters | `EventService`, `TicketTypeService`, `EventController` |
| REQ-11 reserved seats | Not implemented (SRS marks it Could, TBD-1) |
| REQ-12..18 cart, promo/group pricing, multi-method payment, signed QR, PDF + wallet pass, reservation holds, refunds | `CheckoutService`, `PricingService`, `InventoryService`, `QrService`, `TicketPdfService`, `RefundService` |
| REQ-19..22 scan, duplicate prevention, manual check-in, offline scan + sync | `CheckInService`, `ScannerView.vue` |
| REQ-23..25 notifications, announcements, waitlist | `NotificationService`, `WaitlistService`, `ScheduledJobs` |
| REQ-26..29 dashboards, attendance, CSV/Excel export, admin analytics | `ReportService`, `OrganizerEventView.vue`, `AdminView.vue` |
| REQ-30..32 payouts, commission + invoices, statements | `PayoutService`, `OrganizerFinanceView.vue` |
| NFR-5 never oversell | atomic conditional update on `TicketType.available` |
| NFR-8 no raw card data | payment gateway abstraction accepts tokens only; card digits are rejected |
| NFR-10 signed rotatable QR, rate limiting, CAPTCHA | `QrService`, `RateLimiter`, login CAPTCHA after 5 failures |
| NFR-12 GDPR consent + deletion | consent required at registration; `DELETE /api/users/me` anonymises PII, keeps transactions |
| Multi-currency / multi-language | `CurrencyService`, `i18n.js` (EN/FR) |

## Decisions and known limits
- **Platform fee / commission (TBD-3):** modelled as a configurable fee (`app.commission-rate`, default 5%) paid by the buyer on top of the ticket price; it is non-refundable unless the organizer cancels (BR-3). Organizer payout = ticket sales minus refunds.
- **Integrations are sandboxed:** `MockPaymentGateway`, log-based e-mail/SMS/push in `NotificationService`, wallet pass data as JSON, social login accepts a mock token. Swap these for Stripe/PayPal/mobile money, SendGrid/Twilio/FCM and the Apple/Google Wallet SDKs (TBD-4, TBD-5).
- **Scanner:** a web page that accepts scanner/keyboard input; native camera scanning belongs in the mobile app.
- **Rate limiting** is in memory (single node); use Redis for several instances. The SRS also names Redis for holds; holds are stored in MongoDB here.
- **Change before production:** `app.jwt-secret`, `app.qr-secret` (env vars `JWT_SECRET`, `QR_SECRET`), `app.dev-mode=false`, `app.seed=false`.
- API base paths changed: `/api/auth`, `/api/events`, `/api/checkout`, `/api/orders`, `/api/tickets`, `/api/checkin`, `/api/organizer`, `/api/admin`. The old `/api/students` and `/api/bookings` endpoints were removed.
