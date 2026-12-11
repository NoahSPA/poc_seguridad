import assert from "node:assert/strict";
import { fileStamp, formatUtcMinus3, replaceInstants } from "../scripts/lib/clock.mjs";

assert.equal(formatUtcMinus3("2026-12-11T00:58:14Z"), "2026-12-10T21:58:14-03:00");
assert.equal(formatUtcMinus3("2026-12-11T00:58:14.919Z"), "2026-12-10T21:58:14-03:00");
assert.equal(formatUtcMinus3("2026-12-10T21:58:14-03:00"), "2026-12-10T21:58:14-03:00");
assert.equal(formatUtcMinus3("2026-06-10T03:00:00Z"), "2026-06-10T00:00:00-03:00");
assert.equal(fileStamp("2026-12-11T01:00:25Z"), "20261210T220025-0300");
assert.equal(
  replaceInstants("Maven terminó el 2026-12-11T00:58:14Z."),
  "Maven terminó el 2026-12-10T21:58:14-03:00."
);
