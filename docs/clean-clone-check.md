# Clean-clone check (Version 9)

Question: can a new person start the whole system from the repository alone, with an empty database?

Run it in a NEW folder, not in the development folder. The new folder gets its own database volume, so Flyway must build the
schema from nothing. Stop the development stack first, because both use the same container names and ports.

| Step | Do this | Expect | Result |
|------|---------|--------|--------|
| 1 | In the development folder: stop IntelliJ's backend and run `docker compose down` (without `-v`). | Containers stop. Development data is kept. | |
| 2 | `git clone https://github.com/Abel1829/foodbridge.git C:\Temp\foodbridge-clean` and `cd C:\Temp\foodbridge-clean` | The folder has `Dockerfile`, `docker-compose.yml`, `.env.example`, no `.env`. | |
| 3 | `Copy-Item .env.example .env`, then edit `.env` and set your own `POSTGRES_PASSWORD`. | `.env` exists in the new folder only. | |
| 4 | `docker compose --profile full up -d --build` (the first build takes several minutes). | Both images build. No error. | |
| 5 | `docker compose ps` until `foodbridge-app` shows `healthy`. | Both containers `healthy`. | |
| 6 | `docker compose logs app` and find the Flyway lines. | Two migrations applied to an empty database (V1, V2). | |
| 7 | `curl.exe http://localhost:8084/actuator/health` | `{"status":"UP"}` | |
| 8 | Open http://localhost:8084 in a browser. | The FoodBridge login page. | |
| 9 | `powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1 *>&1 \| Tee-Object smoke-output.txt` | `ALL CHECKS PASSED`, every line `PASS`. | |
| 10 | `docker compose restart app`, wait for `healthy`, run the smoke test again. | Still passes. Data from the first run is still there. | |
| 11 | `docker compose down -v` in the new folder, then delete the folder. In the development folder run `docker compose up -d`. | The development database is back with its data. | |

Save as evidence in `docs/evidence/clean-clone/` (in the development folder): `smoke-output.txt` (from step 9), the output of `docker compose ps`
(step 5), the Flyway lines from step 6, and a screenshot of step 8. Do not edit them, and never save `.env`.
If a step fails, write what happened in the Result column. Do not change the Expect column.

What this check does not show: another operating system, another Docker version, a machine without internet access,
or more than one running copy of the application.
