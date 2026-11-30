# API reference

Base URL: `http://localhost:8080`. Interactive documentation: `/docs`.

For protected routes, send `Authorization: Bearer <token>`. User routes always operate on the current user's own data.

## Endpoints

| Method | Route | Access | Success |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Public | 201, empty body. Also creates "Session 1" and the user's settings row |
| POST | `/api/auth/login` | Public | 200, token |
| GET | `/api/users/me` | Logged in | 200, user |
| PUT | `/api/users/me` | Logged in | 200, updated user |
| PUT | `/api/users/me/password` | Logged in | 204 |
| GET | `/api/scrambles/3x3?length=20&mode=random-move` | Logged in | 200, scramble, facelets and mode |
| GET | `/api/sessions` | Logged in | 200, my sessions with solve counts |
| POST | `/api/sessions` | Logged in | 201, the new session |
| PUT | `/api/sessions/{id}` | Logged in | 200, the renamed session |
| DELETE | `/api/sessions/{id}` | Logged in | 204 |
| POST | `/api/sessions/{sessionId}/solves` | Logged in | 201, the saved solve |
| GET | `/api/sessions/{sessionId}/solves?limit=&before=` | Logged in | 200, solves of one session, newest first |
| PATCH | `/api/solves/{id}` | Logged in | 200, the updated solve |
| DELETE | `/api/solves/{id}` | Logged in | 204 |
| DELETE | `/api/sessions/{sessionId}/solves` | Logged in | 204, all solves of the session deleted |
| GET | `/api/sessions/{sessionId}/stats` | Logged in | 200, statistics of the session |
| GET | `/api/sessions/{sessionId}/stats/trend` | Logged in | 200, times, mo3 and ao100 per solve, for the graph |
| GET | `/api/settings` | Logged in | 200, my settings |
| PUT | `/api/settings` | Logged in | 200, the saved settings |
| GET | `/api/sessions/{sessionId}/export?format=csv` | Logged in | 200, a CSV or JSON file download |
| POST | `/api/sessions/{sessionId}/import` | Logged in | 200, counts of imported and skipped solves |

## Scrambles

`GET /api/scrambles/3x3` returns a random-move scramble and the cube state it produces:

```json
{
  "scramble": "B2 F L2 D2 B L' R D' U2 L2 R F L2 U R F' B R' L D'",
  "facelets": "UFLUUDURLDBDLRRURRBUBLFBBFFUDRRDFRLFFFRBLDDDLFLLBBUDUB",
  "mode": "random-move"
}
```

`facelets` has 54 characters: the faces in the order U, R, F, D, L, B, nine stickers each, read row by row as in the unfolded net. It is the state after applying `scramble` to a solved cube, so a cube-net preview needs no cube logic in the frontend.

The optional query parameter `length` is the number of moves, 15 to 30 (default 20). Any other value, including text, returns 400. Every call returns a new scramble. No token returns 401.

`mode` is `random-move` (default) or `random-state`; anything else returns 400 "mode must be random-move or random-state". `random-state` picks a uniformly random cube state and returns a two-phase solver's scramble for it (at most 25 moves, usually 22); `length` is ignored. While the solver's tables are still being built (about 1.5 s after startup) or if building failed, a random-move scramble is returned instead and `mode` in the response says `random-move`. The frontend always asks for `random-state`.

## Sessions

A session is one practice list, like csTimer's session dropdown. Every account starts with "Session 1".

```json
[
  {"id": 1, "name": "Session 1", "solveCount": 12},
  {"id": 2, "name": "Weekend practice", "solveCount": 0}
]
```

Create and rename both send `{"name": "Weekend practice"}` and return the session in the same shape.

Rules:

- The name is required, 1 to 50 characters, trimmed, and unique among my sessions (an exact, case-sensitive match). A duplicate returns 409. Renaming a session to its own name is allowed.
- Creating a session does not make it the active one; the settings endpoint (HOM-32) does that.
- Deleting a session deletes its solves. If it was the active session, the active session moves to my oldest remaining session.
- My last session cannot be deleted: 400 "You must keep at least one session".
- Another user's session, or an id that does not exist, returns 404. A non-numeric id returns 400.

## Solves

A solve is one timed attempt inside one of my sessions.

Save a solve with `POST /api/sessions/{sessionId}/solves`:

```json
{"timeMs": 12345, "scramble": "R U2 F' D L2 B", "penalty": "NONE", "solvedAt": "2026-11-24T08:00:00Z", "comment": "clean solve"}
```

Only `timeMs` and `scramble` are required. `penalty` defaults to `NONE` and `solvedAt` (ISO-8601, UTC) to the time of the request. The response is `201`:

```json
{
  "id": 7,
  "sessionId": 1,
  "timeMs": 12345,
  "penalty": "NONE",
  "effectiveTimeMs": 12345,
  "scramble": "R U2 F' D L2 B",
  "comment": "clean solve",
  "solvedAt": "2026-11-24T08:00:00Z"
}
```

`timeMs` is the raw time. `effectiveTimeMs` is what the timer shows and what statistics use: `timeMs + 2000` for `PLUS_TWO`, `timeMs` for `NONE`, and `null` for `DNF`.

Validation (400, with `fieldErrors` for the first three):

- `timeMs` is required, 1 to 86400000 (24 hours).
- `scramble` is required, not blank, at most 500 characters. It is trimmed. The server does not check that it is a legal scramble.
- `comment` is optional, at most 255 characters. It is trimmed, and a blank comment is stored as `null`.
- `penalty` must be exactly `NONE`, `PLUS_TWO` or `DNF`, and `solvedAt` must be an ISO-8601 instant such as `2026-11-24T08:00:00Z`; anything else returns 400 "Invalid request body or parameter".

List a session's solves with `GET /api/sessions/{sessionId}/solves`. The array is ordered newest first by `solvedAt`; solves with the same `solvedAt` are ordered by `id`, newest first.

- `limit`: how many solves to return, 1 to 500 (default 100). Anything else returns 400.
- `before`: the `id` of the last solve of the previous page; only older solves are returned. It must be a solve of the same session, otherwise 400 "before must be the id of a solve in this session".

Paging example: `GET .../solves?limit=50` returns the 50 newest. If the last one has `id` 312, `GET .../solves?limit=50&before=312` returns the next 50. A page shorter than `limit` is the last one.

Another user's session, or an id that does not exist, returns 404 "Session not found" for both routes. Nothing is saved in that case.

### Change, delete and reset

`PATCH /api/solves/{id}` changes the penalty and/or the comment of a solve and returns the updated solve (200):

```json
{"penalty": "PLUS_TWO"}
{"comment": "lockup on PLL"}
{"penalty": "DNF", "comment": "popped"}
```

- Send at least one of the two fields. `{}`, an empty body, or a body with only other fields returns 400 "Send a penalty and/or a comment to change".
- `penalty` is `NONE`, `PLUS_TWO` or `DNF`. `null` returns 400. `PLUS_TWO` makes `effectiveTimeMs` equal to `timeMs + 2000`, `DNF` makes it `null`, and `NONE` restores `timeMs`.
- `comment` is at most 255 characters and is trimmed. `null` or a blank string clears it. A field that is left out is not changed.
- A rejected request changes nothing, not even its valid fields.
- The raw `timeMs`, the scramble, `solvedAt` and the session never change through this route; other fields in the body have no effect.

`DELETE /api/solves/{id}` deletes one solve (204). Deleting it again returns 404.

`DELETE /api/sessions/{sessionId}/solves` is "reset session": it deletes every solve of that session and returns 204, also when the session was already empty. The session itself, the user's other sessions and their solves are kept.

For all three routes, another user's solve or session, or an id that does not exist, returns 404 ("Solve not found" or "Session not found") and nothing is changed. A non-numeric id returns 400.

## Statistics

`GET /api/sessions/{sessionId}/stats` computes everything from the session's solves (with penalties applied):

```json
{
  "count": 120,
  "dnfCount": 3,
  "single": {"current": {"timeMs": 12880, "dnf": false}, "best": {"timeMs": 8000, "dnf": false}, "worst": {"timeMs": 20241, "dnf": false}},
  "mo3": {"current": {"timeMs": 13421, "dnf": false}, "best": {"timeMs": 10215, "dnf": false}},
  "ao100": {"current": {"timeMs": 13560, "dnf": false}, "best": {"timeMs": 13402, "dnf": false}},
  "sessionMean": {"timeMs": 13531, "dnf": false},
  "sessionAverage": {"timeMs": 13544, "dnf": false}
}
```

- Each value is `null` when there are too few solves (mo3 needs 3, ao100 needs 100, session average needs 3), never 0.
- A DNF result is `{"timeMs": null, "dnf": true}`. mo3 is a DNF if any of its 3 solves is. `best` and `worst` are the fastest and slowest solves that have a time (DNF only when every solve is a DNF).
- ao100 drops the 5 fastest and 5 slowest (DNFs count as slowest) and is a DNF only if a DNF is left after that. The session average does the same with `ceil(5% of count)`. The session mean ignores DNFs (`null` if every solve is a DNF).
- Results are whole milliseconds, rounded half up.
- There is no ao5 or ao12, by design.

`GET /api/sessions/{sessionId}/stats/trend` returns parallel arrays, oldest solve first, for the graph:

```json
{
  "solveIds": [41, 42, 43],
  "times": [{"timeMs": 12880, "dnf": false}, {"timeMs": null, "dnf": true}, {"timeMs": 11200, "dnf": false}],
  "mo3": [null, null, {"timeMs": null, "dnf": true}],
  "ao100": [null, null, null]
}
```

`mo3[i]` and `ao100[i]` are the values after solve `i`. Both routes return 404 for another user's session.

## Settings

```json
{"inspectionEnabled": false, "hideTimeWhileRunning": false, "timePrecision": 2, "activeSessionId": 1}
```

`GET /api/settings` returns them (creating the row with these defaults if it is missing). `PUT /api/settings` takes all four fields and returns what was saved:

- `inspectionEnabled` and `hideTimeWhileRunning` are required booleans.
- `timePrecision` is 2 or 3 decimals; anything else is 400 "must be 2 or 3".
- `activeSessionId` may be `null`. A session id that does not exist or is not mine returns 404 "Session not found".

## Export and import

`GET /api/sessions/{sessionId}/export?format=csv` (default) or `format=json` returns a file with `Content-Disposition: attachment; filename="cstimer-<session name>.csv"` (or `.json`). Any other format is 400.

CSV (UTF-8 with a byte order mark, so Excel reads it correctly), oldest solve first:

```
solve_no,time_ms,penalty,effective_time_ms,scramble,comment,solved_at
1,15990,NONE,15990,B' F D B2 U2 L B D B D2 L' D F2 B D2 B U2 D F2 R2,,2026-11-27T07:24:33.802Z
2,13844,DNF,,R U R' U',lockup,2026-11-27T07:25:10.115Z
```

Text cells that start with `=`, `+`, `-` or `@` are written with a leading `'` so spreadsheets do not treat them as formulas. JSON:

```json
{
  "session": "Session 1",
  "exportedAt": "2026-11-30T07:38:59.640Z",
  "solves": [
    {"timeMs": 15990, "penalty": "NONE", "effectiveTimeMs": 15990, "scramble": "B' F D ...", "comment": null, "solvedAt": "2026-11-27T07:24:33.802Z"}
  ]
}
```

`POST /api/sessions/{sessionId}/import` adds solves to the session (it never deletes any). Send one of:

- a multipart upload with the field `file` (a `.csv` or `.json` file, at most 5 MB);
- a JSON body (`Content-Type: application/json`): an array of solves, or an export object with a `solves` array;
- a CSV body (`Content-Type: text/csv`).

CSV needs a header line with at least `time_ms` and `scramble`; `penalty` (default `NONE`), `comment` and `solved_at` (ISO-8601, default now) are optional and other columns, such as `solve_no`, are ignored. JSON solves use `timeMs`, `scramble`, `penalty`, `comment`, `solvedAt`. Each row is validated like `POST /solves`. Bad rows are skipped:

```json
{"imported": 2, "skipped": 1, "errors": ["Row 3: timeMs must be greater than or equal to 1"]}
```

`errors` lists at most the first 10 problems. A file that cannot be read at all (no header, not JSON, empty, more than 10,000 solves) is a 400 and nothing is imported.

## Request bodies

Registration:

```json
{"firstName":"New","lastName":"Cuber","email":"new@iacademy.test","password":"Classroom123!"}
```

Login:

```json
{"email":"demo@cstimer.test","password":"Demo12345!"}
```

Update profile (names are trimmed before saving):

```json
{"firstName":"Alex","lastName":"Santos"}
```

Password change:

```json
{"oldPassword":"Demo12345!","newPassword":"NewPassword123!","newPassword2":"NewPassword123!"}
```

Password changes invalidate all existing tokens for that account. Log in again with the new password.

## Responses

Login returns `{"token":"<jwt>"}`. The token is valid for 8 hours by default (`spring.jwt.expiration`, in milliseconds).

User response:

```json
{
  "id": 1,
  "firstName": "Demo",
  "lastName": "Cuber",
  "email": "demo@cstimer.test"
}
```

## Validation and errors

Names are nonblank and at most 30 characters; email is valid and at most 100 characters on registration. Password inputs are nonblank and 5-30 characters.

| Code | Meaning |
| --- | --- |
| 400 | Invalid JSON, fields or parameters; invalid password-change inputs |
| 401 | Missing/invalid/expired token, deleted account, or incorrect credentials |
| 403 | Logged-in caller lacks permission for the action |
| 404 | Requested record does not exist or belongs to another user |
| 409 | Duplicate email or session name |
| 413 | Uploaded file larger than 5 MB |

Handled validation, authentication and business-rule errors use this shape:

```json
{
  "status": 400,
  "message": "Check the request fields",
  "timeStamp": 1793664000000,
  "fieldErrors": {"firstName":"must not be blank"}
}
```

`fieldErrors` is empty for errors that do not concern a specific DTO field. Unexpected server errors and unknown routes may use Spring Boot's default error representation.
