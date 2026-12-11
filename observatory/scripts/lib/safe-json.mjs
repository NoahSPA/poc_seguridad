export function stringifyForScript(value) {
  return JSON.stringify(value)
    .replace(/</g, "\\u003c")
    .replace(/\u2028/g, "\\u2028")
    .replace(/\u2029/g, "\\u2029");
}

const SECRET_PATTERNS = [
  { id: "private-key", re: /-----BEGIN [A-Z ]*PRIVATE KEY-----/ },
  { id: "jwt", re: /eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}/ },
  { id: "password-assignment", re: /(password|passwd|secret)\s*[:=]\s*['"][^'"]{6,}['"]/i },
  { id: "connection-string", re: /jdbc:[a-z0-9]+:[^:\s]+:[^@\s]+@/i }
];

export function findSecretIndicators(text) {
  const hits = [];
  for (const pattern of SECRET_PATTERNS) {
    if (pattern.re.test(text)) hits.push(pattern.id);
  }
  return hits;
}
