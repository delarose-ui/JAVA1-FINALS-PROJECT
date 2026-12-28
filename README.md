# csTimer 3x3 with Time Attack

A full-stack speedcubing timer for the 3x3 cube, inspired by [csTimer](https://cstimer.net). Log in, time your solves, track your averages, or race a burning watermelon in Time Attack mode.

Java course final project at iAcademy, 2026.

![The timer page, with a scramble, cube preview, statistics and solve list](docs/images/timer.png)

## Time Attack

Pick a target time and finish your solve before the fuse burns out.

- Six tiers: Sub-60, 50, 40, 30, 20 and 10. Clearing one unlocks the next.
- Penalties count, so a +2 can cost you the tier.
- If the countdown reaches zero, the watermelon bursts and the solve is not saved.
- Progress is remembered in your browser.

| Racing the fuse | Out of time |
| --- | --- |
| ![Countdown beside a watermelon with a burning fuse](docs/images/time-attack.png) | ![You lost screen covered in juice splashes](docs/images/you-lost.png) |

## Other features

- **Timer:** hold Space to arm, release to start, any key to stop. Optional 15-second inspection, or type times in by hand.
- **Scrambles:** random-state scrambles with a preview of the scrambled cube.
- **Solves:** +2 and DNF penalties, comments and separate sessions.
- **Statistics:** best and current single, mo3 and ao100, session averages and a trend graph.
- **Accounts:** registration and login, with each user's solves kept private.
- **Import and export:** CSV and JSON.
- **Offline queue:** solves are kept on your device and sent when the server is back.

![Trend graph of solve times, mo3 and ao100](docs/images/graph.png)

## Tech stack

| Part | Built with |
| --- | --- |
| Frontend | React 19, React Router, Vite, JavaScript |
| Backend | Java 17, Spring Boot 4, Spring Security (JWT), Spring Data JPA |
| Database | SQLite |
| Tests | JUnit, Vitest, React Testing Library |

## Run it

You need **JDK 17 or newer** and **Node.js 20.19 or newer**. You do not need to install Maven or a database.

**1. Clone the repository**

```bash
git clone https://github.com/delarose-ui/JAVA1-FINALS-PROJECT.git
cd JAVA1-FINALS-PROJECT
```

**2. Add Time Attack to the app**

Time Attack is stored in its own folder, so copy it over the frontend first.

macOS or Linux:

```bash
cp -r time-attack/src/. iacademy-cstimer-HOM-28/cstimer/frontend/src/
```

Windows:

```bat
xcopy /E /Y time-attack\src iacademy-cstimer-HOM-28\cstimer\frontend\src
```

**3. Start the backend**

```bash
cd iacademy-cstimer-HOM-28/cstimer
sh mvnw spring-boot:run
```

On Windows, run `mvnw.cmd spring-boot:run` instead. The API starts at http://localhost:8080, with interactive docs at http://localhost:8080/docs.

**4. Start the frontend in a second terminal**

From the repository folder:

```bash
cd iacademy-cstimer-HOM-28/cstimer/frontend
npm install
npm run dev
```

Open http://localhost:5173 and register, or use the local demo account: `demo@cstimer.test` / `Demo12345!`

> The demo account and the signing key in `application.properties` are for local use only. Replace the key and turn off demo data before putting the app online.

## Run the tests

From `iacademy-cstimer-HOM-28/cstimer`:

```bash
sh mvnw test
```

From `iacademy-cstimer-HOM-28/cstimer/frontend`:

```bash
npm test
```

## Project structure

```text
JAVA1-FINALS-PROJECT/
├── iacademy-cstimer-HOM-28/cstimer/
│   ├── src/         Spring Boot backend and its tests
│   ├── frontend/    React app
│   ├── docs/        API, database and testing notes
│   └── requests/    Postman collection and HTTP examples
└── time-attack/     Time Attack mode (copied into frontend/src)
```

More detail: [API reference](iacademy-cstimer-HOM-28/cstimer/docs/API_REFERENCE.md) · [Database](iacademy-cstimer-HOM-28/cstimer/docs/DATABASE.md) · [Design decisions](iacademy-cstimer-HOM-28/cstimer/README.md)

## Credits

- Time Attack mode by [@delarose-ui](https://github.com/delarose-ui). See [all contributors](https://github.com/delarose-ui/JAVA1-FINALS-PROJECT/graphs/contributors).
- Built with AI-assisted development.
- Inspired by [csTimer](https://cstimer.net). This is a student project and is not affiliated with it.
