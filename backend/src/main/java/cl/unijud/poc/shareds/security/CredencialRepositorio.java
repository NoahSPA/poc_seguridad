package cl.unijud.poc.shareds.security;

import java.util.Arrays;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Repository;

@Repository
@Profile("oracle")
public class CredencialRepositorio implements UserDetailsService {
    private final JdbcClient jdbc;

    /**
     * Propósito: leer la credencial de ingreso desde Oracle.
     * Detalle: guarda el cliente JDBC del esquema judicial.
     * Observación: no conserva usuarios ni semillas entre llamadas.
     */
    public CredencialRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Propósito: autenticar una cuenta activa consultando la base.
     * Detalle: busca el subject POC en estado ACTIVO y usa el hash guardado.
     * Observación: una cuenta cerrada o sin clave no entra. No hay lista en memoria.
     */
    @Override
    public UserDetails loadUserByUsername(String username) {
        String hash = hashActivo(username).orElse(null);
        if (hash == null || hash.isBlank()) {
            throw new UsernameNotFoundException("sin ingreso");
        }
        return User.withUsername(username).password(hash).roles("CONSULTA").build();
    }

    /**
     * Propósito: obtener la semilla TOTP de la cuenta que está ingresando.
     * Detalle: lee la semilla Base32 de la fila activa y la decodifica.
     * Observación: devuelve una copia nueva. El verificador la borra al terminar.
     */
    public byte[] semilla(String username) {
        String encoded = jdbc.sql("""
                SELECT semilla_totp FROM usuario
                WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                """).param("usuario", username).query(String.class).optional().orElse(null);
        byte[] secret = Totp.decodeBase32(encoded);
        return secret == null ? null : Arrays.copyOf(secret, secret.length);
    }

    /**
     * Propósito: guardar la clave y la semilla de una cuenta que todavía no ingresa.
     * Detalle: escribe el hash y la semilla solo si la fila activa no los tiene.
     * Observación: no reemplaza una credencial ya guardada.
     */
    public void completarSiFalta(String username, String hash, String semilla) {
        jdbc.sql("""
                UPDATE usuario
                   SET clave_hash = :hash, semilla_totp = :semilla
                 WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                   AND clave_hash IS NULL
                """).param("hash", hash).param("semilla", semilla).param("usuario", username).update();
    }

    /**
     * Propósito: alinear la credencial de una cuenta de arranque con el secreto de esta ejecución.
     * Detalle: escribe el hash y la semilla en la fila activa de ese subject.
     * Observación: no abre una cuenta cerrada ni crea una fila nueva.
     */
    public void reemplazar(String username, String hash, String semilla) {
        jdbc.sql("""
                UPDATE usuario
                   SET clave_hash = :hash, semilla_totp = :semilla
                 WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                """).param("hash", hash).param("semilla", semilla).param("usuario", username).update();
    }

    /**
     * Propósito: leer el hash de clave de una cuenta POC activa.
     * Detalle: consulta la fila activa del subject y devuelve el hash si existe.
     * Observación: una cuenta cerrada o inexistente queda vacía; no distingue esos dos casos hacia el llamador de ingreso.
     */
    private Optional<String> hashActivo(String username) {
        return jdbc.sql("""
                SELECT clave_hash FROM usuario
                WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                """).param("usuario", username).query(String.class).optional();
    }
}
