# Lucian Health V2

Add HealthV2.gs to the existing Lucian Connector Apps Script project. The project
must define HEALTH_SPREADSHEET_ID. Inside the authenticated, locked doPost handler,
before returning the result, add

```javascript
result.acceptedHealthRecords = syncHealthV2_(body.healthV2);
result.capabilities = ['health-v2'];
```

Deploy a new version of the existing web app deployment. Keep its URL and access
settings unchanged. An empty authenticated request should return health-v2.

The connector creates Athena Daily, ADHD Check-In, Dose Log and Heart Symptoms
tabs when records of those types arrive. Existing tracker tabs are untouched.
Record IDs and revisions make retries idempotent. Changed sheet rows are preserved
on conflict and the corresponding phone revision remains pending for review.

Run the synthetic checks with `node integrations/lucian-health/HealthV2.test.cjs`.
