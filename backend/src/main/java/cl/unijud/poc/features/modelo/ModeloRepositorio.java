package cl.unijud.poc.features.modelo;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import jakarta.servlet.http.HttpServletRequest;

@Repository
class ModeloRepositorio {
    private final JdbcClient jdbc;
    private final HttpServletRequest request;

    /**
     * Propósito: concentrar el SQL del modelo 1.0 fuera del controlador.
     * Detalle: guarda el cliente JDBC que ya apunta al esquema de la aplicación.
     * Observación: no abre transacciones propias; el servicio que lo llama delimita el corte.
     */
    ModeloRepositorio(JdbcClient jdbc, HttpServletRequest request) {
        this.jdbc = jdbc;
        this.request = request;
    }

    /**
     * Propósito: resolver la identidad vigente y sus permisos en cada request.
     * Detalle: busca el usuario POC activo, sus roles abiertos y los permisos abiertos de esos roles.
     * Observación: un rol o un permiso con fin ya vencido no entra. No cachea el resultado.
     */
    Optional<ModeloIdentidad> identidad(String usuario, OffsetDateTime ahora) {
        Optional<String> id = jdbc.sql("""
                SELECT id_usuario FROM usuario
                WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                """).param("usuario", usuario).query(String.class).optional();
        if (id.isEmpty()) {
            return Optional.empty();
        }
        List<String> permisos = jdbc.sql("""
                SELECT DISTINCT p.codigo
                FROM usuario_rol ur
                JOIN rol r ON r.id_rol = ur.id_rol
                JOIN rol_permiso rp ON rp.id_rol = ur.id_rol
                JOIN permiso p ON p.id_permiso = rp.id_permiso
                JOIN ambito a ON a.id_ambito = ur.id_ambito
                LEFT JOIN tribunal t ON t.id_tribunal = a.id_tribunal
                WHERE ur.id_usuario = :id
                  AND (:tribunal IS NULL OR t.codigo = :tribunal)
                  AND ur.inicio <= :ahora AND ur.fin IS NULL AND ur.revocado_en IS NULL
                  AND rp.inicio <= :ahora AND rp.fin IS NULL
                  AND r.estado = 'ACTIVO' AND p.estado = 'ACTIVO'
                """).param("id", id.get()).param("ahora", ahora).param("tribunal", selectedTribunal()).query(String.class).list();
        List<String> tribunales = jdbc.sql("""
                SELECT ut.id_tribunal FROM usuario_tribunal ut
                JOIN tribunal t ON t.id_tribunal = ut.id_tribunal
                WHERE ut.id_usuario = :id AND ut.inicio <= :ahora AND ut.fin IS NULL
                  AND (:tribunal IS NULL OR t.codigo = :tribunal)
                """).param("id", id.get()).param("ahora", ahora).param("tribunal", selectedTribunal()).query(String.class).list();
        return Optional.of(new ModeloIdentidad(id.get(), usuario, List.copyOf(tribunales), Set.copyOf(permisos)));
    }

    /**
     * Propósito: acotar las consultas al tribunal elegido en la sesión.
     * Detalle: lee el atributo de sesión del tribunal activo y devuelve el código si es un texto no vacío.
     * Observación: sin sesión o con un valor inutilizable devuelve nulo y la consulta no filtra por tribunal.
     */
    private String selectedTribunal() {
        var session = request.getSession(false);
        Object selected = session == null ? null : session.getAttribute("UNIJUD_TRIBUNAL_ACTIVO");
        return selected instanceof String value && !value.isBlank() ? value : null;
    }

    /**
     * Propósito: ubicar al usuario activo que recibirá un rol o un acceso.
     * Detalle: devuelve el identificador si el subject existe y está activo.
     * Observación: no revisa permisos; eso lo decide el servicio.
     */
    Optional<String> usuarioActivo(String usuario) {
        return jdbc.sql("""
                SELECT id_usuario FROM usuario
                WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                """).param("usuario", usuario).query(String.class).optional();
    }

    /**
     * Propósito: leer las causas vigentes para decidir búsqueda y acceso en memoria.
     * Detalle: une la causa con su versión vigente y trae el sobre del RIT, no la carátula.
     * Observación: el volumen de la PoC cabe en esta lectura; no pagina y no descifra aquí.
     */
    List<CausaVigente> causasVigentes() {
        return jdbc.sql("""
                SELECT c.id_causa, cv.id_tribunal, cv.id_clasificacion, cv.id_estado_causa,
                       cv.rit_cifrado, cv.rit_nonce, cv.version_clave
                FROM causa c
                JOIN causa_version cv
                  ON cv.id_causa = c.id_causa AND cv.id_causa_version = c.id_version_vigente
                """).query((row, index) -> new CausaVigente(
                row.getString("id_causa"), row.getString("id_tribunal"), row.getString("id_clasificacion"),
                row.getString("id_estado_causa"), row.getBytes("rit_cifrado"), row.getBytes("rit_nonce"),
                row.getInt("version_clave"))).list();
    }

    /**
     * Propósito: copiar la versión vigente cuando el caso crea otra.
     * Detalle: trae tribunal, competencia, tipo, sobres y número de versión.
     * Observación: si no hay versión vigente devuelve vacío y el servicio no inventa una causa.
     */
    Optional<VersionCausa> versionVigente(String causa) {
        return jdbc.sql("""
                SELECT cv.id_causa, cv.num_version, cv.id_tribunal, cv.id_competencia, cv.id_tipo_causa,
                       cv.id_estado_causa, cv.id_clasificacion, cv.rit_cifrado, cv.rit_nonce,
                       cv.caratula_cifrada, cv.caratula_nonce, cv.version_clave, cv.id_clave
                FROM causa c
                JOIN causa_version cv
                  ON cv.id_causa = c.id_causa AND cv.id_causa_version = c.id_version_vigente
                WHERE c.id_causa = :causa
                """).param("causa", causa).query((row, index) -> new VersionCausa(
                row.getString("id_causa"), row.getLong("num_version"), row.getString("id_tribunal"),
                row.getString("id_competencia"), row.getString("id_tipo_causa"), row.getString("id_estado_causa"),
                row.getString("id_clasificacion"), row.getBytes("rit_cifrado"), row.getBytes("rit_nonce"),
                row.getBytes("caratula_cifrada"), row.getBytes("caratula_nonce"), row.getInt("version_clave"),
                row.getString("id_clave"))).optional();
    }

    /**
     * Propósito: conocer el tribunal y el tipo de causa que corresponden al código del actor.
     * Detalle: usa la pareja tribunal-competencia abierta y el tipo de esa competencia.
     * Observación: si falta el catálogo devuelve vacío; no elige un tribunal por defecto.
     */
    Optional<Ubicacion> ubicacion(String tribunal) {
        return jdbc.sql("""
                SELECT t.id_tribunal, t.codigo, tc.id_competencia, tipo.id_tipo_causa
                FROM tribunal t
                JOIN tribunal_competencia tc ON tc.id_tribunal = t.id_tribunal AND tc.fin IS NULL
                JOIN tipo_causa tipo ON tipo.id_competencia = tc.id_competencia
                WHERE t.id_tribunal = :tribunal AND t.estado = 'ACTIVO'
                """).param("tribunal", tribunal).query((row, index) -> new Ubicacion(
                row.getString("id_tribunal"), row.getString("codigo"), row.getString("id_competencia"),
                row.getString("id_tipo_causa"))).optional();
    }

    /**
     * Propósito: traducir un identificador de catálogo a su código visible.
     * Detalle: lee la columna codigo de la tabla indicada, que el servicio ya limitó a cuatro catálogos.
     * Observación: el nombre de tabla no viene del cliente; si no hay fila devuelve vacío.
     */
    Optional<String> codigo(String tabla, String id) {
        String columna = columna(tabla);
        return jdbc.sql("SELECT codigo FROM " + tabla + " WHERE " + columna + " = :id")
                .param("id", id).query(String.class).optional();
    }

    /**
     * Propósito: resolver el identificador de un código de catálogo.
     * Detalle: busca por codigo en la tabla fija que elige el servicio.
     * Observación: no interpola el código del usuario, solo el nombre de tabla ya cerrado.
     */
    Optional<String> idPorCodigo(String tabla, String codigo) {
        String columna = columna(tabla);
        return jdbc.sql("SELECT " + columna + " FROM " + tabla + " WHERE codigo = :codigo")
                .param("codigo", codigo).query(String.class).optional();
    }

    /**
     * Propósito: impedir que un nombre de tabla llegue desde el cliente.
     * Detalle: acepta solo los catálogos que el modelo consulta por código.
     * Observación: cualquier otro nombre aborta la llamada antes de armar el SQL.
     */
    private static String columna(String tabla) {
        return switch (tabla) {
            case "tribunal" -> "id_tribunal";
            case "estado_causa" -> "id_estado_causa";
            case "clasificacion_seguridad" -> "id_clasificacion";
            case "rol" -> "id_rol";
            case "permiso" -> "id_permiso";
            case "clave_referencia" -> "id_clave";
            default -> throw new IllegalArgumentException("Catálogo no permitido");
        };
    }

    /**
     * Propósito: guardar una causa nueva con su primera versión y la raíz protegida.
     * Detalle: inserta la causa, la versión cifrada, apunta la vigente y crea el recurso CAUSA.
     * Observación: la carátula y el RIT ya vienen cifrados. El cliente no elige tribunal ni clasificación.
     */
    void crearCausa(String causa, String version, String recurso, String actor, OffsetDateTime ahora,
            Ubicacion ubicacion, String estado, String clasificacion, String clave,
            byte[] ritNonce, byte[] ritBlob, byte[] caratulaNonce, byte[] caratulaBlob, int versionClave) {
        jdbc.sql("""
                INSERT INTO causa (id_causa, id_creador, creado_en, version_registro)
                VALUES (:id, :actor, :ahora, 0)
                """).param("id", causa).param("actor", actor).param("ahora", ahora).update();
        jdbc.sql("""
                INSERT INTO causa_version (
                    id_causa_version, id_causa, num_version, id_tribunal, id_competencia, id_tipo_causa,
                    id_estado_causa, id_clasificacion, rit_cifrado, rit_nonce, caratula_cifrada, caratula_nonce,
                    vigencia_desde, registrado_en, actor, id_clave, version_clave, version_aad)
                VALUES (
                    :version, :causa, 1, :tribunal, :competencia, :tipo, :estado, :clasificacion,
                    :rit_blob, :rit_nonce, :caratula_blob, :caratula_nonce, :ahora, :ahora, :actor,
                    :clave, :version_clave, 1)
                """).param("version", version).param("causa", causa).param("tribunal", ubicacion.tribunal())
                .param("competencia", ubicacion.competencia()).param("tipo", ubicacion.tipo())
                .param("estado", estado).param("clasificacion", clasificacion)
                .param("rit_blob", ritBlob).param("rit_nonce", ritNonce)
                .param("caratula_blob", caratulaBlob).param("caratula_nonce", caratulaNonce)
                .param("ahora", ahora).param("actor", actor).param("clave", clave)
                .param("version_clave", versionClave).update();
        jdbc.sql("""
                UPDATE causa SET id_version_vigente = :version, version_registro = 1 WHERE id_causa = :causa
                """).param("version", version).param("causa", causa).update();
        jdbc.sql("""
                INSERT INTO recurso_protegido (
                    id_recurso, id_causa, codigo_tipo, id_clasificacion, estado)
                VALUES (:recurso, :causa, 'CAUSA', :clasificacion, 'ACTIVO')
                """).param("recurso", recurso).param("causa", causa).param("clasificacion", clasificacion).update();
    }

    /**
     * Propósito: publicar una versión nueva sin reescribir la anterior.
     * Detalle: inserta la versión con el número siguiente y la deja como vigente.
     * Observación: copia los sobres que el servicio no quiso cambiar. No borra la versión previa.
     */
    void nuevaVersion(String version, VersionCausa actual, String estado, String clasificacion, String actor,
            OffsetDateTime ahora, byte[] caratulaNonce, byte[] caratulaBlob) {
        jdbc.sql("""
                INSERT INTO causa_version (
                    id_causa_version, id_causa, num_version, id_tribunal, id_competencia, id_tipo_causa,
                    id_estado_causa, id_clasificacion, rit_cifrado, rit_nonce, caratula_cifrada, caratula_nonce,
                    vigencia_desde, registrado_en, actor, id_clave, version_clave, version_aad)
                VALUES (
                    :version, :causa, :numero, :tribunal, :competencia, :tipo, :estado, :clasificacion,
                    :rit_blob, :rit_nonce, :caratula_blob, :caratula_nonce, :ahora, :ahora, :actor,
                    :clave, :version_clave, 1)
                """).param("version", version).param("causa", actual.causa()).param("numero", actual.numero() + 1)
                .param("tribunal", actual.tribunal()).param("competencia", actual.competencia())
                .param("tipo", actual.tipo()).param("estado", estado).param("clasificacion", clasificacion)
                .param("rit_blob", actual.ritBlob()).param("rit_nonce", actual.ritNonce())
                .param("caratula_blob", caratulaBlob).param("caratula_nonce", caratulaNonce)
                .param("ahora", ahora).param("actor", actor).param("clave", actual.clave())
                .param("version_clave", actual.versionClave()).update();
        jdbc.sql("""
                UPDATE causa SET id_version_vigente = :version, version_registro = version_registro + 1
                WHERE id_causa = :causa
                """).param("version", version).param("causa", actual.causa()).update();
    }

    /**
     * Propósito: incorporar un documento cifrado a la causa.
     * Detalle: crea el documento, su primera versión y el recurso DOCUMENTO colgando de la raíz.
     * Observación: el contenido ya está cifrado. La raíz de la causa debe existir.
     */
    void crearDocumento(String documento, String version, String recurso, String causa, String raiz,
            String actor, OffsetDateTime ahora, String clasificacion, String clave,
            byte[] nombreNonce, byte[] nombreBlob, byte[] contenidoNonce, byte[] contenidoBlob,
            String dek, int versionClave) {
        jdbc.sql("""
                INSERT INTO documento (id_documento, id_causa, id_creador, creado_en)
                VALUES (:documento, :causa, :actor, :ahora)
                """).param("documento", documento).param("causa", causa).param("actor", actor).param("ahora", ahora).update();
        jdbc.sql("""
                INSERT INTO documento_version (
                    id_documento_version, id_documento, id_causa, num_version, nombre_cifrado, nombre_nonce,
                    contenido, dek_envuelta, nonce, id_clave, version_kek, formato, version_aad,
                    id_clasificacion, actor, creado_en)
                VALUES (
                    :version, :documento, :causa, 1, :nombre_blob, :nombre_nonce, :contenido, :dek, :nonce,
                    :clave, :version_clave, 1, 1, :clasificacion, :actor, :ahora)
                """).param("version", version).param("documento", documento).param("causa", causa)
                .param("nombre_blob", nombreBlob).param("nombre_nonce", nombreNonce)
                .param("contenido", contenidoBlob).param("dek", dek).param("nonce", contenidoNonce)
                .param("clave", clave).param("version_clave", versionClave).param("clasificacion", clasificacion)
                .param("actor", actor).param("ahora", ahora).update();
        jdbc.sql("""
                UPDATE documento SET id_version_vigente = :version WHERE id_documento = :documento
                """).param("version", version).param("documento", documento).update();
        jdbc.sql("""
                INSERT INTO recurso_protegido (
                    id_recurso, id_causa, id_recurso_padre, codigo_tipo, id_clasificacion, id_documento, estado)
                VALUES (:recurso, :causa, :raiz, 'DOCUMENTO', :clasificacion, :documento, 'ACTIVO')
                """).param("recurso", recurso).param("causa", causa).param("raiz", raiz)
                .param("clasificacion", clasificacion).param("documento", documento).update();
    }

    /**
     * Propósito: agregar una versión de documento sin reemplazar el ciphertext anterior.
     * Detalle: inserta la versión siguiente y la marca vigente.
     * Observación: el nombre cifrado se copia si el servicio no manda uno nuevo.
     */
    void nuevaVersionDocumento(String version, DocumentoVigente actual, String actor, OffsetDateTime ahora,
            byte[] nombreNonce, byte[] nombreBlob, byte[] contenidoNonce, byte[] contenidoBlob, String dek) {
        jdbc.sql("""
                INSERT INTO documento_version (
                    id_documento_version, id_documento, id_causa, num_version, nombre_cifrado, nombre_nonce,
                    contenido, dek_envuelta, nonce, id_clave, version_kek, formato, version_aad,
                    id_clasificacion, actor, creado_en)
                VALUES (
                    :version, :documento, :causa, :numero, :nombre_blob, :nombre_nonce, :contenido, :dek, :nonce,
                    :clave, :version_clave, 1, 1, :clasificacion, :actor, :ahora)
                """).param("version", version).param("documento", actual.documento()).param("causa", actual.causa())
                .param("numero", actual.numero() + 1).param("nombre_blob", nombreBlob).param("nombre_nonce", nombreNonce)
                .param("contenido", contenidoBlob).param("dek", dek).param("nonce", contenidoNonce)
                .param("clave", actual.clave()).param("version_clave", actual.versionClave())
                .param("clasificacion", actual.clasificacion()).param("actor", actor).param("ahora", ahora).update();
        jdbc.sql("""
                UPDATE documento SET id_version_vigente = :version WHERE id_documento = :documento
                """).param("version", version).param("documento", actual.documento()).update();
    }

    /**
     * Propósito: listar documentos de una causa sin abrir el contenido.
     * Detalle: devuelve identificador, número de versión y código de clasificación.
     * Observación: no selecciona el blob del contenido.
     */
    List<DocumentoResumen> documentos(String causa) {
        return jdbc.sql("""
                SELECT d.id_documento, dv.num_version, c.codigo
                FROM documento d
                JOIN documento_version dv ON dv.id_documento_version = d.id_version_vigente
                JOIN clasificacion_seguridad c ON c.id_clasificacion = dv.id_clasificacion
                WHERE d.id_causa = :causa
                """).param("causa", causa).query((row, index) -> new DocumentoResumen(
                row.getString("id_documento"), row.getLong("num_version"), row.getString("codigo"))).list();
    }

    /**
     * Propósito: cargar el sobre vigente de un documento para descargarlo o versionarlo.
     * Detalle: une documento y versión vigente.
     * Observación: el contenido sigue cifrado en el resultado.
     */
    Optional<DocumentoVigente> documento(String documento) {
        return jdbc.sql("""
                SELECT d.id_documento, d.id_causa, dv.num_version, dv.nombre_cifrado, dv.nombre_nonce,
                       dv.contenido, dv.nonce, dv.dek_envuelta, dv.id_clasificacion, dv.id_clave, dv.version_kek
                FROM documento d
                JOIN documento_version dv ON dv.id_documento_version = d.id_version_vigente
                WHERE d.id_documento = :documento
                """).param("documento", documento).query((row, index) -> new DocumentoVigente(
                row.getString("id_documento"), row.getString("id_causa"), row.getLong("num_version"),
                row.getBytes("nombre_cifrado"), row.getBytes("nombre_nonce"), row.getBytes("contenido"),
                row.getBytes("nonce"), row.getString("dek_envuelta"), row.getString("id_clasificacion"),
                row.getString("id_clave"), row.getInt("version_kek"))).optional();
    }

    /**
     * Propósito: saber si una regla vigente niega o permite a una persona.
     * Detalle: cuenta reglas abiertas del efecto pedido, dentro de la vigencia.
     * Observación: una regla revocada o vencida no cuenta.
     */
    boolean reglaVigente(String causa, String usuario, String efecto, OffsetDateTime ahora) {
        Number conteo = jdbc.sql("""
                SELECT COUNT(*) FROM regla_acceso
                WHERE id_causa = :causa AND id_usuario = :usuario AND efecto = :efecto
                  AND revocado_en IS NULL AND inicio <= :ahora AND (fin IS NULL OR fin > :ahora)
                """).param("causa", causa).param("usuario", usuario).param("efecto", efecto)
                .param("ahora", ahora).query(Number.class).single();
        return conteo.longValue() > 0;
    }

    /**
     * Propósito: dejar constancia de un ALLOW temporal sobre la causa.
     * Detalle: inserta la regla sobre el recurso raíz de la causa, con motivo ya cifrado.
     * Observación: el servicio ya impidió que el otorgante sea el beneficiario. El cierre de la regla lo hace revocar.
     */
    void autorizar(String regla, String causa, String recurso, String beneficiario, String ambito, String otorgante,
            OffsetDateTime inicio, OffsetDateTime fin, byte[] motivoBlob, byte[] motivoNonce, String clave) {
        jdbc.sql("""
                INSERT INTO regla_acceso (
                    id_regla, id_recurso, id_causa, tipo_destinatario, id_usuario, id_ambito, efecto, heredable,
                    inicio, fin, otorgante, motivo_cifrado, motivo_nonce, id_clave)
                VALUES (
                    :regla, :recurso, :causa, 'USUARIO', :beneficiario, :ambito, 'ALLOW', 0,
                    :inicio, :fin, :otorgante, :motivo_blob, :motivo_nonce, :clave)
                """).param("regla", regla).param("recurso", recurso).param("causa", causa)
                .param("beneficiario", beneficiario).param("ambito", ambito).param("inicio", inicio).param("fin", fin)
                .param("otorgante", otorgante).param("motivo_blob", motivoBlob).param("motivo_nonce", motivoNonce)
                .param("clave", clave).update();
    }

    /**
     * Propósito: revocar los ALLOW vigentes de un beneficiario sobre una causa.
     * Detalle: marca revocado_en y revocante en las reglas abiertas.
     * Observación: no borra la fila. Devuelve cuántas reglas cerró.
     */
    int revocar(String causa, String beneficiario, String revocante, OffsetDateTime ahora) {
        return jdbc.sql("""
                UPDATE regla_acceso
                SET revocado_en = :ahora, revocante = :revocante
                WHERE id_causa = :causa AND id_usuario = :beneficiario AND efecto = 'ALLOW'
                  AND revocado_en IS NULL AND (fin IS NULL OR fin > :ahora)
                """).param("ahora", ahora).param("revocante", revocante).param("causa", causa)
                .param("beneficiario", beneficiario).update();
    }

    /**
     * Propósito: mostrar las reglas de una causa sin el motivo.
     * Detalle: lista efecto, subject y fin. El motivo cifrado no se selecciona.
     * Observación: incluye reglas revocadas para que el consultor vea que existieron.
     */
    List<ReglaVista> reglas(String causa) {
        return jdbc.sql("""
                SELECT ra.efecto, u.subject, ra.fin, ra.revocado_en
                FROM regla_acceso ra
                LEFT JOIN usuario u ON u.id_usuario = ra.id_usuario
                WHERE ra.id_causa = :causa
                ORDER BY ra.inicio
                """).param("causa", causa).query((row, index) -> new ReglaVista(
                row.getString("efecto"), row.getString("subject"),
                row.getObject("fin", OffsetDateTime.class),
                row.getObject("revocado_en", OffsetDateTime.class) != null)).list();
    }

    /**
     * Propósito: encontrar la raíz protegida de la causa.
     * Detalle: busca el recurso CAUSA sin padre.
     * Observación: si no hay raíz, el servicio no crea la regla.
     */
    Optional<String> raiz(String causa) {
        return jdbc.sql("""
                SELECT id_recurso FROM recurso_protegido
                WHERE id_causa = :causa AND codigo_tipo = 'CAUSA' AND id_recurso_padre IS NULL
                """).param("causa", causa).query(String.class).optional();
    }

    /**
     * Propósito: elegir el ámbito de una regla o de un rol.
     * Detalle: prefiere el ámbito de tribunal abierto y, si no hay, el global abierto.
     * Observación: no crea ámbitos nuevos.
     */
    Optional<String> ambito(String tribunal) {
        Optional<String> propio = tribunal == null ? Optional.empty() : jdbc.sql("""
                SELECT id_ambito FROM ambito
                WHERE tipo = 'TRIBUNAL' AND id_tribunal = :tribunal AND fin IS NULL
                """).param("tribunal", tribunal).query(String.class).optional();
        if (propio.isPresent()) {
            return propio;
        }
        return jdbc.sql("""
                SELECT id_ambito FROM ambito WHERE tipo = 'GLOBAL' AND fin IS NULL
                """).query(String.class).optional();
    }

    /**
     * Propósito: contar roles abiertos antes de cerrar el último de la propia cuenta.
     * Detalle: cuenta filas de usuario_rol sin fin ni revocación.
     * Observación: no distingue el rol; el servicio decide si el cierre deja la cuenta en cero.
     */
    long rolesAbiertos(String usuario) {
        return jdbc.sql("""
                SELECT COUNT(*) FROM usuario_rol
                WHERE id_usuario = :usuario AND fin IS NULL AND revocado_en IS NULL
                """).param("usuario", usuario).query(Number.class).single().longValue();
    }

    /**
     * Propósito: asignar un rol abriendo una vigencia nueva.
     * Detalle: cierra la fila abierta del mismo usuario, rol y ámbito, e inserta otra.
     * Observación: el asignador queda en la fila. No cambia la matriz de permisos del rol.
     */
    void asignarRol(String fila, String usuario, String rol, String ambito, String asignador, OffsetDateTime ahora) {
        jdbc.sql("""
                UPDATE usuario_rol SET fin = :ahora, revocado_en = :ahora
                WHERE id_usuario = :usuario AND id_rol = :rol AND id_ambito = :ambito
                  AND fin IS NULL AND revocado_en IS NULL
                """).param("ahora", ahora).param("usuario", usuario).param("rol", rol).param("ambito", ambito).update();
        jdbc.sql("""
                INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
                VALUES (:fila, :usuario, :rol, :ambito, :ahora, :asignador)
                """).param("fila", fila).param("usuario", usuario).param("rol", rol).param("ambito", ambito)
                .param("ahora", ahora).param("asignador", asignador).update();
    }

    /**
     * Propósito: saber si el subject ya existe en el proveedor POC.
     * Detalle: devuelve el estado guardado, abierto o cerrado.
     * Observación: no filtra por ACTIVO. La alta reabre solo el estado CERRADO.
     */
    Optional<String> estadoUsuario(String usuario) {
        return jdbc.sql("""
                SELECT estado FROM usuario
                WHERE proveedor = 'POC' AND subject = :usuario
                """).param("usuario", usuario).query(String.class).optional();
    }

    /**
     * Propósito: crear una cuenta judicial con su credencial de ingreso.
     * Detalle: inserta el subject activo junto con el hash de la clave y la semilla TOTP.
     * Observación: no guarda la clave en claro. La semilla queda solo en esta fila.
     */
    void crearUsuario(String id, String usuario, String claveHash, String semilla, OffsetDateTime ahora) {
        jdbc.sql("""
                INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en, clave_hash, semilla_totp)
                VALUES (:id, 'POC', :usuario, 'ACTIVO', :ahora, :clave, :semilla)
                """).param("id", id).param("usuario", usuario).param("ahora", ahora)
                .param("clave", claveHash).param("semilla", semilla).update();
    }

    /**
     * Propósito: dar de baja una cuenta activa.
     * Detalle: marca CERRADO, guarda el cierre y cierra los roles abiertos de esa cuenta.
     * Observación: no borra la fila. Devuelve cuántas cuentas pasaron de ACTIVO a CERRADO.
     */
    int cerrarUsuario(String usuario, OffsetDateTime ahora) {
        int cerrados = jdbc.sql("""
                UPDATE usuario SET estado = 'CERRADO', cerrado_en = :ahora
                WHERE id_usuario = :usuario AND estado = 'ACTIVO'
                """).param("ahora", ahora).param("usuario", usuario).update();
        if (cerrados > 0) {
            jdbc.sql("""
                    UPDATE usuario_rol SET fin = :ahora, revocado_en = :ahora
                    WHERE id_usuario = :usuario AND fin IS NULL AND revocado_en IS NULL
                    """).param("ahora", ahora).param("usuario", usuario).update();
        }
        return cerrados;
    }

    /**
     * Propósito: dejar en la cuenta la clave y la semilla fijas de esta PoC.
     * Detalle: escribe el hash y la semilla en la fila activa de ese subject.
     * Observación: reemplaza la credencial anterior. No cambia el estado.
     */
    void credencialPorDefecto(String usuario, String claveHash, String semilla) {
        jdbc.sql("""
                UPDATE usuario
                   SET clave_hash = :clave, semilla_totp = :semilla
                 WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                """).param("clave", claveHash).param("semilla", semilla).param("usuario", usuario).update();
    }

    /**
     * Propósito: volver a activar una cuenta que estaba de baja.
     * Detalle: pasa el subject de CERRADO a ACTIVO y quita la fecha de cierre.
     * Observación: no reabre los roles que la baja ya cerró.
     */
    int reabrirUsuario(String usuario) {
        return jdbc.sql("""
                UPDATE usuario SET estado = 'ACTIVO', cerrado_en = NULL
                WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'CERRADO'
                """).param("usuario", usuario).update();
    }

    /**
     * Propósito: cerrar un rol sin abrir otro.
     * Detalle: pone fin y revocación en la fila abierta de ese rol, en cualquier ámbito.
     * Observación: devuelve cuántas filas cerró. Cero significa que el rol no estaba vigente.
     */
    int cerrarRol(String usuario, String rol, OffsetDateTime ahora) {
        return jdbc.sql("""
                UPDATE usuario_rol SET fin = :ahora, revocado_en = :ahora
                WHERE id_usuario = :usuario AND id_rol = :rol AND fin IS NULL AND revocado_en IS NULL
                """).param("ahora", ahora).param("usuario", usuario).param("rol", rol).update();
    }

    /**
     * Propósito: listar los permisos activos que se pueden marcar en un rol nuevo.
     * Detalle: devuelve código y operación, ordenados por código.
     * Observación: no incluye permisos retirados.
     */
    List<PermisoCatalogo> permisosActivos() {
        return jdbc.sql("""
                SELECT codigo, operacion FROM permiso
                WHERE estado = 'ACTIVO'
                ORDER BY codigo
                """).query(PermisoCatalogo.class).list();
    }

    /**
     * Propósito: crear un rol activo del catálogo.
     * Detalle: inserta código, nombre, descripción y estado ACTIVO.
     * Observación: no asigna el rol a ninguna cuenta.
     */
    void crearRol(String id, String codigo, String nombre) {
        jdbc.sql("""
                INSERT INTO rol (id_rol, codigo, nombre, descripcion, estado)
                VALUES (:id, :codigo, :nombre, :nombre, 'ACTIVO')
                """).param("id", id).param("codigo", codigo).param("nombre", nombre).update();
    }

    /**
     * Propósito: asignar un permiso a un rol de la matriz.
     * Detalle: cierra la asignación abierta del mismo par e inserta una vigencia nueva.
     * Observación: el fin queda después del inicio aunque el reloj de prueba retroceda. El rechazo de un permiso concreto lo decide el servicio.
     */
    void asignarPermiso(String fila, String rol, String permiso, String asignador, OffsetDateTime ahora) {
        jdbc.sql("""
                UPDATE rol_permiso
                   SET fin = CASE WHEN :ahora > inicio THEN :ahora ELSE inicio + INTERVAL '1' SECOND END
                WHERE id_rol = :rol AND id_permiso = :permiso AND fin IS NULL
                """).param("ahora", ahora).param("rol", rol).param("permiso", permiso).update();
        jdbc.sql("""
                INSERT INTO rol_permiso (id_rol_permiso, id_rol, id_permiso, inicio, asignador)
                VALUES (:fila, :rol, :permiso, :ahora, :asignador)
                """).param("fila", fila).param("rol", rol).param("permiso", permiso)
                .param("ahora", ahora).param("asignador", asignador).update();
    }

    /**
     * Propósito: leer el borrador o la versión publicada más nueva de una política.
     * Detalle: ordena por número de versión y toma la primera.
     * Observación: no trae el hash. El servicio decide si un estado publicado se puede editar.
     */
    Optional<PoliticaVista> politica(String codigo) {
        return jdbc.sql("""
                SELECT p.id_politica, v.id_politica_version, v.estado, p.proposito
                FROM politica_reserva p
                JOIN politica_reserva_version v ON v.id_politica = p.id_politica
                WHERE p.codigo = :codigo
                ORDER BY v.num_version DESC
                FETCH FIRST 1 ROW ONLY
                """).param("codigo", codigo).query((row, index) -> new PoliticaVista(
                row.getString("id_politica"), row.getString("id_politica_version"),
                row.getString("estado"), row.getString("proposito"))).optional();
    }

    /**
     * Propósito: cambiar el texto de un borrador y su hash.
     * Detalle: actualiza el propósito y el hash solo si la versión sigue en BORRADOR.
     * Observación: si otra transacción la publicó, el update no toca filas y el servicio responde conflicto.
     */
    int modificarBorrador(String politica, String version, String proposito, byte[] hash) {
        int politicaFilas = jdbc.sql("""
                UPDATE politica_reserva SET proposito = :proposito WHERE id_politica = :politica
                """).param("proposito", proposito).param("politica", politica).update();
        int versionFilas = jdbc.sql("""
                UPDATE politica_reserva_version SET hash_contenido = :hash
                WHERE id_politica_version = :version AND estado = 'BORRADOR'
                """).param("hash", hash).param("version", version).update();
        return politicaFilas == 1 && versionFilas == 1 ? 1 : 0;
    }

    record CausaVigente(String id, String tribunal, String clasificacion, String estado, byte[] ritBlob,
            byte[] ritNonce, int versionClave) {}

    record VersionCausa(String causa, long numero, String tribunal, String competencia, String tipo, String estado,
            String clasificacion, byte[] ritBlob, byte[] ritNonce, byte[] caratulaBlob, byte[] caratulaNonce,
            int versionClave, String clave) {}

    record Ubicacion(String tribunal, String codigoTribunal, String competencia, String tipo) {}

    record DocumentoResumen(String id, long version, String clasificacion) {}

    record DocumentoVigente(String documento, String causa, long numero, byte[] nombreBlob, byte[] nombreNonce,
            byte[] contenido, byte[] contenidoNonce, String dek, String clasificacion, String clave, int versionClave) {}

    record ReglaVista(String efecto, String beneficiario, OffsetDateTime fin, boolean revocada) {}

    record PermisoCatalogo(String codigo, String operacion) {}

    record PoliticaVista(String politica, String version, String estado, String proposito) {}
}
