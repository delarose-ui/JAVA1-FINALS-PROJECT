# iACADEMY csTimer 3x3

A replica of [csTimer](https://cstimer.net) for the 3x3 cube only: accounts, a speedcubing timer with WCA inspection, scrambles with a cube preview, sessions, penalties, statistics (single, mo3, ao100, session mean and average, no ao5 or ao12), a trend graph, and CSV/JSON export and import.

- Backend: Spring Boot 4, Java 17, SQLite (one file, no database server), JWT login.
- Frontend: React 19 with Vite, plain JavaScript, in `frontend/`.

## Run the backend

1. Install JDK 17 or newer. Maven is not needed: use the wrapper.
2. In the project folder run `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`), or run `src/main/java/com/iacademy/cstimer/CsTimerApplication.java` in IntelliJ.
3. The API listens on http://localhost:8080. Swagger UI is at http://localhost:8080/docs.

The first start creates `data/cstimer.db` (tables from `src/main/resources/schema.sql`) and the demo account. The first random-state scramble can take a moment while its tables are built (about 1.5 s after start).

## Run the frontend

Needs Node 20.19 or newer. With the backend running:

```
cd frontend
npm install
npm run dev
```

Open http://localhost:5173 and log in. Keep the dev server on port 5173: that is the origin the backend allows (`app.cors.allowed-origins`). To point the frontend at another backend, copy `frontend/.env.example` to `frontend/.env` and change `VITE_API_URL` (default `http://localhost:8080`). `npm run build` writes a production build to `frontend/dist`.

## Demo account

`demo@cstimer.test` / `Demo12345!`, with 120 solves in "Session 1" and 5 in "Short session". It exists because the default `local` profile sets `app.demo.enabled=true`. Start with any other profile (for example `SPRING_PROFILES_ACTIVE=prod`) to run without it.

## Test

- Backend: `./mvnw test` (221 tests; each test class uses its own temporary SQLite file).
- Frontend: `cd frontend && npm test` (109 tests, Vitest with jsdom).
- `requests/demo.http` (IntelliJ HTTP client or VS Code REST Client) and `requests/iacademy-cstimer.postman_collection.json` (Postman; folders 1 to 8 run end to end in the Collection Runner) call every endpoint.

See `docs/VERIFICATION.md` for what was run and a manual browser checklist.

## Using the timer

| Action | Keyboard | Touch |
| --- | --- | --- |
| Start | Hold Space until the time turns green (300 ms), release | Hold the timer area, release |
| Stop | Any key | Tap the timer area |
| Cancel a hold or inspection | Escape | |
| OK / +2 / DNF on the last solve | Ctrl+1 / Ctrl+2 / Ctrl+3 | Buttons under the time |
| Delete the last solve | Ctrl+Z (asks first) | Button under the time |

With inspection on, the first press starts the 15-second countdown and the second hold starts the solve. While the timer runs, everything except the time is hidden. Click a time in the list for its details (scramble, date, penalty, comment, delete). The Typing button switches to typing mode (`12.34`, `1:02.50`, `1234`, `12.34+`, `DNF`); the choice is remembered. On screens 800 px wide or less, the stats and times are tabs below the timer.

### Time Attack

Pick **Time Attack** in the mode toggle, then a tier: Sub-60, 50, 40, 30, 20 or 10. The next tier unlocks when the one before is cleared (saved in `localStorage`). The digits count down from the tier limit while the watermelon's fuse burns. Stop in time, with +2 and DNF counted, to clear the tier. If the countdown reaches zero, the solve is discarded and "You lost!" is shown. The rules are in `frontend/src/timer/timeAttack.js`.

## Database

SQLite file `data/cstimer.db`, opened with `foreign_keys=on` and one pooled connection (SQLite allows one writer at a time). Open it with DB Browser for SQLite or `sqlite3 data/cstimer.db`. To reset everything, stop the backend and delete the file; it is recreated (with fresh demo data) on the next start. Tables: `users`, `user_authorities`, `solve_sessions`, `solves`, `user_settings`. See `docs/DATABASE.md`.

## API

All routes and their request and response shapes are in `docs/API_REFERENCE.md`. In short: auth (`/api/auth/register`, `/api/auth/login`), profile (`/api/users/me`), scrambles (`/api/scrambles/3x3`), sessions, solves, stats and trend, settings, export and import. Everything except register and login needs `Authorization: Bearer <token>`, and every route only sees the caller's own data (someone else's id is 404).

## Code layout

Backend, `src/main/java/com/iacademy/cstimer`:

- `controller`, `service`, `repository`, `entity`, `request`, `response`: the usual Spring layers.
- `cube`: plain Java 54-sticker cube (`Cube.solved().apply("R U R' U'").toFaceletString()`), faces in the order U R F D L B as in Kociemba's solver. Move permutations are computed from 3D geometry in `MoveTables` and checked against a published Kociemba position.
- `scramble`: `ScrambleGenerator` (random-move, 15 to 30 moves, no `R R` and no `R L R`) and `twophase` (random-state solver).
- `stats`: `StatsCalculator`, plain Java, no Spring.
- `transfer`: CSV reading and writing for export and import.
- `config`: security, CORS, demo data, the solver's background thread.

Frontend, `frontend/src`: `pages` (routes `/`, `/login`, `/register`), `components`, `api` (`client.js` is the only place that calls `fetch`), `hooks`, `timer` (state machine, controller, offline queue; no React), `utils`.

## Decisions log

Decisions per ticket, so the reasons survive after the tickets are closed.

- **Token lifetime (HOM-13):** 8 hours (`spring.jwt.expiration=28800000`, in milliseconds). The old 15 minutes would log a user out in the middle of a practice session, and there is no refresh-token flow. Change it in `application.properties` or with the `SPRING_JWT_EXPIRATION` environment variable. Changing a password still invalidates all tokens.
- **New accounts (HOM-13):** registering creates "Session 1" and a settings row (defaults from the schema) with that session as the active one, in the same transaction as the user.
- **Frontend language (HOM-14):** JavaScript (React 19, Vite, `react-router-dom`). No TypeScript, to keep the project small; the API shapes are documented in `docs/API_REFERENCE.md`.
- **Token storage (HOM-14):** `localStorage`, key `cstimer.token`, accessed only through `frontend/src/utils/tokenStorage.js`. Why: the token lives 8 hours and a page refresh should not log the user out. In-memory storage would log them out on every refresh, and an httpOnly cookie needs backend changes (cookie auth plus CSRF protection) that are out of scope. Tradeoff: any script running on the page (XSS) can read the token. Mitigations: React escapes output, no `dangerouslySetInnerHTML`, and the token expires after 8 hours. HOM-15 (login) and HOM-17 (route guard) use `tokenStorage.js`.
- **Auth state and route guard (HOM-17):** `AuthProvider` (`components/AuthProvider.jsx`) holds the token and the current user from `GET /api/users/me`; components read it with `useAuth()`. `ProtectedRoute` sends visitors without a token to `/login`, and `AppLayout` adds the top bar with the Log out button. Logging out and the 401 redirect both use `navigate(..., { replace: true })`, so the back button does not return to the timer. If the profile request fails for a reason other than 401 (server down), the user stays logged in.
- **401 handling (HOM-14, finished in HOM-17):** `api/client.js` calls a handler registered with `setUnauthorizedHandler` (or the `useUnauthorizedHandler` hook) when an authenticated request gets 401. HOM-17 registers the logout and redirect there. Login and register calls use `auth: false`, so a wrong password is a normal error, not an expired session.
- **Demo account (HOM-13, HOM-43):** with `app.demo.enabled=true` the app creates one account, `demo@cstimer.test` / `Demo12345!`, with its session and settings. The old classroom accounts (admin, alex, bea) are gone. `app.demo.enabled` is `false` in `application.properties` and `true` only in the `local` profile, which is the default profile (`spring.profiles.default=local`), so a plain local run has the demo account and a deployment that sets any other profile does not.
- **Sessions (HOM-25):** duplicate names return 409 (exact, case-sensitive match after trimming). Deleting a session relies on the database: `solves.session_id` is `ON DELETE CASCADE`, so its solves go with it, and the service moves `user_settings.active_session_id` to the oldest remaining session first. Creating a session does not activate it.
- **Solves (HOM-23):** `solves.time_ms` stores the raw time and the penalty is a separate column, so `effectiveTimeMs` (`+2000` for PLUS_TWO, `null` for DNF) is computed in `Solve.getEffectiveTimeMs()` and never stored. The list is ordered by `solved_at` newest first, then by `id`, because imported or manually entered solves can be saved in a different order than they were solved. Paging uses a cursor, not page numbers: `before` is the id of the last solve already received, and the server finds that solve's `solved_at` to continue after it. A cursor makes the next page correct even if solves are added while the user is paging, and it must belong to the same session so it cannot be used to probe other users' data. `limit` is 1 to 500, default 100. The scramble is stored as sent (trimmed) and is not checked move by move.
- **Changing solves (HOM-24):** `PATCH /api/solves/{id}` accepts only `penalty` and `comment`, so the raw time, scramble and date cannot be edited by mistake. `SolveUpdateRequest` records which fields were actually sent, which is what lets `"comment": null` clear a comment while a missing `comment` leaves it alone. An empty patch is a 400, not a silent no-op. Reset deletes the rows with one `DELETE ... WHERE session_id = ?` statement (`SolveRepository.deleteAllBySessionId`) and keeps the session. Another user's solve returns 404, the same as one that does not exist.
- **Stats calculator (HOM-28):** `com.iacademy.cstimer.stats.StatsCalculator.calculate(List<SolveTime>)` is plain Java (no Spring, no database) and takes one session's solves oldest first. It returns `SessionStats`: count, dnfCount, single (current, best, worst), mo3 and ao100 (current and best), session mean and session average. A statistic with too few solves is `null`, never 0; a DNF result is `StatValue.DNF`. Means and averages are rounded to whole milliseconds half up, using integer arithmetic (1000.5 becomes 1001). The average of N drops `ceil(5% of N)` fastest and slowest, with DNFs counted as the slowest, and is a DNF if a DNF is left over. The session average needs at least 3 solves. Best mo3 and best ao100 scan every window. There is no ao5 or ao12: the only public method is `calculate`, the average-of-N logic is private, and a test checks the result type's fields by reflection. `GET /api/sessions/{id}/stats` (HOM-29) returns it.
- **Stats endpoint (HOM-29):** each statistic is either `null` (too few solves) or `{"timeMs": n, "dnf": false}` / `{"timeMs": null, "dnf": true}`. The frontend never computes statistics itself; it reloads them from the server after every change, so the numbers on screen always match the database.
- **Settings (HOM-32, HOM-33):** one row per user with `inspectionEnabled`, `hideTimeWhileRunning`, `timePrecision` (2 or 3) and `activeSessionId`. `PUT` replaces all four; an active session that is not mine is 404. A missing row (an old account) is created with defaults on the first `GET`. The settings dialog saves each change immediately (no Save button) and puts the old value back if the request fails.
- **Inspection (HOM-34):** WCA rules: 15 seconds; starting after 15.000 s and up to 17.000 s adds +2, after 17.000 s is DNF. "8s" and "12s" cues appear on screen. The timer is a pure state machine (`frontend/src/timer/timerMachine.js`, diagram in its header comment): IDLE, INSPECTING, HOLDING (red, hold 300 ms), READY (green), RUNNING, STOPPED. Escape cancels inspection or a hold; while running any key stops the timer. Changing the inspection setting is only applied while idle.
- **Typed times (HOM-35):** typing mode accepts `12.34`, `1:02.50`, `1234` (12.34 s, csTimer style), and `DNF`. A typed DNF has no time, but `time_ms` must be at least 1, so it is saved as 1 ms with penalty DNF and shown as "DNF".
- **Graph (HOM-36):** the trend (`GET /api/sessions/{id}/stats/trend`) is computed on the server by the same `StatsCalculator`, so the mo3 and ao100 lines in the graph match the stats panel exactly. The graph is plain SVG; no chart library.
- **Export and import (HOM-37):** CSV columns `solve_no,time_ms,penalty,effective_time_ms,scramble,comment,solved_at`, UTF-8 with a BOM so Excel opens it correctly. Text cells that start with `=`, `+`, `-` or `@` get a leading `'` so a spreadsheet does not run them as formulas (scrambles like `R' U` are not affected, `-` only matters at the start), and import removes that `'` again. JSON export is `{session, exportedAt, solves: [...]}`. Import takes the same CSV (only `time_ms` and `scramble` are required) or JSON (an array of solves or the export object), at most 10,000 solves and 5 MB. Bad rows are skipped and reported (first 10 errors); good rows are imported into the chosen session. Import always adds; it never replaces existing solves.
- **Demo data (HOM-43):** on start, the demo account gets "Session 1" with 120 solves (generated from a fixed seed, so every run looks the same: times around 13.5 s, three DNFs, four +2s, some comments) and a "Short session" with 5 solves. It is seeded only while the account is untouched (no "Short session" and no solves), so restarting never duplicates data and never overwrites what you did with the demo account. Delete `data/cstimer.db` to get it back.
- **Random-state scrambles (HOM-44):** `?mode=random-state` picks a uniformly random cube state and solves it with a two-phase (Kociemba) solver written for this project (`scramble/twophase`), so there is no third-party solver and no license to check. The scramble is the inverse of the solution, at most 25 moves (usually 22). The tables take about 1.5 s to build on a background thread at startup; until then, or if building fails, the endpoint falls back to a random-move scramble and the response says so in `mode`. The frontend asks for random-state scrambles, like csTimer's default.
- **Offline solves (HOM-46):** a solve that cannot be saved (server down, network error) goes into a queue in `localStorage`, keyed by the user id from the token, so it survives a reload. A banner shows how many solves are waiting; they are retried with backoff (2 s, 4 s, 8 s ... up to 60 s) and on "Retry now". Before retrying, the client checks whether the solve already reached the server (same time and scramble), so a request that timed out after saving is not stored twice. A 401 keeps the solve for the next login. Other 4xx errors (for example the session was deleted) are not retried; the banner shows the error and lets the user discard the solve.
- **No ao5 or ao12 (project rule):** the only averages anywhere are mo3, ao100, session mean and session average. `CrossCuttingApiTests` checks that no response contains `ao5` or `ao12`.
