// Called under the connector's existing script lock, after token validation.
function syncHealthV2_(payload) {
  if (payload == null) return [];
  if (payload.schemaVersion !== 2 || !Array.isArray(payload.daily) || !Array.isArray(payload.entries) ||
      payload.daily.length > 14 || payload.entries.length > 100) throw new Error('Invalid health payload');

  const accepted = [];
  const book = SpreadsheetApp.openById(HEALTH_SPREADSHEET_ID);
  const groups = [
    { name: 'Athena Daily', rows: payload.daily, fields: [
      ['Date', 'date'], ['Zone', 'zone'], ['Period Start', 'periodStart'], ['Period End', 'periodEnd'],
      ['Steps', 'steps'], ['Sleep Seconds', 'sleepSeconds'], ['Sleep Overlap', 'sleepOverlap'],
      ['Heart Rate Samples', 'heartRateSamples'], ['Average Heart Rate (bpm)', 'averageHeartRateBpm'],
      ['Weight (kg)', 'weightKg'], ['Weight Measured At', 'weightMeasuredAt'],
      ['Exercise Seconds', 'exerciseSeconds'], ['Exercise Types', 'exerciseTypes'],
      ['Sources', 'sourceCandidates'], ['Warnings', 'warnings']] },
    { name: 'ADHD Check-In', rows: payload.entries.filter(x => x && x.kind === 'checkin'), fields: [
      ['Date', 'date'], ['Zone', 'zone'], ['Status', 'status'], ['Scale', 'ratingScale'],
      ['Focus', 'focus'], ['Starting Tasks', 'starting'], ['Staying on Task', 'distractibility'],
      ['Managing Energy', 'energy'], ['Managing Overwhelm', 'overwhelm']] },
    { name: 'Mood Check-In', rows: payload.entries.filter(x => x && x.kind === 'mood'), fields: [
      ['Date', 'date'], ['Zone', 'zone'], ['Status', 'status'], ['Scale', 'ratingScale'],
      ['Mood', 'mood'], ['Focus', 'focus'], ['Starting Tasks', 'starting'],
      ['Staying on Task', 'distractibility'], ['Managing Energy', 'energy'], ['Managing Overwhelm', 'overwhelm']] },
    { name: 'Habit Log', rows: payload.entries.filter(x => x && x.kind === 'habit'), fields: [
      ['Date', 'date'], ['Zone', 'zone'], ['Habit', 'habit'], ['Category', 'category'],
      ['Frequency', 'frequency'], ['Status', 'status']] },
    { name: 'Dose Log', rows: payload.entries.filter(x => x && x.kind === 'dose'), fields: [
      ['Date', 'date'], ['Zone', 'zone'], ['Category', 'category'], ['Item', 'item'],
      ['Dose', 'dose'], ['Unit', 'unit'], ['Slot', 'slot'], ['Status', 'status'],
      ['Actual Time', 'actualTime'], ['Reference ID', 'referenceId']] },
    { name: 'Heart Symptoms', rows: payload.entries.filter(x => x && x.kind === 'heart'), fields: [
      ['Date', 'date'], ['Zone', 'zone'], ['Time', 'time'], ['Symptoms', 'item'],
      ['Duration', 'duration'], ['Pulse', 'pulse'], ['ECG', 'ecg'], ['Follow-Up', 'followUp'], ['Notes', 'note']] }
  ];

  groups.forEach(group => {
    if (!group.rows.length) return;
    const headers = ['Record ID', 'Revision', 'Updated At'].concat(group.fields.map(f => f[0]), ['Row Hash']);
    const sheet = book.getSheetByName(group.name) || book.insertSheet(group.name);
    if (sheet.getLastRow() === 0) {
      sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
      sheet.setFrozenRows(1);
    } else if (JSON.stringify(sheet.getRange(1, 1, 1, headers.length).getValues()[0]) !== JSON.stringify(headers)) {
      throw new Error('Unexpected headers in ' + group.name);
    }
    const existing = sheet.getLastRow() > 1
      ? sheet.getRange(2, 1, sheet.getLastRow() - 1, headers.length).getValues() : [];
    const index = new Map(existing.map((row, i) => [String(row[0]), i + 2]));
    group.rows.forEach(record => {
      if (!record || typeof record.id !== 'string' || !record.id || record.id.length > 200 ||
          !/^\d{4}-\d{2}-\d{2}$/.test(record.date || '')) return;
      const daily = group.name === 'Athena Daily';
      if (daily ? record.kind !== 'dailyHealth' || typeof record.capturedAt !== 'string'
                : typeof record.revision !== 'string' || !record.revision || typeof record.updatedAt !== 'string') return;
      if (group.name === 'ADHD Check-In' && ['focus', 'starting', 'distractibility', 'energy', 'overwhelm']
          .some(k => record[k] != null && (!Number.isInteger(record[k]) || record[k] < 1 || record[k] > 5))) return;
      if (group.name === 'Mood Check-In' && (record.ratingScale !== 'positive-v1' ||
          !['recorded', 'skipped'].includes(record.status) ||
          ['mood', 'focus', 'starting', 'distractibility', 'energy', 'overwhelm']
            .some(k => record[k] != null && (!Number.isInteger(record[k]) || record[k] < 1 || record[k] > 5)))) return;
      if (group.name === 'Habit Log' && (typeof record.habit !== 'string' || !record.habit.trim() ||
          !['daily', 'weekly'].includes(record.frequency) || !['complete', 'incomplete'].includes(record.status))) return;
      if (group.name === 'Dose Log' && (!['medicine', 'supplement'].includes(record.category) ||
          !['taken', 'skipped', 'unknown', 'retracted'].includes(record.status))) return;
      const revision = daily ? record.capturedAt : record.revision;
      const updated = daily ? record.capturedAt : record.updatedAt;
      const position = index.get(record.id);
      if (position) {
        const old = existing[position - 2];
        if (old[1] === revision) {
          if (!daily) accepted.push({ id: record.id, revision: revision });
          return;
        }
        // Leave manually edited rows and newer revisions untouched.
        if (old[old.length - 1] !== healthRowHash_(old.slice(0, -1)) || String(old[2]) > updated) return;
      }
      const values = [record.id, revision, updated].concat(group.fields.map(f => healthCell_(record[f[1]])));
      values.push(healthRowHash_(values));
      const rowNumber = position || sheet.getLastRow() + 1;
      sheet.getRange(rowNumber, 1, 1, values.length).setValues([values]);
      if (position) existing[position - 2] = values;
      else { index.set(record.id, rowNumber); existing.push(values); }
      if (!daily) accepted.push({ id: record.id, revision: revision });
    });
  });
  SpreadsheetApp.flush();
  return accepted;
}

function healthCell_(value) {
  if (value == null) return '';
  if (typeof value === 'object') return JSON.stringify(value);
  // Prevent user-supplied text from becoming a spreadsheet formula.
  if (typeof value === 'string' && /^[=+@-]/.test(value)) return "'" + value;
  return value;
}

function healthRowHash_(row) {
  const normalized = row.slice();
  const zone = SpreadsheetApp.openById(HEALTH_SPREADSHEET_ID).getSpreadsheetTimeZone();
  if (normalized[3] instanceof Date) normalized[3] = Utilities.formatDate(normalized[3], zone, 'yyyy-MM-dd');
  if (['medicine', 'supplement'].includes(normalized[5])) {
    if (typeof normalized[7] === 'number') normalized[7] = String(normalized[7]);
    if (normalized[11] instanceof Date) {
      const time = Utilities.formatDate(normalized[11], zone, 'HH:mm:ss');
      normalized[11] = time.endsWith(':00') ? time.slice(0, 5) : time;
    }
  }
  return Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, JSON.stringify(normalized))
    .map(b => ('0' + (b & 255).toString(16)).slice(-2)).join('');
}

// Advertise this only after deploying this version of the connector.
function healthCapabilities_() { return ['health-v2', 'mood-habits-v1']; }
