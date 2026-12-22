# Pothole Go

Civic non-profit platform with donation and event management modules.

- **Backend:** Spring Boot (Java 17+), port 8080
- **Frontend:** React + Vite, port 5173
- **Database:** the team's Supabase Postgres, through the `DatabaseConnection` singleton

## First-time setup

1. **Database settings.** make sure the variables are in `.env` file.
   Project Settings → Database → Connection string → JDBC.
   Run `database/schema.sql` in the Supabase SQL Editor to create the project tables. Each repository seeds its own lookup rows when it is initialized.
2. **Open in IntelliJ.** Use File → Open and select this folder's `pom.xml` → Open as Project.
   Wait for the Maven download to finish. No Maven install is needed: the project uses the
   Maven wrapper (`mvnw`), pinned to Maven 3.9.9, which IntelliJ 2024.2 can import.
3. **Frontend packages.** In a terminal:

   ```bash
   cd frontend
   npm install
   ```

## Run (every time)

Start both, in this order, and keep both running while you test.

1. **Backend.** In IntelliJ, open `src/com/community/PotholeGoApplication.java` and click ▶ Run.
   Wait for `Started PotholeGoApplication` in the Run panel.
   From a terminal in this folder you can use `./mvnw spring-boot:run` instead, but not both at once.
2. **Frontend.** In a second terminal:

   ```bash
   cd frontend
   npm run dev
   ```

3. Open http://localhost:5173. The UI forwards `/api` calls to the backend.

**Stop:** ■ Stop in IntelliJ for the backend, Ctrl+C in the terminal for the frontend.

**After code changes:** restart the backend for Java changes. React changes reload in the browser by themselves.

Use **Theme** in the top bar to switch between light and dark mode. The first visit follows your device setting. The browser remembers your choice.

## Reports

Residents can submit a report in **My Panel → My reports → + New report**. Select a report to check its status or edit or delete it while it is pending.

Choose a district and enter a street or landmark. Press **Enter** or **Search map**, then select a match to fill the address and place the pin. You can also use **Pick location on map** and tap a point, or type coordinates below the map.

The map uses [OpenStreetMap](https://www.openstreetmap.org/copyright). **Search map** sends the address and district center to the Java backend. It asks [Photon](https://github.com/komoot/photon#demo-server) for matches when it has no recent result. The public Photon server is for occasional searches. To use your own server, set `PHOTON_URL` in the project root's `.env` to its search endpoint ending in `/api/` and restart the backend.

**Upload photo** accepts one JPEG, PNG or WebP up to 10 MB. The browser resizes it to a JPEG up to 1280 pixels on the longest side and 1 MB. Both the photo and map pin are optional.

In **Admin Panel → Reports**, filter by status and open a report to assign volunteers, update its status or link duplicates.

Choose **Possible duplicates** in the filter to see flagged reports. Open either report and select **Confirm duplicate** if they describe the same issue. The earlier report becomes the original. You can undo the link from either report under **Duplicate reports**.

The dashboard compares pending, assigned and in-progress reports of the same issue type. Two map pins must be within 50 meters. If either pin is missing, the reports must share a district and a matching address. For potholes without two addresses to compare, a shared road name in that district also prompts review. Blank locations alone never match. Only confirmed links affect the report count score. Unlinking makes a matching pair eligible for review again.

### How the address search proxy works

Residents can search with `GET /api/reports/locations?q=City+Stars&lat=30.056&lon=31.34`. The response contains up to five addresses with latitude and longitude.

`ReportController` calls the `LocationSearch` interface. Both `LocationSearchProxy` and `PhotonLocationSearch` implement it. The proxy reuses successful results, including empty lists, for 10 minutes. It calls `PhotonLocationSearch` for new or expired searches. Failed requests can be retried immediately.

The cache key combines the search text and map center. Capitalization and extra spaces make no difference. The backend shares up to 100 entries across residents, evicts the least recently used entry when full and clears the cache on restart.

On Windows, the Photon client uses the Windows trusted root certificates when available. An explicit Java `javax.net.ssl.trustStore` takes precedence. Other platforms use Java's default certificate settings.

Run `./mvnw test` and `node --test frontend/test/places.test.js` from the project root to test the search without contacting Photon.

### Report API

Sign in as a resident. Use `GET /api/reports/options` for district IDs and available types.
For example, submit this JSON to `POST /api/reports` with a valid district ID.

```json
{
  "type": "POTHOLE",
  "details": { "title": "Pothole by the school", "districtId": 1, "severity": 3 },
  "fields": { "road_name": "Main Street", "estimated_depth_cm": 12 },
  "decorators": ["NEAR_SCHOOL"]
}
```

- Residents list their reports at `GET /api/reports/me`. Use `GET`, `PUT` or `DELETE` on `/api/reports/{id}`. Residents can edit or delete only their own pending reports.
- Send `details.latitude` and `details.longitude` together. The `photoUrl` field accepts a JPEG data URL or an existing HTTP(S) photo link. Only the report details endpoint returns the photo.
- In **Admin Panel → Volunteers → Report assignments**, choose a report and a registered volunteer, then click **Assign volunteer**. Repeat to add more people. Volunteers see their own assignments under **Volunteer → My assigned reports**.
- Admins can use `GET /api/admin/reports` and `GET /api/admin/volunteers` to find IDs. Send `{"volunteerId": 2}` to `PATCH /api/admin/reports/{id}/assign` or `/unassign`. The first volunteer moves a pending report to Assigned. Removing the last volunteer returns it to Pending. The team is fixed once work starts.
- Volunteers list their assignments at `GET /api/volunteers/me/reports`. Admins change the report status using `PATCH /api/admin/reports/{id}/{action}` with `start`, `resolve`, `reopen` or `reject`. The reporter receives a notification after each status change.
- Admin list and detail responses include `possibleDuplicates` with the matching report ID, reason and distance in meters for map pins. The dashboard recalculates matches when it loads. Admins can manually link a duplicate using `POST /api/admin/reports/{id}/duplicates` with `{"duplicateId": 2}`. Include `"confirmMatch": true` to recheck a suggested pair during confirmation. Use `DELETE /api/admin/reports/{id}/duplicates/2` to unlink it.
- Run `./mvnw test` for the report tests. They use a temporary local PostgreSQL database and simulated notifications.

## Accounts

On startup, `UserRepository`, `DonationRepository`, and `DistrictRepository` ensure the standard roles, donation types, and three Cairo districts exist. On first start against a database with no admin or campaigns, `UserRepository` and `CampaignRepository` add the demo admin and three demo campaigns.

- **Demo admin** (seeded in `UserRepository`): `admin@potholego.org` / `admin123`
- **Anyone** can sign up from the login page. New accounts get the Resident role.

Logins are kept in server memory, so everyone has to log in again after the backend restarts. The data itself is saved.

## What to test

| Area | Steps |
|---|---|
| Landing | Total raised and featured campaigns are shown |
| Sign up / log in | Log in → Sign up, then log out and log in again |
| Donate | Campaigns → Donate, with Online, Check and In-kind. A receipt appears |
| My Panel | Your donations, receipts and profile editing |
| Admin Panel | Log in as the demo admin: stats, campaign create/edit/delete, remove donations, change roles |
| Events | As admin, create, publish, edit, or cancel events, optionally assign a district, and have the creator recorded automatically. Residents can register and receive a simulated confirmation; admins can mark attendance. Attended residents can print a certificate. |
| Beneficiaries | As admin, add beneficiaries and needs, manage active community programs and enrollments, record distributions, and assess program impact. Residents can offer help for open needs; admins review offers and confirm fulfillment by marking a need `MET`. Deleting a program also deletes its enrollments and their distribution/impact history. |
| Persistence | Restart the backend: everything is still there (also visible in Supabase's Table Editor) |

For an existing database, rerun `database/schema.sql` before using event districts, beneficiary management, or resident need offers. It adds the columns/tables idempotently; the application does not apply schema changes automatically.

## Troubleshooting

| Problem | Fix |
|---|---|
| `Port 8080 was already in use` | The backend is already running (often from IntelliJ). Use that one, or stop it first. |
| `Configure DATABASE_USERNAME, DATABASE_PASSWORD, and DATABASE_URL` | `.env` is missing or empty, or the backend was not started from this folder. In IntelliJ: Run → Edit Configurations → Working directory = this folder. |
| Red "Cannot resolve" errors in IntelliJ | Maven tab → ⟳ Reload All Maven Projects. If that fails: File → Invalidate Caches → Invalidate and Restart. |
| Using Supabase's transaction pooler (port 6543) | Add `?prepareThreshold=0` to the end of `DATABASE_URL`. |

## Database tables used

| Data | Tables |
|---|---|
| Users | `users`, plus `admins` or `residents` to match the role |
| Campaigns | `campaigns` (the model's `title` is the `name` column) |
| Donations | `donations` plus `online_donations`, `check_donations` or `in_kind_donations` |
| Events | `events`, `event_registrations`, `districts` |
| Beneficiaries | `beneficiaries`, `beneficiary_needs`, `beneficiary_need_offers`, `community_programs`, `program_enrollments`, `resources_services`, `distributions`, `impact_assessments` |
| Lookups | `roles`, `donation_types` |

`database/schema.sql` is the source of truth for the database tables used by the implemented modules.

## API

| Controller | Method | Path | Access |
|---|---|---|---|
| AuthController | POST | `/api/auth/register`, `/api/auth/login`, `/api/auth/logout` | Public |
| | GET | `/api/auth/me` | Public (204 if logged out) |
| DonationController | GET | `/api/campaigns`, `/api/campaigns/{id}` | Public |
| | POST | `/api/donations` (`type`: Online, Check, InKind) | Logged in |
| | GET | `/api/donations/history` | Logged in |
| UserPanelController | GET | `/api/user/donations` | Logged in |
| | GET | `/api/user/donations/{id}/receipt` | Owner or Admin |
| | GET | `/api/user/tax-statement?year={year}` | Logged in |
| | PUT | `/api/user/profile` | Logged in |
| AdminPanelController | GET | `/api/admin/statistics`, `/api/admin/users` | Admin |
| | POST/PUT/DELETE | `/api/admin/campaigns[/{id}]` | Admin |
| | DELETE | `/api/admin/donations/{id}` | Admin |
| | PUT | `/api/admin/users/{id}/role` | Admin (roles: Admin, Resident) |
| EventController | GET | `/api/events[/{id}]` | Public (published events only) |
| | GET | `/api/admin/events` | Admin |
| | GET | `/api/admin/districts` | Admin |
| | POST/PUT | `/api/admin/events[/{id}]` | Admin |
| | PUT | `/api/admin/events/{id}/status` | Admin (publish or cancel) |
| | POST | `/api/events/{id}/registrations` | Resident (paid tickets use simulated payment strategies) |
| | GET | `/api/events/{id}/ticket` | Resident (own registration) |
| | GET | `/api/events/{id}/certificate` | Resident with recorded attendance |
| | GET | `/api/admin/events/{id}/attendees` | Admin |
| | POST | `/api/admin/events/{id}/attendees/{registrationId}/attend` | Admin (mark attendee present) |
| BeneficiaryController | GET/POST | `/api/admin/beneficiaries` | Admin |
| | PUT | `/api/admin/beneficiaries/{id}/active` | Admin |
| | POST | `/api/admin/beneficiaries/{id}/needs` | Admin |
| | PUT | `/api/admin/beneficiaries/needs/{id}` | Admin (set `OPEN` or `MET`) |
| | POST | `/api/admin/beneficiaries/programs` | Admin (programs are always active) |
| | DELETE | `/api/admin/beneficiaries/programs/{id}` | Admin (also deletes enrollments and related history) |
| | POST/PUT | `/api/admin/beneficiaries/programs/{id}/enrollments`, `/api/admin/beneficiaries/enrollments/{id}/status` | Admin |
| | POST | `/api/admin/beneficiaries/resources-services`, `/api/admin/beneficiaries/enrollments/{id}/distributions`, `/api/admin/beneficiaries/enrollments/{id}/assessments` | Admin |
| BeneficiaryNeedController | GET | `/api/beneficiary-needs` | Public (open needs only) |
| | POST | `/api/beneficiary-needs/{id}/offers` | Resident (one offer per need; admin confirms fulfillment) |

## Document generation

Printable plain-text documents share `DocumentGenerator.generate(Map<String, Object>)`, which concatenates each document's header, body, and footer. Receipt, tax, ticket, and attendance-certificate generators each fetch their required data from the map. Certificates are available to residents after an admin records their attendance.
