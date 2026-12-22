const ED25519 = { name: 'Ed25519' };

/**
 * Propósito: importar una clave Ed25519 desde texto PEM o Base64.
 * Detalle: decodifica el material y lo importa para firmar.
 * Observación: no extrae ni registra el material; un tamaño inválido falla.
 */
export async function importEd25519(material: string): Promise<CryptoKey> {
  return importBuffer(decodeKey(material));
}

/**
 * Propósito: importar una clave Ed25519 desde bytes ya decodificados.
 * Detalle: copia los bytes a un búfer propio y los importa para firmar.
 * Observación: la copia evita mutar el arreglo original.
 */
export async function importEd25519Bytes(bytes: Uint8Array): Promise<CryptoKey> {
  const copy = new ArrayBuffer(bytes.byteLength);
  new Uint8Array(copy).set(bytes);
  return importBuffer(copy);
}

/**
 * Propósito: firmar un desafío de posesión en UTF-8.
 * Detalle: firma el mensaje con Ed25519 y devuelve la firma en Base64 URL.
 * Observación: no envía la clave privada al servidor.
 */
export async function signUtf8(key: CryptoKey, message: string): Promise<string> {
  const signature = await crypto.subtle.sign(ED25519, key, new TextEncoder().encode(message));
  return base64Url(new Uint8Array(signature));
}

/**
 * Propósito: importar el material de clave como PKCS#8 o como semilla cruda.
 * Detalle: intenta PKCS#8 y, si falla y el tamaño es 32 bytes, importa en crudo.
 * Observación: la clave no es extraíble y solo sirve para firmar.
 */
async function importBuffer(encoded: ArrayBuffer): Promise<CryptoKey> {
  try {
    return await crypto.subtle.importKey('pkcs8', encoded, ED25519, false, ['sign']);
  } catch (pkcs8Error) {
    if (encoded.byteLength !== 32) throw pkcs8Error;
    return crypto.subtle.importKey('raw', encoded, ED25519, false, ['sign']);
  }
}

/**
 * Propósito: convertir el texto de la clave a bytes sin cabeceras PEM.
 * Detalle: quita marcas y espacios, rechaza vacío o demasiado largo y decodifica Base64.
 * Observación: no registra el material decodificado.
 */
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

/**
 * Propósito: codificar una firma en Base64 URL sin relleno.
 * Detalle: convierte los bytes a texto binario, aplica Base64 y sustituye el alfabeto URL.
 * Observación: no incluye el mensaje firmado.
 */
function base64Url(bytes: Uint8Array): string {
  let binary = '';
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/g, '');
}
