const requestEvent = "cl.unijud.OpenBaoRequest";
const documentEvent = "cl.unijud.TransitOperation";
const operations = new Map([
  [requestEvent, new Set(["KEYS", "DATAKEY", "DECRYPT", "REWRAP", "HEALTH"])],
  [documentEvent, new Set(["READ", "WRITE", "REWRAP"])]
]);
const results = new Set([
  "OK", "BACKOFF", "SATURATED", "IDENTITY", "IDENTITY_OR_POLICY", "SEALED", "SERVER_UNAVAILABLE",
  "KEY_POLICY", "INCOMPATIBLE_RESPONSE", "TIMEOUT", "INTERRUPTED", "TLS", "NETWORK",
  "CONFIRMED", "ALREADY_APPLIED", "NOT_FOUND", "CONFLICT", "ACTIVATION_DENIED", "FAILED"
]);

export const transitJfrEvents = [...operations.keys()].join(",");

function durationMs(value) {
  const parts = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+(?:\.\d+)?)S)?$/.exec(value);
  if (!parts) return null;
  const [, hours = 0, minutes = 0, seconds = 0] = parts;
  const milliseconds = (hours * 3600 + minutes * 60 + Number(seconds)) * 1000;
  return Number.isFinite(milliseconds) ? milliseconds : null;
}

function percentile(values, fraction) {
  if (!values.length) return null;
  return Number(values[Math.ceil(values.length * fraction) - 1].toFixed(3));
}

function version(value) {
  return Number.isInteger(value) && value > 0 && value <= 2_147_483_647 ? value : null;
}

export function summarizeTransit(recording) {
  const groups = new Map();
  const eventTimes = [];
  let lastHealth = null;
  let lastRequest = null;
  let lastObserved = null;
  let lastApproved = null;
  for (const event of recording?.recording?.events ?? []) {
    const kind = event.type;
    const fields = event.values;
    if (!fields || !operations.get(kind)?.has(fields.operation)) continue;
    const time = Date.parse(fields.startTime);
    const duration = durationMs(fields.duration);
    if (!Number.isFinite(time) || duration === null) continue;
    const result = results.has(fields.result) ? fields.result : "UNKNOWN";
    const domain = kind === requestEvent ? "OpenBao" : "Documento";
    const operation = fields.operation;
    const key = `${domain}/${operation}`;
    if (!groups.has(key)) groups.set(key, { domain, operation, durations: [], counts: {} });
    const group = groups.get(key);
    group.durations.push(duration);
    group.counts[result] = (group.counts[result] ?? 0) + 1;
    eventTimes.push(time);
    if (kind === requestEvent) {
      if (!lastRequest || time >= lastRequest.time) lastRequest = { time, backoff: fields.backoff === true };
      if (operation === "HEALTH" && (!lastHealth || time >= lastHealth.time)) lastHealth = { time, result };
      if (operation === "KEYS" && result === "OK" && version(fields.observedVersion) &&
          (!lastObserved || time >= lastObserved.time)) {
        lastObserved = { time, version: fields.observedVersion };
      }
    } else if (version(fields.approvedVersion) && (!lastApproved || time >= lastApproved.time)) {
      lastApproved = { time, version: fields.approvedVersion };
    }
  }
  if (!eventTimes.length) throw new Error("La grabación carece de eventos Transit compatibles.");
  eventTimes.sort((a, b) => a - b);
  return {
    fromUtc: new Date(eventTimes[0]).toISOString(),
    toUtc: new Date(eventTimes.at(-1)).toISOString(),
    health: lastHealth?.result ?? null,
    backoff: lastRequest?.backoff ?? null,
    observedVersion: lastObserved?.version ?? null,
    approvedVersion: lastApproved?.version ?? null,
    operations: [...groups.values()].map(({ domain, operation, durations, counts }) => {
      durations.sort((a, b) => a - b);
      return { domain, operation, count: durations.length, p50Ms: percentile(durations, 0.5),
        p95Ms: percentile(durations, 0.95), results: counts };
    })
  };
}
