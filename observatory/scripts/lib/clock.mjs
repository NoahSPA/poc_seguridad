const OFFSET_MS = -3 * 60 * 60 * 1000;
const INSTANT = /^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d+)?(Z|[+-]\d{2}:\d{2})$/;

function pad(value) {
  return String(value).padStart(2, "0");
}

export function formatUtcMinus3(input) {
  const date = input instanceof Date ? input : new Date(input);
  if (Number.isNaN(date.getTime())) throw new Error("Instante no válido.");
  const shifted = new Date(date.getTime() + OFFSET_MS);
  return `${shifted.getUTCFullYear()}-${pad(shifted.getUTCMonth() + 1)}-${pad(shifted.getUTCDate())}T${pad(shifted.getUTCHours())}:${pad(shifted.getUTCMinutes())}:${pad(shifted.getUTCSeconds())}-03:00`;
}

export function fileStamp(input) {
  const formatted = formatUtcMinus3(input);
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})-03:00$/.exec(formatted);
  if (!match) throw new Error("Sello horario no válido.");
  return `${match[1]}${match[2]}${match[3]}T${match[4]}${match[5]}${match[6]}-0300`;
}

export function replaceInstants(text) {
  return text.replace(/\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})/g, (token) => {
    if (!INSTANT.test(token)) return token;
    return formatUtcMinus3(token);
  });
}
