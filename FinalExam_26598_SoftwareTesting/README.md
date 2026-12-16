# Final Exam - Software Testing (Student ID 26598)

**Student:** EBE MEVIANE Emmanuel Gauthier - Group E
**System under test:** Event Ticketing System v1.0 (Spring Boot 3.2 + MongoDB backend, Vue 3 frontend)

## Folders
| Folder | Content |
|---|---|
| `backend/` | Spring Boot API, unit tests (JUnit 5) and JaCoCo configuration |
| `frontend/` | Vue 3 / Vite web application |
| `docs/` | Test plan, test execution workbooks, final testing report (`_26598.pdf`, `.docx`), run guide |
| `evidence/` | Console outputs, JaCoCo report and screenshots (EV-001 to EV-012) |

## Run it
```
# MongoDB must be running (e.g. docker run -d -p 27017:27017 mongo:7)
cd backend  && mvn clean test          # 22 unit tests + coverage (target/site/jacoco/index.html)
cd backend  && mvn spring-boot:run     # API: http://localhost:8080  (Swagger: /swagger-ui.html)
cd frontend && npm install && npm run dev   # http://localhost:5173
```
Demo accounts and test data: see `docs/RUN_GUIDE.md`.

## Test status (see the report for details and limits)
- Unit tests: 22 of 22 pass after fix DEF-001; JaCoCo overall 6% instructions / 3% branches.
- Functional: 17 priority checks executed (1 fully and 2 partly evidenced, 14 tester-reported); the rest not run.
- Integration and system tests: not run. Defects: DEF-001 closed, DEF-002 fixed but not re-tested.

Note: `application.properties` contains development-only default secrets; change them for any real use.
