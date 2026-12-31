# ShowTime: setup from scratch (Windows 11)

This takes you from a clean machine to booking a ticket. About 30–45 minutes, mostly downloads.

---

## 1. Install the tools

Open **PowerShell as Administrator**:

```powershell
winget install Git.Git
winget install Docker.DockerDesktop
wsl --install
```

**Restart your PC.** Then:

1. Open **Docker Desktop** and finish its setup. In *Settings → General*, keep **"Use the WSL 2 based engine"** ticked.
2. Give Docker enough memory. The full stack is 13 containers (~5 GB). Create `C:\Users\<you>\.wslconfig`:
   ```
   [wsl2]
   memory=8GB
   processors=4
   ```
   Then run `wsl --shutdown` in PowerShell and reopen Docker Desktop.
3. Check: `docker run hello-world` prints "Hello from Docker!".

Only needed if you want to **edit and run code outside Docker** (section 6):
```powershell
winget install EclipseAdoptium.Temurin.25.JDK
winget install JetBrains.IntelliJIDEA.Community
winget install OpenJS.NodeJS.LTS
```

---

## 2. Get the code

Unzip `showtime-v1.zip` to `C:\Projects\showtime`. Avoid OneDrive, Desktop and Downloads; sync and long paths cause trouble.

> If you run Docker from **WSL Ubuntu** (like MarketX), put the project inside Ubuntu instead, e.g. `~/projects/showtime`
> (copy it with `cp -r /mnt/c/Projects/showtime ~/projects/`). Builds are much faster from the Linux filesystem.

---

## 3. Start everything

```powershell
cd C:\Projects\showtime
docker compose up -d --build
```

The first run downloads images and Maven/npm dependencies: **5–10 minutes**. Later starts take under a minute.

Check that everything is up:

```powershell
docker compose ps
```

All 13 should be `running` (`postgres` and `kafka` say `healthy`). Keycloak needs about a minute after starting.
If something keeps restarting, see its log: `docker compose logs booking` (or `catalog`, `inventory`, ...).

---

## 4. Try the whole flow

1. Open **http://localhost:4200**. Pick a city and date, then click a showtime.
2. Select 2–3 seats and click **Log in to book**. Log in as `customer1` / `customer1`.
3. Back on the seat map, select seats again and click **Proceed to pay**. The seats are now held for 10 minutes.
   - Open the same show in a **second browser window** (incognito): the seats you're holding show as grey (taken). That's the live WebSocket update.
4. On checkout, click **Pay**. Within a second or two you get **Booking confirmed** with a QR ticket.
5. Open **http://localhost:8025** (Mailpit). The confirmation email with your ticket code is there.
6. Click **My bookings**. Your ticket with its QR code is listed. Click **Cancel booking**: the status changes to Cancelled, then "Refunded" a moment later, and the seats become free on the seat map again.
7. Try the failure paths:
   - Book again and click **Simulate failed payment**: the booking fails and the seats are released.
   - Book and wait 10 minutes without paying: the booking expires and the seats free up by themselves.
8. Watch the events: **http://localhost:8090** (Kafka UI) → Topics → `payment.events` / `booking.events` → Messages.
9. Try the **Partner hub**: log out, log in as `partner1` / `partner1` and click **Partner hub** in the top bar.
   Add a movie, schedule it on a screen, and watch tickets sell in *Shows & sales*. Cancel a show that has bookings:
   the customer's booking turns *Cancelled → Refunded* and they get an email in Mailpit.
10. Check a ticket at the "gate" from the hub's **Verify tickets** page, or the API: in Swagger at http://localhost:8083/api/bookings/swagger-ui.html, authorize with a
   `partner1` token and call `GET /api/bookings/tickets/verify?code=<ticket code from the email>`.

---

## 5. Put it on GitHub

```powershell
cd C:\Projects\showtime
git init -b main
git add .
git commit -m "ShowTime v1: catalog, live seat map, booking saga, MockPay, tickets, emails"
```

Create an **empty** repository `showtime` on github.com (no README, no .gitignore), then:

```powershell
git remote add origin https://github.com/<your-username>/showtime.git
git push -u origin main
git checkout -b dev
git push -u origin dev
```

First commit on a new machine? Set your identity once:
`git config --global user.name "Your Name"` and `git config --global user.email "you@example.com"`.

---

## 6. Working on the code (optional)

You can keep everything in Docker and rebuild one service after a change:

```powershell
docker compose up -d --build booking
```

Or run services from **IntelliJ** for debugging with breakpoints:

1. Start only the infrastructure:
   ```powershell
   docker compose up -d postgres redis kafka kafka-ui keycloak mailpit
   ```
   (If the full stack is running, stop just the service you want to debug, e.g. `docker compose stop booking`.)
2. IntelliJ → *Open* → `C:\Projects\showtime\pom.xml` → *Open as Project*. Set the SDK to **JDK 25** (*File → Project Structure*).
3. Wait for Maven to import, then pick a run configuration (top-right dropdown: `catalog (8081)`, `booking (8083)`, …, or **All services**) and press Run.
   These work in the free edition of IntelliJ.
4. Frontend with live reload:
   ```powershell
   cd frontend\customer-app
   npm install
   npx ng serve
   ```
   Stop the `frontend` container first (`docker compose stop frontend`) so port 4200 is free.

---

## 7. Everyday commands

| Task | Command |
| --- | --- |
| Start everything | `docker compose up -d` |
| Rebuild after code changes | `docker compose up -d --build` |
| Status | `docker compose ps` |
| Follow a service's logs | `docker compose logs -f booking` |
| Stop (keep data) | `docker compose down` |
| Reset all data (fresh database, Keycloak users re-imported) | `docker compose down -v` then `docker compose up -d` |

---

## 8. Troubleshooting

| Problem | Fix |
| --- | --- |
| Build fails (red Maven or npm error) | Copy the error lines and send them over; it's usually a one-line fix |
| `port is already allocated` | Something else uses that port (often 8080 or 5432). Find it with `netstat -ano \| findstr :8080`, stop it with `taskkill /PID <pid> /F` |
| A service keeps restarting | `docker compose logs <service>`. Right after the first start it may restart once while Postgres/Kafka finish starting; that's fine |
| Login page shows "Invalid redirect uri" | Open the app at exactly `http://localhost:4200` (not 127.0.0.1) |
| 401 errors after logging in | Keycloak wasn't ready when the page loaded. Wait a minute, then reload the page and log in again |
| No shows listed | Pick tomorrow or later. Demo shows are created for the next 7 days every time catalog starts |
| Seat map doesn't update live | Port 8082 must be reachable: `docker compose ps inventory` should be running |
| No email in Mailpit | `docker compose logs notification`; emails arrive a second or two after the booking is confirmed |
| Login page still looks like plain Keycloak | The `keycloak-setup` container applies the theme a minute after start. Check `docker compose logs keycloak-setup` shows "ShowTime login theme applied", then hard-refresh the login page (Ctrl+F5). Run it again any time: `docker compose up keycloak-setup` |
| Laptop very slow | Raise `memory` in `.wslconfig` to 10GB, or stop what you don't need: `docker compose stop kafka-ui` |
