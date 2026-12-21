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

The app reads the complete available call log (including incoming and outgoing calls), SMS, contacts, and Health Connect data only after the corresponding phone permissions are granted. A call-log provider failure now fails the sync instead of being treated as an empty call log. Health Connect reads all pages for each configured type across the rolling seven-day window: steps, heart-rate samples, sleep-session duration, and weight. Sleep sessions are clipped to the capture window before duration totals are calculated. Manual and daily syncs send the configured endpoint payload. A missing Health Connect permission is reported by health type; phone communication data can still sync.

## Current Device Diagnostics

The phone's metadata-only `sync-errors.log` showed intermittent `UnknownHostException` for `script.google.com` and `SocketException` connection aborts. These point to device connectivity or DNS failures. WorkManager retries background syncs. The app's four per-data Health Connect grants were present, but its manifest did not declare `READ_HEALTH_DATA_IN_BACKGROUND`, which daily WorkManager reads require. There was no app crash in the filtered Android runtime logs.

The Android app now checks the background-read feature and permission separately, requests it through Health Connect, and reports a clear partial-sync reason if it is not granted. Manual health checks stay available with the existing foreground data permissions. A successful sync with zero newly added health rows now says the health check completed and no new row was reported, rather than suggesting that a health row was added.

The Perseus Communications Log is linked from the Perseus Area record in Cerebrum. Its Calls and SMS headers align with the app's payload fields. The app uses the configured Apps Script endpoint; the exact destination mapping is maintained by that script, not embedded as the spreadsheet ID in the Android app.
