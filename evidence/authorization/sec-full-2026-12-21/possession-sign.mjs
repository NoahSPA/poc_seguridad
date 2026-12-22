import { createPrivateKey, sign } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';

const key = createPrivateKey(readFileSync(process.argv[2]));
const proof = sign(null, Buffer.from(readFileSync(process.argv[3], 'utf8'), 'utf8'), key).toString('base64url');
writeFileSync(process.argv[4], proof);
process.stdout.write(String(proof.length));
