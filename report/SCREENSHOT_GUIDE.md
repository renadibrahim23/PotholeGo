# Visual capture guide

Capture each requested view from the application and save the image with the exact filename under `report/images/screenshots/`. Use synthetic or demonstration records. Do not expose passwords, private identities, beneficiary details, payment credentials, or real transaction data. Never make a real payment.

Use clear, readable browser captures that show enough interface context to identify the feature. Capture the actual application interface; do not substitute a mockup.

## Public and resident experiences

1. `landing-campaigns.png` — public landing page, navigation, and featured campaign summary.
2. `login-session.png` — login form or an authenticated header with role-aware navigation; never show a password.
3. `donation-flow.png` — online, check, and in-kind contribution options, plus a receipt using synthetic demonstration data.
4. `resident-panel.png` — resident account with donation history, receipts, yearly tax summary, and profile actions.
5. `report-submission.png` — civic report form with issue type, district, severity, map/address selection, and optional photo controls.
6. `resident-report-list.png` — resident report list or detail showing status and available actions.
7. `public-events.png` — published event details and registration options; do not process a real payment.
8. `beneficiary-needs.png` — open community needs and the resident offer-help action.

## Administrator and volunteer experiences

9. `admin-overview.png` — administrator overview with summary cards and service navigation.
10. `admin-management.png` — a representative administration screen and management table.
11. `admin-reports.png` — report detail, status controls, volunteer assignment, and duplicate review.
12. `volunteer-dashboard.png` — volunteer profile and skills, assigned work, logged hours, and certificate action.
13. `admin-volunteers.png` — task assignment or skill matching with demonstration data.
14. `event-attendance.png` — event attendee list and check-in controls with demonstration registrations.
15. `beneficiary-admin.png` — beneficiary program enrollment, distribution, or impact assessment with synthetic records.
16. `admin-payments-notifications.png` — payment/refund or notification administration with safe demonstration data.

After adding the captures, rebuild the report PDF with `latexmk -pdf -interaction=nonstopmode main.tex` from the `report/` directory.
