package cl.unijud.poc.features.modelo;

import java.util.List;
import java.util.Set;

/**
 * Identidad del modelo de autorización.
 *
 * <p>Los identificadores de PK/FK se representan como UUID textuales para
 * mantener el contrato con el esquema Oracle VARCHAR2(36). Los bytes
 * reservados para ciphertext, hashes y nonces no pasan por este record.</p>
 */
record ModeloIdentidad(String id, String usuario, List<String> tribunales, Set<String> permisos) {}
