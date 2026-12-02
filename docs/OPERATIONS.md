# UniSwap operations

## MySQL

For a new local MySQL database, load `database/schema.sql` with an account authorized to create the schema. For an existing installation, review and apply only the missing numbered migrations. The latest migration, `database/006_uniswap_admin.sql`, adds reports and platform settings. The MySQL profile validates the schema on startup.

Export `SPRING_PROFILES_ACTIVE=mysql` and set `DB_URL`, `DB_USER`, and `DB_PASSWORD` in your shell or hosting provider. Use a separate schema for automated tests.

## SMTP and the Super Admin

Real student registration requires an authenticated SMTP sender that supports STARTTLS. Set `SMTP_USERNAME` and `SMTP_PASSWORD` through your local environment or hosting secrets manager. The port and host default to Gmail's STARTTLS endpoint. Listing confirmation emails are independently opt-in through `EMAIL_NOTIFICATIONS_ENABLED`. The local macOS mail helper is available as `scripts/start-local-mail.sh`.

To provision the owner in a normal installation, first register and verify the account. Set `UNISWAP_SUPER_ADMIN_EMAIL` and `UNISWAP_SUPER_ADMIN_PASSWORD` for one startup against that database. Sign in and open `/admin`, then remove both bootstrap variables and restart. The demo profile disables owner bootstrap and denies administrative routes and data-changing requests.

## Public portfolio demo

Deploy the root Dockerfile with the checked-in Render Blueprint. The demo uses its own in-memory H2 database, with fictional University marketplace records and a non-admin Student. Use only the public demo password in the `UNISWAP_DEMO_PASSWORD` deployment variable. No real enrollment records, credentials, SMTP settings, or persistent volumes belong in the preview. New registrations and write operations are available in a normal installation. Render’s free service sleeps after inactivity. The first page can take a few minutes to load while the application starts.

After any deployment, verify the HTTPS homepage and demo sign-in. If you configure SMTP for a normal installation, verify delivery to an inbox as well.
