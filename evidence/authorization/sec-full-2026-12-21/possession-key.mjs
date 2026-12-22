import { generateKeyPairSync, sign } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';

const pair = generateKeyPairSync('ed25519');
const spki = pair.publicKey.export({ type: 'spki', format: 'der' }).toString('base64');
writeFileSync(process.argv[2], spki, { mode: 0o600 });
writeFileSync(process.argv[3], pair.privateKey.export({ type: 'pkcs8', format: 'pem' }), { mode: 0o600 });
process.stdout.write(String(spki.length));
