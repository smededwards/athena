# Lucian Health V2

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
