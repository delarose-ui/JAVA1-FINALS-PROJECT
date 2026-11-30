# Database

SQLite file `data/cstimer.db`. Tables are created by `src/main/resources/schema.sql` on every start
(`CREATE TABLE IF NOT EXISTS`, so it is safe to repeat). Hibernate does not touch the schema (`ddl-auto=none`).
Foreign keys are enforced (`?foreign_keys=on` in the JDBC URL).

## ERD

```mermaid
erDiagram
    users ||--o{ user_authorities : has
    users ||--o{ solve_sessions : owns
    users ||--o| user_settings : has
    solve_sessions ||--o{ solves : contains
    solve_sessions |o--o| user_settings : "active_session_id"

    users {
        INTEGER id PK
        TEXT first_name
        TEXT last_name
        TEXT email UK
        TEXT password
        TIMESTAMP created_at
        TIMESTAMP updated_at
        INTEGER token_version
    }
    user_authorities {
        INTEGER user_id FK
        TEXT authority
    }
    solve_sessions {
        INTEGER id PK
        INTEGER user_id FK
        TEXT name
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }
    solves {
        INTEGER id PK
        INTEGER session_id FK
        INTEGER time_ms
        TEXT penalty
        TEXT scramble
        TEXT comment
        TIMESTAMP solved_at
    }
    user_settings {
        INTEGER user_id PK, FK
        BOOLEAN inspection_enabled
        BOOLEAN hide_time_while_running
        INTEGER time_precision
        INTEGER active_session_id FK
    }
```

## Rules in the schema

| Rule | Where |
| -- | -- |
| Deleting a user deletes their authorities, sessions, solves and settings | `ON DELETE CASCADE` |
| Deleting a session deletes its solves | `solves.session_id ... ON DELETE CASCADE` |
| Deleting the active session clears the pointer, keeps the settings row | `active_session_id ... ON DELETE SET NULL` |
| Session names are unique per user | `UNIQUE (user_id, name)` |
| `penalty` is `NONE`, `PLUS_TWO` or `DNF` | `CHECK` on `solves.penalty` |
| `time_ms` is not negative | `CHECK (time_ms >= 0)` |
| `time_precision` is 2 or 3 | `CHECK` on `user_settings.time_precision` |
| Fast "solves of a session in time order" | index `(session_id, solved_at)` |

`time_ms` stores the raw time. A `PLUS_TWO` penalty adds 2000 ms when displaying and in statistics
(`Solve.getEffectiveTimeMs()`); a `DNF` has no effective time.

## Entities

`User`, `SolveSession`, `Solve`, `UserSettings` and enum `Penalty`, in `com.iacademy.cstimer.entity`.
`UserSettings.activeSessionId` is a plain column (not a relation) so the database can null it on session delete.

## Demo data

With `app.demo.enabled=true` (the default `local` profile), `DemoDataConfig` creates `demo@cstimer.test` and fills it on the first start: "Session 1" with 120 solves from a fixed random seed (about 13.5 s each, DNFs at solves 41, 71 and 113, +2 at 17, 47, 77 and 107, a few comments, spread over the last days) and "Short session" with 5 solves. Seeding runs in one transaction and only while the account is untouched (no "Short session" and no solves), so restarts never add a second copy. Delete `data/cstimer.db` to start over.

## Import and export

Export and import do not change the schema: an export is a read of `solves` for one session, oldest first, and an import inserts rows into `solves` through the same validation as `POST /solves`, flushing every 500 rows. Ids and `session_id` are never taken from a file, so an import always goes into the session in the URL.
