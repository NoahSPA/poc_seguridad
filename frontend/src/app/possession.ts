const ED25519 = { name: 'Ed25519' };

export async function importEd25519(material: string): Promise<CryptoKey> {
  return importBuffer(decodeKey(material));
}

export async function importEd25519Bytes(bytes: Uint8Array): Promise<CryptoKey> {
  const copy = new ArrayBuffer(bytes.byteLength);
  new Uint8Array(copy).set(bytes);
  return importBuffer(copy);
}

export async function signUtf8(key: CryptoKey, message: string): Promise<string> {
  const signature = await crypto.subtle.sign(ED25519, key, new TextEncoder().encode(message));
  return base64Url(new Uint8Array(signature));
}

async function importBuffer(encoded: ArrayBuffer): Promise<CryptoKey> {
  try {
    return await crypto.subtle.importKey('pkcs8', encoded, ED25519, false, ['sign']);
  } catch (pkcs8Error) {
    if (encoded.byteLength !== 32) throw pkcs8Error;
    return crypto.subtle.importKey('raw', encoded, ED25519, false, ['sign']);
  }
}

function decodeKey(material: string): ArrayBuffer {
  const compact = material
    .replace(/-----BEGIN [A-Z0-9 ]+-----/g, '')
    .replace(/-----END [A-Z0-9 ]+-----/g, '')
    .replace(/\s+/g, '');
  if (!compact || compact.length > 4096) throw new Error('size');
  const binary = atob(compact);
  const bytes = new Uint8Array(binary.length);
  for (let index = 0; index < binary.length; index += 1) bytes[index] = binary.charCodeAt(index);
  return bytes.buffer;
}

function base64Url(bytes: Uint8Array): string {
  let binary = '';
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/g, '');
}
