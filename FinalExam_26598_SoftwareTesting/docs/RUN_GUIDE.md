# Run guide - Event Ticketing System (for executing the tests)

Everything below must be run on YOUR machine (JDK 17+, Maven 3.9+, Node 18+, MongoDB or Docker).

## 1. Start MongoDB
    docker run -d --name mongo -p 27017:27017 mongo:7
(or start a local `mongod`)

## 2. Backend
    cd backend
    mvn clean test                 # runs the 22 unit tests + JaCoCo report
    mvn spring-boot:run            # API on http://localhost:8080 (Swagger: /swagger-ui.html)
Set `JWT_SECRET` and `QR_SECRET` env vars if you do not want the dev defaults.
The first build may show compile errors (the code was never compiled while it was generated). Record what you find and fix it; each fix after the baseline is a defect + retest.

## 3. Frontend
    cd frontend
    npm install
    npm run dev                    # http://localhost:5173

## 4. Coverage (white-box evidence)
Open `backend/target/site/jacoco/index.html`, screenshot it, copy the real numbers into the workbook sheet `Coverage` and report section 2.3.

## 5. Collect evidence
- Screenshot each important step; name files EV-001.png, EV-002.png ... and reference them in the workbook "Evidence" column.
- Save console output of `mvn test` to `evidence/mvn-test.txt`.
- For API tests save the request and response (Postman export or curl output).
- Performance: save the k6/JMeter summary. Security: save the ZAP report.

## 6. Fill in the results
1. Execute tests in the order UT -> IT -> FT -> ST.
2. For each, write the real outcome in "Actual result", pick Status, add Evidence.
3. Every FAIL -> a row in sheet `Defects`. After the fix -> retest row in `RT`.
4. Copy totals from sheet `Summary` into report section 8, complete every yellow block, remove the "Status of this document" notice.
5. Export the report to PDF and name it `_26598.pdf`.

## Demo data
admin@tickets.local / Admin@123 - organizer@tickets.local / Organizer@123 - staff@tickets.local / Staff@1234 - attendee@tickets.local / Attendee@123
Promo WELCOME10. Payment tokens: tok_visa, tok_declined, tok_insufficient, tok_momo, tok_paypal.
