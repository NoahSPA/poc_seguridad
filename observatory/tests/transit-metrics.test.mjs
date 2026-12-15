import assert from "node:assert/strict";
import { test } from "node:test";
import { summarizeTransit } from "../scripts/lib/transit-metrics.mjs";

test("Transit export keeps aggregates and excludes fields outside the safe catalog", () => {
  const at = "2026-12-15T00:00:00Z";
  const summary = summarizeTransit({ recording: { events: [
    { type: "cl.unijud.OpenBaoRequest", values: {
      startTime: at, duration: "PT0.012S", operation: "KEYS", result: "OK", observedVersion: 2, message: "fixture-private"
    } },
    { type: "cl.unijud.OpenBaoRequest", values: {
      startTime: at, duration: "PT0.024S", operation: "KEYS", result: "fixture-private"
    } },
    { type: "cl.unijud.OpenBaoRequest", values: {
      startTime: at, duration: "PT4S", operation: "HEALTH", result: "SEALED", backoff: true
    } },
    { type: "cl.unijud.TransitOperation", values: {
      startTime: at, duration: "PT1M1S", operation: "WRITE", result: "ACTIVATION_DENIED", approvedVersion: 1
    } },
    { type: "cl.unijud.TransitOperation", values: {
      startTime: at, duration: "PT1S", operation: "fixture-private", result: "OK"
    } }
  ] } });
  assert.equal(summary.health, "SEALED");
  assert.equal(summary.backoff, true);
  assert.equal(summary.approvedVersion, 1);
  assert.equal(summary.observedVersion, 2);
  assert.deepEqual(summary.operations[0], { domain: "OpenBao", operation: "KEYS", count: 2,
    p50Ms: 12, p95Ms: 24, results: { OK: 1, UNKNOWN: 1 } });
  assert.equal(summary.operations[2].p95Ms, 61_000);
  assert.doesNotMatch(JSON.stringify(summary), /fixture-private/);
});

test("an empty recording cannot be published as an operational result", () => {
  assert.throws(() => summarizeTransit({ recording: { events: [] } }), /carece de eventos/);
});
