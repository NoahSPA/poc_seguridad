package cl.unijud.poc.shareds.cryptography;

import java.security.GeneralSecurityException;

import javax.crypto.SecretKey;

interface KeyProvider {
    /**
     * Propósito: exponer la versión de KEK habilitada para nuevos sobres.
     * Detalle: el proveedor resuelve la versión desde su fuente externa y falla si no está disponible.
     * Observación: no devuelve la clave maestra, solo su identificador versionado.
     */
    String activeVersion() throws GeneralSecurityException;

    /**
     * Propósito: envolver una DEK bajo una KEK identificada por versión.
     * Detalle: recibe la versión y la clave de datos y devuelve el resultado binario del mecanismo estándar.
     * Observación: la implementación debe evitar registrar o conservar la DEK en claro.
     */
    byte[] wrap(String version, SecretKey dataKey) throws GeneralSecurityException;

    /**
     * Propósito: desenvolver una DEK almacenada para descifrar un sobre autorizado.
     * Detalle: recibe versión y bytes envueltos y devuelve una SecretKey AES o falla cerrado.
     * Observación: el llamador es responsable de limitar su vida útil y limpiar copias exportadas.
     */
    SecretKey unwrap(String version, byte[] wrappedDataKey) throws GeneralSecurityException;
}
