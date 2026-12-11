import assert from "node:assert/strict";
import { parseSurefireXml, secIdFromMethod } from "../scripts/lib/surefire.mjs";

const xml = `<?xml version="1.0"?>
<testsuite name="Demo" tests="3" failures="1" errors="0" skipped="1" time="1.2">
  <properties>
    <property name="password" value="no-copiar-este-valor"/>
  </properties>
  <testcase name="sec001Ok" classname="cl.Demo" time="0.1"/>
  <testcase name="sec002Bad" classname="cl.Demo" time="0.2">
    <failure message="fallo" type="java.lang.AssertionError"><![CDATA[<testcase name="sec999Injected" classname="evil"/>]]></failure>
  </testcase>
  <testcase name="benchmark" classname="cl.Demo" time="0">
    <skipped message="condicion"/>
  </testcase>
  <system-out><![CDATA[require("child_process") <testcase name="sec998Injected" classname="evil" time="1"/>]]></system-out>
</testsuite>`;

const parsed = parseSurefireXml(xml);
assert.equal(parsed.suites.length, 1);
assert.equal(parsed.suites[0].tests, 3);
assert.equal(parsed.suites[0].failures, 1);
assert.equal(parsed.suites[0].skipped, 1);
assert.deepEqual(parsed.cases.map((item) => [item.name, item.status]), [
  ["sec001Ok", "passed"],
  ["sec002Bad", "failed"],
  ["benchmark", "skipped"]
]);
assert.equal(parsed.cases[1].detail, "fallo");
assert.equal(parsed.cases[2].detail, "condicion");
assert.equal(JSON.stringify(parsed).includes("no-copiar-este-valor"), false);
assert.equal(JSON.stringify(parsed).includes("sec999Injected"), false);
assert.equal(JSON.stringify(parsed).includes("child_process"), false);
assert.equal(secIdFromMethod("sec010ConcurrentRevocations"), "SEC-010");
assert.equal(secIdFromMethod("sec035Withholds"), "SEC-035");
assert.equal(secIdFromMethod("rotationPersists"), null);
assert.equal(secIdFromMethod("sec12short"), null);
