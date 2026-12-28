# Lucian Health V2

## Phone capture identifiers

Routine phone sync now reads seven days of calls and texts, or extends the
window to the last successful sync after an outage. The app keeps using the
legacy record IDs until the connector advertises `capture-ids-v1`.

Before advertising that capability, update the deployed connector to accept
the new device-scoped provider IDs and reconcile existing rows with their
legacy IDs. Verify a repeated sync creates no duplicates. The connector
implementation lives outside this repository.

Add HealthV2.gs to the existing Lucian Connector Apps Script project. The project
must define HEALTH_SPREADSHEET_ID. Inside the authenticated, locked doPost handler,
before returning the result, add

```javascript
result.acceptedHealthRecords = syncHealthV2_(body.healthV2);
result.capabilities = healthCapabilities_();
```

Deploy a new version of the existing web app deployment. Keep its URL and access
settings unchanged. An empty authenticated request should return health-v2.

The connector creates Athena Daily, ADHD Check-In, Dose Log and Heart Symptoms
tabs when records of those types arrive. Existing tracker tabs are untouched.
Record IDs and revisions make retries idempotent. Changed sheet rows are preserved
on conflict and the corresponding phone revision remains pending for review.

Run the synthetic checks with `node integrations/lucian-health/HealthV2.test.cjs`.

Mood Check-In and Habit Log are created for the new record types. Keep the existing ADHD Check-In tab for historical records. Deploy the updated script and advertise mood-habits-v1 through healthCapabilities_() before the app sends the new records. Until then, the app retains them locally.

## Read-only follow-ups

`FollowUps.gs` is an optional addition to the existing authenticated connector.
It reads the user-maintained Philotes sheet and never writes to it. It has not
been deployed. The connector's `doPost` is maintained in the deployed Apps Script
project, outside this repository.

1. In the existing project, set the script property `PHILOTES_SHEET_ID` to the
   exact sheet ID from the live Philotes Check-ins directory note. Confirm the
   executing account already has read access. Do not put IDs or tokens in Git.
2. Add `FollowUps.gs` to that project. After the existing token validation and
   before any normal sync writes, route a POST body with
   `operation: "followupsV1"` to `readFollowUpsV1_()` and return its JSON.
   Reject failures without returning source data or credentials. Keep the
   existing authentication and all other sync paths unchanged.
3. After verifying the read-only route, advertise `followups-v1` in the normal
   sync response's `capabilities` array. Run a normal app sync to discover it.
   Review any Google permission prompts before authorising the deployment.
4. Verify the sheet's header names and the app's source link. The adapter maps
   headers and uses a nonblank Alias in preference to Name. It refuses oversized or malformed
   sheets and does not infer contact from missing dates.

Corvus needs an authorised, source-backed classification of genuine reply
needs and a stable source revision. No such source is configured for the
phone. Do not enable Gmail permissions or infer reply needs from unread status
without an explicit decision. The existing desktop Google integration does
not grant the Android app Gmail access.
