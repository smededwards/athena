# Artemis CLI

The Artemis CLI is implemented in Athena. The Google Sheet is the operational index for listings and source checks; human-readable decisions and application plans stay in the live Cerebrum `Projects/Artemis/` folder.

## One-time setup

1. In Google Cloud, enable the Google Sheets API and create an OAuth client ID of type **Desktop app**. Download its JSON to a private location outside the repositories, for example `~/.config/athena/artemis/client_secret.json`.
2. Configure the CLI with the spreadsheet ID from the Artemis Job Search URL:

   ```sh
   artemis configure \
     --spreadsheet-id <spreadsheet-id> \
     --oauth-client ~/.config/athena/artemis/client_secret.json
   artemis auth
   artemis doctor
   ```

The CLI requests the Google Sheets scope only. Google grants this scope across the account's spreadsheets; the CLI reads and writes only the configured Artemis workbook. The OAuth client JSON remains at its original path; the refresh token is stored with owner-only permissions under `~/.config/athena/artemis/token.json`. Neither file belongs in Athena or Cerebrum. The one-time authorization opens Google's sign-in and consent page in a browser.

## Workflow

- `artemis job add <url>` captures a listing, rejects exact duplicate URLs, then opens an interactive Codex session with the Artemis and job-application planning skills.
- `artemis job add <url> --capture-only` records a URL without starting research. Resume later with `artemis job plan <job-id>`.
- `artemis job update <job-id> --set field=value` updates verified fields in the Job Listings tab. Supported fields are `company`, `role`, `employment_type`, `listing_status`, `verification`, `last_verified`, `closing_date`, `location`, `work_pattern`, `discovery_source`, `application_url`, `salary`, `terms_to_verify`, `fit`, `decision`, `next_action`, `artemis_record`, and `career_ops_report`.
- `artemis companies list` and `artemis boards list` show the reference lists. Their `check` subcommands launch an interactive bounded review; `checked` records an already completed, dated check.

The default URL workflow uses Career Ops read-only triage and its compact profile brief. It does not create Career Ops reports, PDFs, or a second tracker; use a named Career Ops mode when those artifacts are wanted.

Job-page content is stored as plain values and treated as untrusted data. Capture does not establish that a listing is live or suitable. The CLI and skills never submit applications or send outreach.
