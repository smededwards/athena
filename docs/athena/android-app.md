# Athena Android App

The Android app source lives in `apps/athena-android`, migrated from the local Lucian project. Its application ID remains `io.cerebrum.lucian` so an update preserves the installed app's private data, saved GitHub token, selected vault folder, permissions and WorkManager state. The launcher and in-app title are Athena, with the same italic lowercase Greek alpha mark. The navy and blue color scheme is unchanged.

## Local Build Setup

Install a JDK 17 and Android SDK. Copy the local Android configuration from the previous project or create `apps/athena-android/local.properties` with `sdk.dir`, `lucian.sync.endpoint`, and `lucian.sync.token`. Keep this file out of Git; it contains the endpoint credential. Build with:

```sh
cd apps/athena-android
./gradlew assembleDebug
```

Install or update a connected debug device with:

```sh
./gradlew installDebug
```

The phone check reads the complete available call and SMS history. Sync reads the last seven days, extending back to the last successful sync with a one-day overlap after an outage. Contacts and Health Connect data require their corresponding permissions. A call-log provider failure now fails the sync instead of being treated as an empty call log. Health Connect reads all pages for each configured type across the rolling seven-day window: steps, heart-rate samples, sleep-session duration, and weight. Sleep sessions are clipped to the capture window before duration totals are calculated. Manual and daily syncs send the configured endpoint payload. A missing Health Connect permission is reported by health type; phone communication data can still sync.

## Current Device Diagnostics

The phone's metadata-only `sync-errors.log` showed intermittent `UnknownHostException` for `script.google.com` and `SocketException` connection aborts. These point to device connectivity or DNS failures. WorkManager retries background syncs. The app's four per-data Health Connect grants were present, but its manifest did not declare `READ_HEALTH_DATA_IN_BACKGROUND`, which daily WorkManager reads require. There was no app crash in the filtered Android runtime logs.

The Android app now checks the background-read feature and permission separately, requests it through Health Connect, and reports a clear partial-sync reason if it is not granted. Manual health checks stay available with the existing foreground data permissions. A successful sync with zero newly added health rows now says the health check completed and no new row was reported, rather than suggesting that a health row was added.

The Communications Log is linked from the Corvus protocol record in Cerebrum and stored in its Drive folder. Its Calls and SMS headers align with the app's payload fields. The app uses the configured Apps Script endpoint; the exact destination mapping is maintained by that script, not embedded as the spreadsheet ID in the Android app. Moving and renaming the same spreadsheet does not change its file ID or require an Android app update.

## Health screen

Open **Health** to check daily Health Connect summaries, record or edit a mood
check-in, log a medicine or supplement, and record heart symptoms. Grant the
existing Health Connect permissions in **Settings** first. Exercise access is
optional and can be requested from Health. A check-in can be skipped or saved
with missing ratings. A dose is only marked taken when explicitly selected.
Google Tasks completion does not establish ingestion.

Daily summaries use local calendar boundaries and retain the time zone, source
candidates, weight measurement time and sleep overlap flag. Sleep duration is
the union of session intervals clipped to each day. Steps use Health Connect's
aggregate to respect source priority. The current day is a partial window.
Heart rate is the sample average and is not resting heart rate. Session
lookback is one day before the first requested date.

### Connector compatibility

The existing weekly payload remains unchanged until the configured endpoint
advertises `"health-v2"` in its `capabilities` response array. On a subsequent
sync the app includes `healthV2` with `schemaVersion: 2`, `daily` summaries and
pending `entries`. The connector must upsert device summaries by `id`, and
manual entries by `id`, respecting `revision` and preserving manual sheet
corrections. It must return `acceptedHealthRecords` as an array of objects
containing the exact `id` and `revision` of each durably accepted manual
entry. Retries use the same IDs and revisions. An edit made while a sync is
in flight remains pending. The app retains local entries after acknowledgement.

The connector and workbook mapping must be deployed and verified before
advertising this capability. Until then, new manual entries remain on the
phone and daily summaries are available in the Health screen. No live sheet
ranges are changed by the app update alone. Keep historical imports and
Google Tasks reconciliation separate from device capture.

Medication checkboxes include a `slot` such as `morning`, `evening`, or
`daily`. Unchecking revises the same entry to `status: "retracted"`.
The connector must apply that revision as a retraction before acknowledging it.
Supplement checkboxes record an explicit confirmation without implying a schedule.

Mood check-ins send `ratingScale: "positive-v1"`. Ratings run from 1
(difficult) to 5 (easy), with unanswered values omitted. Older entries without
this marker retain their original scale. Editing one converts the former
negative-direction ratings for starting tasks, distractibility and overwhelm.
Existing notes are retained when editing an older check-in.

## Habits, widget and reminders

Open Health to record daily habits and weekly strength training. Habit changes are saved
only when you tap Save Habits. Weekly entries use the Monday of the current week.

Use Add Home Screen Widget to pin Athena Check-Ins. Next cycles through mood,
medication, habits and heart symptoms. Open launches the selected screen.

Medication Reminders lets you edit names, times and enabled status on the phone.
Enable Notifications requests notification permission and, where needed, exact alarm
access. Without exact alarm access Android can delay reminders. Alarms are rescheduled
after reboot and clock or time zone changes. A reminder never marks a dose as taken.

Mood and habit records sync after the connector advertises mood-habits-v1. See the
Lucian Health V2 README for deployment steps. Existing check-in records remain available
on the phone and in the historical sheet.

## Gentle Follow-Ups

Open **Health → Gentle Follow-Ups** for the latest private suggestion and its
sheet link. **Send Test Notification** posts a generic notification immediately.
It does not read the sheet, contact anyone or change a check-in.

WorkManager requests a check around 10am local time. Philotes runs on alternate
calendar days starting 27 December 2026. Android may delay background work.
Clock and time-zone changes and reboot reschedule the work. A failed source
read produces no suggestion. Follow-up notifications can contain the suggested name. Android controls what appears on the lock screen and mirrored watches.
The app retains the last suggested name privately to avoid repeating it when
alternatives exist. Unknown contact dates carry no overdue claim.

The connector must explicitly advertise `followups-v1` in the existing sync
response before the app requests follow-ups. See
[connector setup](../../integrations/lucian-health/README.md). Until enabled,
no sheet reminders are sent. Corvus is currently unavailable because the phone
has no authorised source that confirms which messages need a reply. Phone
call/SMS capture and unread Gmail status cannot establish that. Consequently
Philotes cannot exclude people with outstanding replies unless that source is
provided. No message or sheet is changed.

### Pixel and watch check

1. Open **Health → Gentle Follow-Ups → Send Test Notification** and allow
   notifications if prompted.
2. Confirm the notification contains only generic text. Tap it and confirm it
   opens Gentle Follow-Ups.
3. In Android settings, open **Apps → Athena → Notifications → Gentle follow-ups**.
   Check that the channel is enabled and its vibration and lock-screen settings
   match your preferences.
4. In the watch companion app, enable Athena notification mirroring and check
   the watch's notification and vibration settings. Send another test with the
   phone locked if your watch only mirrors while it is locked.
5. Once the connector is enabled, confirm the next eligible 10am check opens
   the source sheet from the app. Background delivery can be delayed by battery
   restrictions.
