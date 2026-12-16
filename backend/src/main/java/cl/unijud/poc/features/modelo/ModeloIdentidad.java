package cl.unijud.poc.features.modelo;

import java.util.List;
import java.util.Set;

record ModeloIdentidad(byte[] id, String usuario, List<byte[]> tribunales, Set<String> permisos) {}
