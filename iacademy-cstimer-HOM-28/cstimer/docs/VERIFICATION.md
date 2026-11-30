# Verification

## Current state (HOM-42, 2026-11-30)

Everything below the line is the history of each ticket. Since then the full suites have actually been run, with real Maven and npm:

- Backend: `./mvnw test`, 221 tests, 0 failures, 0 errors (JDK 21 running the Java 17 build). This includes every test that earlier tickets could only compile-check (`SolvesApiTests`, `SolveManagementApiTests`, `SchemaTests`, `RegistrationDefaultsTests`, `StatsCalculatorTests` with the real JUnit and AssertJ, and so on). One compile error in `ScrambleEndpointTests` (a helper named `get` hid the static import) was fixed.
- Frontend: `npm test`, 89 tests in 8 files pass (timer state machine, inspection penalties, offline queue, time formatting and parsing, cube net, route guard, the `useTimer` hook). `npm run build` succeeds.
- Postman: the collection's folders 1 to 8 were run end to end against a fresh database, 24 requests, 32 test assertions, all passed.
- Browser: the app was driven with Playwright (Chromium) at 1920x1080, 1366x768 and 390x844: log in, timer with Space (hold, green, run, stop), inspection with +2 and DNF, penalties with buttons and Ctrl+1/2/3, Ctrl+Z delete, typing mode, the solve detail dialog, settings saved and reloaded, creating, renaming, switching and deleting sessions, the graph, export and import of CSV and JSON, the offline queue (backend stopped, solve kept across a reload, sent when the backend is back), the "Session expired" message, no horizontal scrolling and no layout shift.

### Manual browser checklist

With the backend (`./mvnw spring-boot:run`) and frontend (`npm run dev`) running, on a fresh database (delete `data/cstimer.db` first):

1. Log in as `demo@cstimer.test` / `Demo12345!`. "Session 1" is active and the stats show 120 solves, 3 DNFs, and values for mo3 and ao100. Nothing says ao5 or ao12.
2. Hold Space: the time turns red, then green after 0.3 s. Release, wait, press any key. The solve appears at the top of the list and the stats update. A new scramble and cube net appear.
3. Ctrl+2 marks it +2 (time shows `12.34+`), Ctrl+3 DNF, Ctrl+1 back to OK. Ctrl+Z asks, then deletes it.
4. Settings: turn on inspection. Press Space: a 15 s countdown. Wait past 15 s and start: the solve gets +2. Past 17 s: DNF. Reload: the setting is still on.
5. Switch to Typing, type `1234`, Enter: a 12.34 solve.
6. Click a time: the detail dialog shows its scramble and date; add a comment and close; reopen to see it saved.
7. Sessions menu: create "Test", switch to it (empty stats), rename it, delete it.
8. Graph: points for every solve, mo3 and ao100 lines.
9. Export CSV: the file is named `cstimer-Session 1.csv` and opens in Excel with the right columns. Import it into a new session: "Imported 120".
10. Stop the backend and finish a solve: a banner says one solve is waiting. Reload the page: still waiting. Start the backend: within a few seconds the banner goes away and the solve is in the list once.
11. In DevTools, change a few characters of `cstimer.token` in Local Storage and reload: the login page says "Session expired, please log in again".
12. Narrow the window below 800 px: Timer, Stats and Times become tabs and nothing scrolls sideways.

---

Run `./mvnw test`. Tests run on a temporary SQLite file created from `schema.sql`, so no database server is needed.

HOM-10 and HOM-11 were prepared without being able to download Maven dependencies, so the suite still has to be run once on your machine.

Manual check for HOM-11:

1. Delete `data/` if it exists, then start the app. `data/cstimer.db` appears.
2. Register and log in through Swagger (`/docs`).
3. Run `sqlite3 data/cstimer.db "select id, email from users;"` and confirm the row is there.
4. Stop and restart the app, then log in again. The account is still there.


HOM-12 was also written without being able to run Maven. `SchemaTests` covers the acceptance criteria (five tables, foreign keys on, cascade delete, CHECK on penalty); run `./mvnw test` once.

Manual check for HOM-12:

1. Delete `data/`, start the app, then run `sqlite3 data/cstimer.db ".tables"`. Expect five tables.
2. `sqlite3 data/cstimer.db "INSERT INTO solves (session_id,time_ms,penalty,scramble,solved_at) VALUES (1,1,'BOGUS','R',CURRENT_TIMESTAMP);"` must fail (it also needs `PRAGMA foreign_keys=ON;` first in the CLI).

HOM-13 was also written without being able to run Maven. New tests: `RegistrationDefaultsTests` (session and settings on register, no orphans on duplicate email, token lifetime from properties) and `DemoDataTests` (only `demo@cstimer.test`). `AuthInfrastructureTests` changed for the slimmer `/api/users/me` response.

Manual check for HOM-13:

1. Delete `data/`, start the app, and register a user in Swagger (`/docs`).
2. `sqlite3 data/cstimer.db "select * from solve_sessions; select * from user_settings;"` shows one "Session 1" and one settings row whose `active_session_id` matches.
3. Register the same email again (409), then repeat step 2: still one row each.

HOM-14 was written without being able to run `npm install` (no network), so the Vite build and the page itself have not been run. Only the API client logic was exercised, against a stubbed `fetch` (token header, error format, 401 hook, network failure).

Manual check for HOM-14 (Node 20.19+):

1. Start the backend (`./mvnw spring-boot:run`).
2. `cd frontend && npm install && npm run dev`, then open http://localhost:5173. The placeholder timer shows. `/login` and `/register` show placeholders too.
3. The green line "Backend reachable ... (HTTP 401, no CORS error)" confirms the test call works. Open the browser console: there must be no CORS error.
4. Stop the backend and reload: the line turns red with "Cannot reach the server".

HOM-15 (login page): the JSX and styling have not been run (no `npm install` in the sandbox). Only `validation.js` and `api/auth.js` were tested, with a stubbed `fetch`.

Manual check for HOM-15 (backend and frontend running, backend started with `app.demo.enabled=true`):

1. Open http://localhost:5173/login. A centered dark card shows.
2. Submit empty: inline errors "Email is required" and "Password is required", no request sent (check the Network tab). Type `abc` as email: "Enter a valid email address".
3. Log in as `demo@cstimer.test` with a wrong password: red box "Invalid email or password"; the email field keeps its value; the button is enabled again.
4. Log in as `demo@cstimer.test` / `Demo12345!`, pressing Enter in the password field: you land on `/`, and the browser's Application > Local Storage shows `cstimer.token`.
5. While logged in, open http://localhost:5173/login: you are sent back to `/`.
6. While the request runs the button shows "Logging in…" and is disabled (throttle the network to Slow 3G to see it).

HOM-16 (register page): the JSX and styling have not been run (no `npm install` in the sandbox). Only `validation.js` and `api/auth.js` were tested, with a stubbed `fetch`.

Manual check for HOM-16 (backend and frontend running):

1. Open http://localhost:5173/register. Submit empty: inline errors under all five fields, no request sent (Network tab).
2. Enter different values in Password and Confirm password: "Passwords do not match" and no request is sent.
3. Register `demo@cstimer.test` (or any email that already exists): "Email already taken" appears under the Email field and everything typed stays in the form.
4. Register a new email: you land on `/login` with a green "Account created, please log in" box.
5. Log in with the new account: you land on the timer page and see "You are logged in."
6. `sqlite3 data/cstimer.db "select * from solve_sessions; select * from user_settings;"` shows "Session 1" and a settings row for the new user (from HOM-13).

HOM-17 (route guard, logout, expired token): the React components have not been run (no `npm install` in the sandbox). Only `tokenStorage.js`, `api/users.js` and the 401 hook in `client.js` were tested, with stubs.

Manual check for HOM-17 (backend and frontend running):

1. Logged out (clear Local Storage first), open http://localhost:5173/: you are sent to `/login`.
2. Log in as `demo@cstimer.test` / `Demo12345!`: the timer shows with a top bar containing "Demo Cuber" and a Log out button.
3. Press F5: you stay logged in on the timer.
4. Click Log out: you land on `/login`. Press the browser's Back button: you do not see the timer (you are sent to `/login` again).
5. Expired token: log in, then in DevTools > Application > Local Storage edit the value of `cstimer.token` (change a few characters), and press F5. You land on `/login` with an amber "Session expired, please log in again" box, and the token is removed from storage.
6. Invalidated token: log in, change the password with `PUT /api/users/me/password` (Swagger or `demo.http`), and reload the page. The old token is rejected, so you get the same expired message.
7. Two tabs: log out in one tab; the other tab goes to `/login` as soon as you switch to it or reload.

HOM-18 (cube model): `Move`, `MoveTables` and `Cube` were compiled and run for real (Java 21 compiler with `-source 17`), because they need no libraries. `CubeTests` (JUnit) could not be run by Maven here; it was compiled and run against small stand-ins for JUnit and AssertJ, 18 of 18 test methods passed. A deliberate mistake in one move (B turning the wrong way) was caught by the Kociemba reference test.

Check for HOM-18: run `./mvnw test -Dtest=CubeTests` (or run `CubeTests` in IntelliJ). It needs no Spring context and takes under a second.

HOM-23 (solves API, create and list): written without being able to run Maven or download dependencies. The new main classes (`SolveRequest`, `SolveResponse`, `SolveService`, `SolveServiceImpl`, `SolveController`, the `SolveRepository` queries and `ResponseMapper.solve`) were compile-checked with `javac` against small stand-ins for the Spring, JPA and validation annotations, so they have no syntax or type errors, but they have not been started with Spring. `SolvesApiTests` (26 tests: defaults, penalty arithmetic, validation, 404 ownership, ordering, paging) has not been run at all.

Check for HOM-23: run `./mvnw test -Dtest=SolvesApiTests`. If a list test fails on ordering, look first at how `solved_at` is stored (the tests insert millisecond numbers with `JdbcTemplate` and the entity writes `java.util.Date`; both should be integers in SQLite with the default driver settings).

Manual check for HOM-23 (backend running, logged in as `demo@cstimer.test`, token in the Authorize box of `/docs`):

1. `POST /api/sessions/1/solves` with `{"timeMs":12345,"scramble":"R U2 F' D L2 B"}`: 201, `penalty` NONE, `effectiveTimeMs` 12345.
2. Same with `"penalty":"PLUS_TWO"`: `effectiveTimeMs` 14345. With `"penalty":"DNF"`: `effectiveTimeMs` null.
3. `GET /api/sessions/1/solves`: the newest solve is first. `?limit=1` returns one solve; `?limit=1&before=<its id>` returns the next one.
4. `sqlite3 data/cstimer.db "select id, session_id, time_ms, penalty, scramble from solves;"` shows the rows.
5. Register a second user, log in as them, and `POST /api/sessions/1/solves`: 404 "Session not found", and no new row appears in the table.
6. Send `{"timeMs":0,"scramble":""}`: 400 with `fieldErrors` for `timeMs` and `scramble`.

HOM-24 (patch, delete, reset): written without being able to run Maven. The new main classes (`SolveUpdateRequest`, `SolveItemController`, the new methods of `SolveService`, `SolveServiceImpl`, `SolveController` and `SolveRepository`) were compile-checked with `javac` against stand-ins for the Spring annotations, but not started with Spring. `SolveManagementApiTests` (19 tests: penalty arithmetic, comment set and clear, empty body 400, delete, reset, 404 for another user on patch, delete and reset) has not been run.

Check for HOM-24: run `./mvnw test -Dtest=SolveManagementApiTests`. If the reset test fails, look at `SolveRepository.deleteAllBySessionId`, the one bulk JPQL delete in the project.

Manual check for HOM-24 (backend running, logged in as `demo@cstimer.test`, one solve saved with `POST /api/sessions/1/solves`):

1. `PATCH /api/solves/<id>` with `{"penalty":"PLUS_TWO"}`: `effectiveTimeMs` is `timeMs + 2000`. With `{"penalty":"DNF"}`: null. With `{"penalty":"NONE"}`: back to `timeMs`.
2. `{"comment":"lockup on PLL"}` sets the comment and leaves the penalty. `{"comment":null}` clears it.
3. `{}` returns 400.
4. `sqlite3 data/cstimer.db "select id, time_ms, penalty, comment from solves;"` shows the changes and `time_ms` unchanged.
5. `DELETE /api/solves/<id>`: 204, the row is gone; the same call again returns 404.
6. Save three solves, then `DELETE /api/sessions/1/solves`: 204, `GET /api/sessions/1/solves` returns `[]`, and `GET /api/sessions` still lists the session with `solveCount` 0.
7. Log in as a second user: `PATCH`, `DELETE` of the first user's solve id and the reset of session 1 all return 404, and the first user's rows are untouched.

HOM-28 (stats calculator): unlike the Spring tickets, this one was actually run. `StatsCalculator` has no Spring or database code, so its 25 tests (`StatsCalculatorTests`) were compiled with `javac` and executed here, and all 25 passed. Only JUnit and AssertJ themselves were replaced by tiny stand-ins (the tests use `@Test`, `assertThat(...).isEqualTo/isNull/isNotNull/isTrue/isFalse` and nothing else), so run `./mvnw test -Dtest=StatsCalculatorTests` once to confirm with the real libraries.

Hand-checked values in the tests: 1..100 s gives ao100 = 50.5 s; 1..20 s gives session average 10.5 s; 1..21 s gives 11 s; 91 solves of 10 s then 10 of 20 s gives latest ao100 10556 ms and best ao100 10444 ms.

