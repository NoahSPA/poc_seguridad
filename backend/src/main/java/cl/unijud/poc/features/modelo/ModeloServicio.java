package cl.unijud.poc.features.modelo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import cl.unijud.poc.shareds.causa.Rit;
import cl.unijud.poc.shareds.cryptography.ReservadoOperativo;
import cl.unijud.poc.shareds.audit.AuditTrail;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ModeloServicio {
    private static final Logger LOG = LoggerFactory.getLogger(ModeloServicio.class);
    private static final Pattern USUARIO = Pattern.compile("[a-z0-9-]{3,64}");
    private static final Pattern CODIGO = Pattern.compile("[A-Z][A-Z0-9_]{1,39}");
    private static final String CONTEXTO_RIT = "rit";
    static final String CLAVE_POC = "poc-cuenta-nueva";
    static final String SEMILLA_POC = "POCUSERDEFAULTSEEDAAAAAAAAAAAA";
    private final ModeloRepositorio repositorio;
    private final ReservadoOperativo reservado;
    private final Clock reloj;
    private final PasswordEncoder claves;
    private final AuditTrail auditoria;
    private final ModeloAuthorizationPep pep;

    /**
     * Propósito: ejecutar los casos del modelo 1.0 con el permiso vigente de cada request.
     * Detalle: guarda el repositorio, el cifrado, el reloj y el codificador de claves de ingreso.
     * Observación: no recuerda la decisión anterior. Cada método vuelve a leer rol y permiso.
     */
    public ModeloServicio(ModeloRepositorio repositorio, ReservadoOperativo reservado, Clock reloj, PasswordEncoder claves,
            AuditTrail auditoria, ModeloAuthorizationPep pep) {
        this.repositorio = repositorio;
        this.reservado = reservado;
        this.reloj = reloj;
        this.claves = claves;
        this.auditoria = auditoria;
        this.pep = pep;
    }

    /**
     * Propósito: mostrar los permisos abiertos de la sesión.
     * Detalle: carga la identidad y devuelve el usuario y la lista ordenada de códigos.
     * Observación: si la cuenta no está en USUARIO responde 403, aunque la sesión Spring exista.
     */
    public Salida permisos(String usuario) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (actor == null) {
                return Salida.vacio(403);
            }
            List<String> codigos = actor.permisos().stream().sorted().toList();
            return Salida.cuerpo(200, new PermisosVista(actor.usuario(), codigos));
        });
    }

    /**
     * Propósito: consultar una causa como proyección operativa.
     * Detalle: valida el RIT, descifra solo ese identificador y aplica tribunal, permiso y DENY.
     * Observación: la carátula no se descifra ni viaja en la respuesta. Un rol sin búsqueda recibe 403 aunque el RIT no exista.
     */
    public Salida consultar(String usuario, String rit) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (actor == null) {
                return Salida.vacio(403);
            }
            Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
            if (normalizado.isEmpty()) {
                return Salida.vacio(400);
            }
            Optional<CausaAbierta> causa = buscar(normalizado.get());
            if (causa.isEmpty()) {
                return Salida.vacio(puedeBuscar(actor) ? 404 : 403);
            }
            if (!puedeVer(actor, causa.get())) {
                return Salida.vacio(403);
            }
            return Salida.cuerpo(200, vista(causa.get()));
        });
    }

    /**
     * Propósito: listar las causas del tribunal del actor.
     * Detalle: descifra el RIT de cada causa vigente y deja solo las que el actor puede ver.
     * Observación: no incluye carátula. Un permiso global sin tribunal no lista causas ajenas por este método: exige tribunal asignado.
     */
    public Salida listar(String usuario) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "CAUSA_LISTAR") || actor.tribunales().isEmpty()) {
                return Salida.vacio(403);
            }
            List<CausaVista> vistas = new ArrayList<>();
            for (CausaAbierta causa : todas()) {
                if (cubreTribunal(actor, causa.tribunal()) && puedeVer(actor, causa)) {
                    vistas.add(vista(causa));
                }
            }
            vistas.sort(Comparator.comparing(CausaVista::rit));
            return Salida.cuerpo(200, vistas);
        });
    }

    /**
     * Propósito: crear una causa pública o reservada en el tribunal del actor.
     * Detalle: exige CAUSA_CREAR, cifra RIT y carátula, y acepta solo PUBLICA o RESERVADO.
     * Observación: el tribunal se resuelve en servidor. La respuesta no devuelve la carátula.
     */
    @Transactional
    public Salida crearCausa(String usuario, String rit, String caratula, String clasificacionSolicitada) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "CAUSA_CREAR") || actor.tribunales().size() != 1) {
                return Salida.vacio(403);
            }
            Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
            if (normalizado.isEmpty() || !texto(caratula, 400)) {
                return Salida.vacio(400);
            }
            if (buscar(normalizado.get()).isPresent()) {
                return Salida.vacio(409);
            }
            ModeloRepositorio.Ubicacion ubicacion = repositorio.ubicacion(actor.tribunales().get(0)).orElse(null);
            String estado = id("estado_causa", "INGRESADA");
            String codigoClasificacion = clasificacionSolicitada == null ? "RESTRINGIDO" : clasificacionSolicitada.strip().toUpperCase(Locale.ROOT);
            if (!Set.of("PUBLICA", "RESERVADO", "RESTRINGIDO").contains(codigoClasificacion)) {
                return Salida.vacio(400);
            }
            String clasificacion = id("clasificacion_seguridad", codigoClasificacion);
            String clave = id("clave_referencia", "unijud-causa-enc");
            if (ubicacion == null || estado == null || clasificacion == null || clave == null) {
                return Salida.vacio(503);
            }
            byte[] ritClaro = normalizado.get().getBytes(StandardCharsets.UTF_8);
            byte[] caratulaClara = caratula.strip().getBytes(StandardCharsets.UTF_8);
            try {
                ReservadoOperativo.Campo ritCampo = reservado.cifrar(CONTEXTO_RIT, ritClaro);
                ReservadoOperativo.Campo caratulaCampo = reservado.cifrar("caratula:" + normalizado.get(), caratulaClara);
                repositorio.crearCausa(nuevo(), nuevo(), nuevo(), actor.id(), ahora(), ubicacion, estado, clasificacion,
                        clave, ritCampo.nonce(), ritCampo.blob(), caratulaCampo.nonce(), caratulaCampo.blob(),
                        ritCampo.versionClave());
            } finally {
                Arrays.fill(ritClaro, (byte) 0);
                Arrays.fill(caratulaClara, (byte) 0);
            }
            return Salida.cuerpo(201, vista(buscar(normalizado.get()).orElseThrow()));
        });
    }

    /**
     * Propósito: modificar el estado operativo de una causa.
     * Detalle: exige CAUSA_MODIFICAR y el tribunal de la causa, y agrega una versión sin abrir la carátula.
     * Observación: solo acepta EN_TRAMITE o TERMINADA. El texto de carátula no se recibe ni se devuelve.
     */
    @Transactional
    public Salida modificarCausa(String usuario, String rit, String estado) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "CAUSA_MODIFICAR")) {
                return Salida.vacio(403);
            }
            if (!"EN_TRAMITE".equals(estado) && !"TERMINADA".equals(estado)) {
                return Salida.vacio(400);
            }
            Optional<CausaAbierta> causa = causaVisible(actor, rit);
            if (causa.isEmpty()) {
                return Salida.vacio(causaAusente(actor, rit));
            }
            if (!cubreTribunal(actor, causa.get().tribunal())) {
                return Salida.vacio(403);
            }
            ModeloRepositorio.VersionCausa actual = repositorio.versionVigente(causa.get().id()).orElse(null);
            String estadoId = id("estado_causa", estado);
            if (actual == null || estadoId == null) {
                return Salida.vacio(503);
            }
            repositorio.nuevaVersion(nuevo(), actual, estadoId, actual.clasificacion(), actor.id(), ahora(),
                    actual.caratulaNonce(), actual.caratulaBlob());
            return Salida.cuerpo(200, vista(buscar(causa.get().rit()).orElseThrow()));
        });
    }

    /**
     * Propósito: incorporar un documento cifrado a la causa.
     * Detalle: exige DOCUMENTO_CREAR, cifra nombre y contenido, y los guarda en DOCUMENTO_VERSION.
     * Observación: la respuesta no incluye el contenido. Quien no puede ver la causa recibe el mismo vacío que si no existiera.
     */
    @Transactional
    public Salida crearDocumento(String usuario, String rit, String nombre, String contenido) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "DOCUMENTO_CREAR")) {
                return Salida.vacio(403);
            }
            if (!texto(nombre, 120) || !texto(contenido, 4096)) {
                return Salida.vacio(400);
            }
            Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
            if (normalizado.isEmpty()) {
                return Salida.vacio(400);
            }
            Optional<CausaAbierta> causa = buscar(normalizado.get());
            if (causa.isEmpty()) {
                return Salida.vacio(404);
            }
            if (!cubreTribunal(actor, causa.get().tribunal())
                    || repositorio.reglaVigente(causa.get().id(), actor.id(), "DENY", ahora())) {
                return Salida.vacio(403);
            }
            String raiz = repositorio.raiz(causa.get().id()).orElse(null);
            String clasificacion = id("clasificacion_seguridad", "RESTRINGIDO");
            String clave = id("clave_referencia", "unijud-reservados");
            if (raiz == null || clasificacion == null || clave == null) {
                return Salida.vacio(503);
            }
            byte[] nombreClaro = nombre.strip().getBytes(StandardCharsets.UTF_8);
            byte[] contenidoClaro = contenido.getBytes(StandardCharsets.UTF_8);
            String documento = nuevo();
            try {
                String documentoRef = documento;
                ReservadoOperativo.Campo nombreCampo = reservado.cifrar("documento:" + documentoRef + ":v1:nombre", nombreClaro);
                ReservadoOperativo.Campo contenidoCampo = reservado.cifrar("documento:" + documentoRef + ":v1:contenido", contenidoClaro);
                repositorio.crearDocumento(documento, nuevo(), nuevo(), causa.get().id(), raiz, actor.id(), ahora(),
                        clasificacion, clave, nombreCampo.nonce(), nombreCampo.blob(), contenidoCampo.nonce(),
                        contenidoCampo.blob(), "V" + contenidoCampo.versionClave(), contenidoCampo.versionClave());
            } finally {
                Arrays.fill(nombreClaro, (byte) 0);
                Arrays.fill(contenidoClaro, (byte) 0);
            }
            return Salida.cuerpo(201, new DocumentoVista(documento, 1, "RESTRINGIDO"));
        });
    }

    /**
     * Propósito: incorporar un PDF protegido sin convertir sus bytes a texto.
     * Límite: 10 MiB; solo PDF; el archivo nunca se registra ni se devuelve en claro durante el alta.
     */
    @Transactional
    public Salida crearArchivo(String usuario, String rit, MultipartFile archivo) {
        return seguro(() -> {
            if (archivo == null || archivo.isEmpty() || archivo.getSize() > 10L * 1024 * 1024
                    || !"application/pdf".equalsIgnoreCase(archivo.getContentType())) {
                return Salida.vacio(400);
            }
            String nombre = archivo.getOriginalFilename();
            if (!texto(nombre, 120) || nombre.contains("/") || nombre.contains("\\")) {
                return Salida.vacio(400);
            }
            try {
                byte[] contenido = archivo.getBytes();
                if (contenido.length < 5 || contenido[0] != '%' || contenido[1] != 'P'
                        || contenido[2] != 'D' || contenido[3] != 'F' || contenido[4] != '-') {
                    return Salida.vacio(400);
                }
                ModeloIdentidad actor = exigir(usuario);
                if (!permitido(actor, "DOCUMENTO_CREAR")) return Salida.vacio(403);
                Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
                if (normalizado.isEmpty()) return Salida.vacio(400);
                Optional<CausaAbierta> causa = buscar(normalizado.get());
                if (causa.isEmpty()) return Salida.vacio(404);
                if (!cubreTribunal(actor, causa.get().tribunal())
                        || repositorio.reglaVigente(causa.get().id(), actor.id(), "DENY", ahora())) return Salida.vacio(403);
                String raiz = repositorio.raiz(causa.get().id()).orElse(null);
                String clasificacion = id("clasificacion_seguridad", "RESTRINGIDO");
                String clave = id("clave_referencia", "unijud-reservados");
                if (raiz == null || clasificacion == null || clave == null) return Salida.vacio(503);
                String documento = nuevo();
                byte[] nombreClaro = nombre.strip().getBytes(StandardCharsets.UTF_8);
                try {
                    String ref = documento;
                    ReservadoOperativo.Campo nombreCampo = reservado.cifrar("documento:" + ref + ":v1:nombre", nombreClaro);
                    ReservadoOperativo.Campo contenidoCampo = reservado.cifrar("documento:" + ref + ":v1:contenido", contenido);
                    repositorio.crearDocumento(documento, nuevo(), nuevo(), causa.get().id(), raiz, actor.id(), ahora(),
                            clasificacion, clave, nombreCampo.nonce(), nombreCampo.blob(), contenidoCampo.nonce(),
                            contenidoCampo.blob(), "V" + contenidoCampo.versionClave(), contenidoCampo.versionClave());
                } finally {
                    Arrays.fill(nombreClaro, (byte) 0);
                    Arrays.fill(contenido, (byte) 0);
                }
                return Salida.cuerpo(201, new DocumentoVista(documento, 1, "RESTRINGIDO"));
            } catch (IOException ex) {
                return Salida.vacio(400);
            }
        });
    }

    /**
     * Propósito: listar los documentos de una causa sin abrirlos.
     * Detalle: exige DOCUMENTO_LISTAR y el acceso a la causa, y devuelve identificador, versión y clasificación.
     * Observación: el contenido cifrado no sale en esta respuesta.
     */
    public Salida listarDocumentos(String usuario, String rit) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "DOCUMENTO_LISTAR")) {
                return Salida.vacio(403);
            }
            Optional<CausaAbierta> causa = causaVisible(actor, rit);
            if (causa.isEmpty()) {
                return Salida.vacio(causaAusente(actor, rit));
            }
            List<DocumentoVista> documentos = repositorio.documentos(causa.get().id()).stream()
                    .map(fila -> new DocumentoVista(fila.id(), fila.version(), fila.clasificacion())).toList();
            return Salida.cuerpo(200, documentos);
        });
    }

    /**
     * Propósito: entregar el contenido en claro solo a quien puede descargarlo.
     * Detalle: exige DOCUMENTO_DESCARGAR, confirma la causa y abre el sobre del contenido.
     * Observación: visualizar no alcanza para esta respuesta. El nombre no se descifra.
     */
    /**
     * Propósito: entregar contenido solo después de dejar evidencia durable de la liberación.
     * Detalle: valida identidad, permiso y causa; registra RELEASE_AUTHORIZED y solo después descifra y devuelve el contenido.
     * Observación: si la bitácora no confirma, responde 503 y no abre el sobre.
     */
    public Salida descargar(String usuario, String documentoId, HttpServletRequest request, Authentication authentication) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "DOCUMENTO_DESCARGAR")) {
                return Salida.vacio(403);
            }
            String documento = uuid(documentoId);
            ModeloRepositorio.DocumentoVigente vigente = documento == null ? null : repositorio.documento(documento).orElse(null);
            if (vigente == null) {
                return Salida.vacio(404);
            }
            Optional<CausaAbierta> causa = abrirCausa(vigente.causa());
            if (causa.isEmpty() || !puedeVer(actor, causa.get())) {
                return Salida.vacio(403);
            }
            UUID recurso = UUID.nameUUIDFromBytes(("modelo-documento:" + documentoId).getBytes(StandardCharsets.UTF_8));
            if (!auditoria.record(request, authentication, AuditTrail.Action.RESERVED_CONTENT_ACCESS,
                    recurso.toString(), AuditTrail.Outcome.RELEASE_AUTHORIZED, recurso, "modelo-1.0")) {
                return Salida.vacio(503);
            }
            String contexto = "documento:" + vigente.documento() + ":v" + vigente.numero() + ":contenido";
            byte[] claro = reservado.abrir(contexto, vigente.contenidoNonce(), vigente.contenido(),
                    vigente.versionClave());
            try {
                return Salida.cuerpo(200, new ContenidoVista(new String(claro, StandardCharsets.UTF_8),
                        Base64.getEncoder().encodeToString(claro)));
            } finally {
                Arrays.fill(claro, (byte) 0);
            }
        });
    }

    /** Visualiza dentro del navegador; no sustituye al permiso de descarga. */
    public Salida visualizar(String usuario, String documentoId, HttpServletRequest request, Authentication authentication) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "DOCUMENTO_VISUALIZAR")) return Salida.vacio(403);
            String documento = uuid(documentoId);
            ModeloRepositorio.DocumentoVigente vigente = documento == null ? null : repositorio.documento(documento).orElse(null);
            if (vigente == null) return Salida.vacio(404);
            Optional<CausaAbierta> causa = abrirCausa(vigente.causa());
            if (causa.isEmpty() || !puedeVer(actor, causa.get())) return Salida.vacio(403);
            UUID recurso = UUID.nameUUIDFromBytes(("modelo-documento-visualizacion:" + documentoId).getBytes(StandardCharsets.UTF_8));
            if (!auditoria.record(request, authentication, AuditTrail.Action.RESERVED_CONTENT_ACCESS,
                    recurso.toString(), AuditTrail.Outcome.RELEASE_AUTHORIZED, recurso, "modelo-1.0-visualizacion")) {
                return Salida.vacio(503);
            }
            String contexto = "documento:" + vigente.documento() + ":v" + vigente.numero() + ":contenido";
            byte[] claro = reservado.abrir(contexto, vigente.contenidoNonce(), vigente.contenido(), vigente.versionClave());
            try {
                return Salida.cuerpo(200, new ContenidoVista(new String(claro, StandardCharsets.UTF_8),
                        Base64.getEncoder().encodeToString(claro)));
            } finally {
                Arrays.fill(claro, (byte) 0);
            }
        });
    }

    /**
     * Propósito: reemplazar el contenido cifrado por una versión nueva.
     * Detalle: exige DOCUMENTO_MODIFICAR y el tribunal de la causa, y conserva el documento anterior.
     * Observación: la respuesta no repite el texto nuevo.
     */
    @Transactional
    public Salida modificarDocumento(String usuario, String documentoId, String contenido) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "DOCUMENTO_MODIFICAR")) {
                return Salida.vacio(403);
            }
            if (!texto(contenido, 4096)) {
                return Salida.vacio(400);
            }
            String documento = uuid(documentoId);
            ModeloRepositorio.DocumentoVigente vigente = documento == null ? null : repositorio.documento(documento).orElse(null);
            if (vigente == null) {
                return Salida.vacio(404);
            }
            Optional<CausaAbierta> causa = abrirCausa(vigente.causa());
            if (causa.isEmpty() || !puedeVer(actor, causa.get()) || !cubreTribunal(actor, causa.get().tribunal())) {
                return Salida.vacio(403);
            }
            byte[] claro = contenido.getBytes(StandardCharsets.UTF_8);
            try {
                String contexto = "documento:" + vigente.documento() + ":v" + (vigente.numero() + 1) + ":contenido";
                ReservadoOperativo.Campo campo = reservado.cifrar(contexto, claro);
                repositorio.nuevaVersionDocumento(nuevo(), vigente, actor.id(), ahora(), vigente.nombreNonce(),
                        vigente.nombreBlob(), campo.nonce(), campo.blob(), "V" + campo.versionClave());
            } finally {
                Arrays.fill(claro, (byte) 0);
            }
            return Salida.cuerpo(200, new DocumentoVista(vigente.documento(), vigente.numero() + 1,
                    repositorio.codigo("clasificacion_seguridad", vigente.clasificacion()).orElse("")));
        });
    }

    /**
     * Propósito: marcar la causa como reservada.
     * Detalle: exige CAUSA_RESERVAR y escribe una versión con clasificación RESERVADO, copiando los sobres.
     * Observación: no borra metadatos operativos. Si ya está reservada responde conflicto.
     */
    @Transactional
    public Salida reservar(String usuario, String rit) {
        return cambiarClasificacion(usuario, rit, "CAUSA_RESERVAR", "RESERVADO", true);
    }

    /**
     * Propósito: levantar una reserva vigente.
     * Detalle: exige CAUSA_LEVANTAR_RESERVA y vuelve la clasificación a RESTRINGIDO en una versión nueva.
     * Observación: si no hay reserva vigente responde conflicto y no borra la causa.
     */
    @Transactional
    public Salida levantarReserva(String usuario, String rit) {
        return cambiarClasificacion(usuario, rit, "CAUSA_LEVANTAR_RESERVA", "RESTRINGIDO", false);
    }

    /**
     * Propósito: otorgar un acceso temporal sin que el actor se lo conceda a sí mismo.
     * Detalle: exige CAUSA_AUTORIZAR_ACCESO, cifra el motivo y graba un ALLOW con fin.
     * Observación: un DENY sigue ganando en la consulta. El permiso no se subdelega.
     */
    @Transactional
    public Salida autorizar(String usuario, String rit, String beneficiario, int minutos, String motivo) {
        return autorizar(usuario, rit, beneficiario, minutos, motivo, null, null);
    }

    @Transactional
    public Salida autorizar(String usuario, String rit, String beneficiario, int minutos, String motivo,
            HttpServletRequest request, Authentication authentication) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "CAUSA_AUTORIZAR_ACCESO")) {
                return Salida.vacio(403);
            }
            if (minutos < 1 || minutos > 1440 || !texto(motivo, 200) || beneficiario == null || !USUARIO.matcher(beneficiario).matches()) {
                return Salida.vacio(400);
            }
            if (actor.usuario().equals(beneficiario)) {
                return Salida.vacio(403);
            }
            Optional<CausaAbierta> causa = causaAdministrable(actor, rit);
            String destino = repositorio.usuarioActivo(beneficiario).orElse(null);
            if (causa.isEmpty() || destino == null) {
                return Salida.vacio(404);
            }
            String raiz = repositorio.raiz(causa.get().id()).orElse(null);
            String ambito = repositorio.ambito(causa.get().tribunal()).orElse(null);
            String clave = id("clave_referencia", "unijud-politica-enc");
            if (raiz == null || ambito == null || clave == null) {
                return Salida.vacio(503);
            }
            byte[] motivoClaro = motivo.strip().getBytes(StandardCharsets.UTF_8);
            try {
                ReservadoOperativo.Campo campo = reservado.cifrar("motivo:" + causa.get().rit(), motivoClaro);
                OffsetDateTime inicio = ahora();
                repositorio.autorizar(nuevo(), causa.get().id(), raiz, destino, ambito, actor.id(), inicio,
                        inicio.plusMinutes(minutos), campo.blob(), campo.nonce(), clave);
                if (request != null && !auditoria.record(request, authentication, AuditTrail.Action.GRANT_CREATED,
                        causa.get().id(), AuditTrail.Outcome.COMPLETED, null, "modelo-1.0-grant")) {
                    throw new DataAccessResourceFailureException("La auditoría del grant no pudo confirmarse.");
                }
            } finally {
                Arrays.fill(motivoClaro, (byte) 0);
            }
            return Salida.vacio(204);
        });
    }

    /**
     * Propósito: cerrar el acceso temporal de un beneficiario.
     * Detalle: exige CAUSA_REVOCAR_ACCESO y marca las reglas ALLOW abiertas.
     * Observación: si no había una regla abierta responde conflicto. No elimina la causa.
     */
    @Transactional
    public Salida revocar(String usuario, String rit, String beneficiario) {
        return revocar(usuario, rit, beneficiario, null, null);
    }

    @Transactional
    public Salida revocar(String usuario, String rit, String beneficiario,
            HttpServletRequest request, Authentication authentication) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "CAUSA_REVOCAR_ACCESO")) {
                return Salida.vacio(403);
            }
            if (beneficiario == null || !USUARIO.matcher(beneficiario).matches()) {
                return Salida.vacio(400);
            }
            Optional<CausaAbierta> causa = causaAdministrable(actor, rit);
            String destino = repositorio.usuarioActivo(beneficiario).orElse(null);
            if (causa.isEmpty() || destino == null) {
                return Salida.vacio(404);
            }
            int cerradas = repositorio.revocar(causa.get().id(), destino, actor.id(), ahora());
            if (cerradas > 0 && request != null && !auditoria.record(request, authentication, AuditTrail.Action.GRANT_REVOKED,
                    causa.get().id(), AuditTrail.Outcome.COMPLETED, null, "modelo-1.0-revocacion")) {
                throw new DataAccessResourceFailureException("La auditoría de la revocación no pudo confirmarse.");
            }
            return Salida.vacio(cerradas > 0 ? 204 : 409);
        });
    }

    /**
     * Propósito: simular el acceso sin concederlo y sin saltar un DENY.
     * Detalle: exige CAUSA_REGLAS_SIMULAR y evalúa al beneficiario con la misma regla que la consulta.
     * Observación: no inserta una autorización. DENY gana aunque el beneficiario tenga el tribunal.
     */
    public Salida simular(String usuario, String rit, String beneficiario) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "CAUSA_REGLAS_SIMULAR")) {
                return Salida.vacio(403);
            }
            if (beneficiario == null || !USUARIO.matcher(beneficiario).matches()) {
                return Salida.vacio(400);
            }
            Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
            ModeloIdentidad destino = beneficiarioValido(beneficiario);
            if (normalizado.isEmpty() || destino == null) {
                return Salida.vacio(400);
            }
            Optional<CausaAbierta> causa = buscar(normalizado.get());
            if (causa.isEmpty()) {
                return Salida.vacio(404);
            }
            String efecto = puedeVer(destino, causa.get()) ? "ALLOW" : "DENY";
            return Salida.cuerpo(200, new SimulacionVista(efecto));
        });
    }

    /**
     * Propósito: consultar las reglas de una causa sin revelar el motivo.
     * Detalle: exige CAUSA_REGLAS_CONSULTAR y devuelve efecto, beneficiario y fin.
     * Observación: el motivo permanece cifrado y no se selecciona.
     */
    public Salida reglas(String usuario, String rit) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "CAUSA_REGLAS_CONSULTAR")) {
                return Salida.vacio(403);
            }
            Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
            if (normalizado.isEmpty()) {
                return Salida.vacio(400);
            }
            Optional<CausaAbierta> causa = buscar(normalizado.get());
            if (causa.isEmpty()) {
                return Salida.vacio(404);
            }
            List<ReglaRespuesta> reglas = repositorio.reglas(causa.get().id()).stream()
                    .map(regla -> new ReglaRespuesta(regla.efecto(), regla.beneficiario(),
                            regla.fin() == null ? null : regla.fin().toString(), regla.revocada())).toList();
            return Salida.cuerpo(200, reglas);
        });
    }

    /**
     * Propósito: asignar un rol del catálogo a otra cuenta.
     * Detalle: exige ROL_ASIGNAR, rechaza la propia cuenta y abre una vigencia en el ámbito del destino.
     * Observación: no crea roles nuevos. Cierra la vigencia anterior del mismo par antes de insertar.
     */
    @Transactional
    public Salida asignarRol(String usuario, String destino, String rol) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "ROL_ASIGNAR")) {
                return Salida.vacio(403);
            }
            if (destino == null || !USUARIO.matcher(destino).matches() || rol == null || !CODIGO.matcher(rol).matches()) {
                return Salida.vacio(400);
            }
            if (actor.usuario().equals(destino)) {
                return Salida.vacio(403);
            }
            String destinoId = repositorio.usuarioActivo(destino).orElse(null);
            String rolId = id("rol", rol);
            if (destinoId == null || rolId == null) {
                return Salida.vacio(404);
            }
            ModeloIdentidad destinatario = repositorio.identidad(destino, ahora()).orElse(null);
            String tribunal = destinatario != null && !destinatario.tribunales().isEmpty()
                    ? destinatario.tribunales().get(0) : null;
            String ambito = repositorio.ambito(tribunal).orElse(null);
            if (ambito == null) {
                return Salida.vacio(503);
            }
            repositorio.asignarRol(nuevo(), destinoId, rolId, ambito, actor.id(), ahora());
            return Salida.vacio(204);
        });
    }

    /**
     * Propósito: cerrar un rol vigente como modificación de la asignación.
     * Detalle: exige ROL_ASIGNAR y niega el cierre si dejaría a la propia cuenta sin roles.
     * Observación: cerrar el rol de otra cuenta sí puede dejarla sin ese rol. No borra al usuario.
     */
    @Transactional
    public Salida cerrarRol(String usuario, String destino, String rol) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "ROL_ASIGNAR")) {
                return Salida.vacio(403);
            }
            if (destino == null || !USUARIO.matcher(destino).matches() || rol == null || !CODIGO.matcher(rol).matches()) {
                return Salida.vacio(400);
            }
            String destinoId = repositorio.usuarioActivo(destino).orElse(null);
            String rolId = id("rol", rol);
            if (destinoId == null || rolId == null) {
                return Salida.vacio(404);
            }
            if (actor.usuario().equals(destino) && repositorio.rolesAbiertos(destinoId) <= 1) {
                return Salida.vacio(403);
            }
            int cerrados = repositorio.cerrarRol(destinoId, rolId, ahora());
            return Salida.vacio(cerrados > 0 ? 204 : 409);
        });
    }

    /**
     * Propósito: agregar una cuenta judicial que puede ingresar.
     * Detalle: exige USUARIO_ADMINISTRAR, valida el subject y guarda hash y semilla en la fila nueva.
     * Observación: en esta PoC la clave y la semilla son fijas. Reabrir deja la misma credencial por defecto.
     */
    @Transactional
    public Salida crearUsuario(String usuario, String destino) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "USUARIO_ADMINISTRAR")) {
                return Salida.vacio(403);
            }
            if (destino == null || !USUARIO.matcher(destino).matches()) {
                return Salida.vacio(400);
            }
            String estado = repositorio.estadoUsuario(destino).orElse(null);
            if ("ACTIVO".equals(estado)) {
                return Salida.vacio(409);
            }
            if ("CERRADO".equals(estado)) {
                if (repositorio.reabrirUsuario(destino) == 0) {
                    return Salida.vacio(409);
                }
                repositorio.credencialPorDefecto(destino, claves.encode(CLAVE_POC), SEMILLA_POC);
                return Salida.cuerpo(201, new CuentaVista(destino, "ACTIVO", CLAVE_POC, SEMILLA_POC));
            }
            if (estado != null) {
                return Salida.vacio(409);
            }
            repositorio.crearUsuario(nuevo(), destino, claves.encode(CLAVE_POC), SEMILLA_POC, ahora());
            return Salida.cuerpo(201, new CuentaVista(destino, "ACTIVO", CLAVE_POC, SEMILLA_POC));
        });
    }

    /**
     * Propósito: dar de baja una cuenta distinta de la sesión.
     * Detalle: exige USUARIO_ADMINISTRAR, niega la propia cuenta y cierra usuario y roles abiertos.
     * Observación: la sesión Spring de esa cuenta puede seguir viva. El modelo deja de reconocerla.
     */
    @Transactional
    public Salida cerrarUsuario(String usuario, String destino) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "USUARIO_ADMINISTRAR")) {
                return Salida.vacio(403);
            }
            if (destino == null || !USUARIO.matcher(destino).matches()) {
                return Salida.vacio(400);
            }
            if (actor.usuario().equals(destino)) {
                return Salida.vacio(403);
            }
            String destinoId = repositorio.usuarioActivo(destino).orElse(null);
            if (destinoId == null) {
                return Salida.vacio(404);
            }
            int cerrados = repositorio.cerrarUsuario(destinoId, ahora());
            return Salida.vacio(cerrados > 0 ? 204 : 409);
        });
    }

    /**
     * Propósito: mostrar los permisos que se pueden elegir al crear un rol.
     * Detalle: exige ROL_ADMINISTRAR y devuelve el catálogo activo.
     * Observación: no incluye DOCUMENTO_EXPORTAR como opción usable; el alta lo rechaza igual.
     */
    public Salida catalogoPermisos(String usuario) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "ROL_ADMINISTRAR")) {
                return Salida.vacio(403);
            }
            return Salida.cuerpo(200, repositorio.permisosActivos());
        });
    }

    /**
     * Propósito: crear un rol chico con los permisos marcados.
     * Detalle: exige ROL_ADMINISTRAR y PERMISO_ASIGNAR, rechaza un código repetido y DOCUMENTO_EXPORTAR.
     * Observación: no asigna el rol a una cuenta. Cada permiso queda vigente en rol_permiso.
     */
    @Transactional
    public Salida crearRol(String usuario, String codigo, String nombre, List<String> permisos) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!tienePermisos(actor, "ROL_ADMINISTRAR", "PERMISO_ASIGNAR")) {
                return Salida.vacio(403);
            }
            if (codigo == null || !CODIGO.matcher(codigo).matches() || !texto(nombre, 200) || permisos == null || permisos.isEmpty() || permisos.size() > 39) {
                return Salida.vacio(400);
            }
            List<String> elegidos = permisos.stream().distinct().toList();
            if (elegidos.size() != permisos.size()) {
                return Salida.vacio(400);
            }
            for (String permiso : elegidos) {
                if (!CODIGO.matcher(permiso).matches()) {
                    return Salida.vacio(400);
                }
                if ("DOCUMENTO_EXPORTAR".equals(permiso)) {
                    return Salida.vacio(409);
                }
                if (id("permiso", permiso) == null) {
                    return Salida.vacio(404);
                }
            }
            if (id("rol", codigo) != null) {
                return Salida.vacio(409);
            }
            String rolId = nuevo();
            repositorio.crearRol(rolId, codigo, nombre.trim());
            for (String permiso : elegidos) {
                repositorio.asignarPermiso(nuevo(), rolId, id("permiso", permiso), actor.id(), ahora());
            }
            return Salida.cuerpo(201, new RolCreado(codigo, elegidos));
        });
    }

    /**
     * Propósito: asignar un permiso a un rol.
     * Detalle: exige PERMISO_ASIGNAR y rechaza DOCUMENTO_EXPORTAR antes de escribir.
     * Observación: Administrador de sistema no tiene este permiso y recibe 403. La fila anterior se cierra.
     */
    @Transactional
    public Salida asignarPermiso(String usuario, String rol, String permiso) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "PERMISO_ASIGNAR")) {
                return Salida.vacio(403);
            }
            if (rol == null || !CODIGO.matcher(rol).matches() || permiso == null || !CODIGO.matcher(permiso).matches()) {
                return Salida.vacio(400);
            }
            if ("DOCUMENTO_EXPORTAR".equals(permiso)) {
                return Salida.vacio(409);
            }
            String rolId = id("rol", rol);
            String permisoId = id("permiso", permiso);
            if (rolId == null || permisoId == null) {
                return Salida.vacio(404);
            }
            repositorio.asignarPermiso(nuevo(), rolId, permisoId, actor.id(), ahora());
            return Salida.vacio(204);
        });
    }

    /**
     * Propósito: modificar el propósito de una política que sigue en borrador.
     * Detalle: exige POLITICA_MODIFICAR, actualiza el texto y el hash, y solo si el estado es BORRADOR.
     * Observación: una versión publicada no se edita. Si el código no existe responde 404.
     */
    @Transactional
    public Salida modificarPolitica(String usuario, String codigo, String proposito) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, "POLITICA_MODIFICAR")) {
                return Salida.vacio(403);
            }
            if (codigo == null || !CODIGO.matcher(codigo).matches() || !texto(proposito, 400)) {
                return Salida.vacio(400);
            }
            ModeloRepositorio.PoliticaVista politica = repositorio.politica(codigo).orElse(null);
            if (politica == null) {
                return Salida.vacio(404);
            }
            if (!"BORRADOR".equals(politica.estado())) {
                return Salida.vacio(409);
            }
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(proposito.strip().getBytes(StandardCharsets.UTF_8));
            int cambiadas = repositorio.modificarBorrador(politica.politica(), politica.version(), proposito.strip(), hash);
            if (cambiadas != 1) {
                return Salida.vacio(409);
            }
            return Salida.cuerpo(200, new PoliticaRespuesta(codigo, proposito.strip(), "BORRADOR"));
        });
    }

    private Salida cambiarClasificacion(String usuario, String rit, String permiso, String destino, boolean reservar) {
        return seguro(() -> {
            ModeloIdentidad actor = exigir(usuario);
            if (!permitido(actor, permiso)) {
                return Salida.vacio(403);
            }
            Optional<CausaAbierta> causa = causaAdministrable(actor, rit);
            if (causa.isEmpty()) {
                return Salida.vacio(causaAusente(actor, rit));
            }
            boolean reservada = "RESERVADO".equals(causa.get().clasificacion());
            if (reservar == reservada) {
                return Salida.vacio(409);
            }
            ModeloRepositorio.VersionCausa actual = repositorio.versionVigente(causa.get().id()).orElse(null);
            String clasificacion = id("clasificacion_seguridad", destino);
            if (actual == null || clasificacion == null) {
                return Salida.vacio(503);
            }
            repositorio.nuevaVersion(nuevo(), actual, actual.estado(), clasificacion, actor.id(), ahora(),
                    actual.caratulaNonce(), actual.caratulaBlob());
            return Salida.cuerpo(200, vista(buscar(causa.get().rit()).orElseThrow()));
        });
    }

    private Optional<CausaAbierta> causaVisible(ModeloIdentidad actor, String rit) throws GeneralSecurityException {
        Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
        if (normalizado.isEmpty()) {
            return Optional.empty();
        }
        return buscar(normalizado.get()).filter(causa -> puedeVer(actor, causa));
    }

    private Optional<CausaAbierta> causaAdministrable(ModeloIdentidad actor, String rit) throws GeneralSecurityException {
        Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
        if (normalizado.isEmpty()) {
            return Optional.empty();
        }
        return buscar(normalizado.get()).filter(causa -> cubreAdministracion(actor, causa.tribunal()));
    }

    private int causaAusente(ModeloIdentidad actor, String rit) throws GeneralSecurityException {
        Optional<String> normalizado = Rit.normalize(rit == null ? "" : rit);
        if (normalizado.isEmpty()) {
            return 400;
        }
        return buscar(normalizado.get()).isPresent() ? 403 : 404;
    }

    private boolean puedeVer(ModeloIdentidad actor, CausaAbierta causa) {
        if (repositorio.reglaVigente(causa.id(), actor.id(), "DENY", ahora())) {
            return false;
        }
        if (actor.permisos().contains("CAUSA_VISUALIZAR") && cubreTribunal(actor, causa.tribunal())) {
            return true;
        }
        return repositorio.reglaVigente(causa.id(), actor.id(), "ALLOW", ahora());
    }

    private boolean puedeBuscar(ModeloIdentidad actor) {
        return actor.permisos().contains("CAUSA_VISUALIZAR") || actor.permisos().contains("CAUSA_BUSCAR")
                || actor.permisos().contains("CAUSA_LISTAR");
    }

    private boolean cubreTribunal(ModeloIdentidad actor, String tribunal) {
        for (String propio : actor.tribunales()) {
            if (java.util.Objects.equals(propio, tribunal)) {
                return true;
            }
        }
        return false;
    }

    private boolean cubreAdministracion(ModeloIdentidad actor, String tribunal) {
        return actor.tribunales().isEmpty() || cubreTribunal(actor, tribunal);
    }

    private Optional<CausaAbierta> buscar(String rit) throws GeneralSecurityException {
        for (CausaAbierta causa : todas()) {
            if (causa.rit().equals(rit)) {
                return Optional.of(causa);
            }
        }
        return Optional.empty();
    }

    private Optional<CausaAbierta> abrirCausa(String id) throws GeneralSecurityException {
        for (CausaAbierta causa : todas()) {
            if (java.util.Objects.equals(causa.id(), id)) {
                return Optional.of(causa);
            }
        }
        return Optional.empty();
    }

    private List<CausaAbierta> todas() throws GeneralSecurityException {
        List<CausaAbierta> causas = new ArrayList<>();
        for (ModeloRepositorio.CausaVigente fila : repositorio.causasVigentes()) {
            byte[] claro = reservado.abrir(CONTEXTO_RIT, fila.ritNonce(), fila.ritBlob(), fila.versionClave());
            try {
                String codigoTribunal = repositorio.codigo("tribunal", fila.tribunal()).orElse("");
                String estado = repositorio.codigo("estado_causa", fila.estado()).orElse("");
                String clasificacion = repositorio.codigo("clasificacion_seguridad", fila.clasificacion()).orElse("");
                causas.add(new CausaAbierta(fila.id(), fila.tribunal(), new String(claro, StandardCharsets.UTF_8),
                        codigoTribunal, estado, clasificacion));
            } finally {
                Arrays.fill(claro, (byte) 0);
            }
        }
        return causas;
    }

    private CausaVista vista(CausaAbierta causa) {
        return new CausaVista(causa.rit(), causa.tribunalCodigo(), causa.estado(), causa.clasificacion());
    }

    private ModeloIdentidad exigir(String usuario) {
        if (usuario == null || !USUARIO.matcher(usuario).matches()) {
            return null;
        }
        return repositorio.identidad(usuario, ahora()).orElse(null);
    }

    /**
     * Punto de aplicación del permiso base del modelo general.
     *
     * <p>La identidad se carga nuevamente por solicitud mediante
     * {@link #exigir(String)}; por ello una modificación de rol o permiso en
     * Oracle afecta la siguiente llamada. Las reglas de recurso, tribunal,
     * clasificación y DENY permanecen en el método de negocio que las usa.</p>
     *
     * @param actor identidad actual de la solicitud
     * @param permiso código requerido por el endpoint
     * @return {@code true} solo con identidad vigente y permiso vigente
     */
    private boolean permitido(ModeloIdentidad actor, String permiso) {
        if (actor == null) {
            return false;
        }
        var subject = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                actor.usuario(), null, java.util.List.of());
        return pep.decide(subject, permiso, "modelo", java.util.Map.of()).allowed();
    }

    /**
     * Comprueba todos los permisos base requeridos por una operación
     * administrativa sin sustituir las validaciones de alcance del recurso.
     *
     * @param actor identidad actual de la solicitud
     * @param permisos permisos que deben estar vigentes simultáneamente
     * @return {@code true} si la identidad existe y contiene todos los códigos
     */
    private static boolean tienePermisos(ModeloIdentidad actor, String... permisos) {
        return actor != null && Arrays.stream(permisos).allMatch(actor.permisos()::contains);
    }

    private ModeloIdentidad beneficiarioValido(String usuario) {
        return repositorio.identidad(usuario, ahora()).orElse(null);
    }

    private String id(String tabla, String codigo) {
        return repositorio.idPorCodigo(tabla, codigo).orElse(null);
    }

    /**
     * Valida un identificador textual recibido desde la API y lo normaliza al
     * UUID canónico. No acepta el formato hexadecimal histórico de 32
     * caracteres: después de la migración, las PK/FK son VARCHAR2(36).
     */
    private static String uuid(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            UUID parsed = UUID.fromString(texto);
            String canonical = parsed.toString();
            return canonical.equalsIgnoreCase(texto) ? canonical : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private OffsetDateTime ahora() {
        return OffsetDateTime.ofInstant(reloj.instant(), ZoneOffset.UTC);
    }

    private static boolean texto(String valor, int maximo) {
        if (valor == null) {
            return false;
        }
        String limpio = valor.strip();
        return !limpio.isEmpty() && limpio.length() <= maximo && limpio.codePoints().allMatch(punto -> punto >= 32 && punto != 127);
    }

    /**
     * Genera identificadores en el formato textual que usará Oracle VARCHAR2(36).
     *
     * <p>El JDK utilizado por la PoC no ofrece un generador UUIDv7 estándar;
     * por eso este corte conserva UUID aleatorio RFC 4122 (v4) canónico. La
     * migración no reescribe IDs existentes: solo los nuevos registros pasan
     * por este generador, y la adopción de UUIDv7 queda como decisión posterior.</p>
     */
    private static String nuevo() {
        return UUID.randomUUID().toString();
    }

    private Salida seguro(Accion accion) {
        try {
            return accion.obtener();
        } catch (DataAccessException | GeneralSecurityException fallo) {
            LOG.warn("Operación del modelo no disponible; operación cerrada. tipo={} causa={}",
                    fallo.getClass().getSimpleName(),
                    fallo.getCause() == null ? "sin-detalle" : fallo.getCause().getMessage());
            return Salida.vacio(503);
        } catch (RuntimeException fallo) {
            throw fallo;
        } catch (Exception fallo) {
            return Salida.vacio(503);
        }
    }

    @FunctionalInterface
    private interface Accion {
        Salida obtener() throws Exception;
    }

    private record CausaAbierta(String id, String tribunal, String rit, String tribunalCodigo, String estado,
            String clasificacion) {}

    public record Salida(int status, Object body) {
        /**
         * Propósito: responder un error sin cuerpo.
         * Detalle: guarda el estado HTTP y deja el cuerpo nulo.
         * Observación: el controlador no escribe un mensaje que distinga permiso de existencia, salvo el estado.
         */
        public static Salida vacio(int status) {
            return new Salida(status, null);
        }

        /**
         * Propósito: responder un resultado visible del caso.
         * Detalle: guarda el estado y el objeto que Jackson serializa.
         * Observación: ese objeto no incluye carátula, motivo ni contenido si el caso no es la descarga.
         */
        public static Salida cuerpo(int status, Object body) {
            return new Salida(status, body);
        }
    }

    public record PermisosVista(String usuario, List<String> permisos) {}

    public record CuentaVista(String usuario, String estado, String clave, String semilla) {}

    public record RolCreado(String codigo, List<String> permisos) {}

    public record CausaVista(String rit, String tribunal, String estado, String clasificacion) {}

    public record DocumentoVista(String id, long version, String clasificacion) {}

    public record ContenidoVista(String contenido, String contenidoBase64) {}

    public record SimulacionVista(String efecto) {}

    public record ReglaRespuesta(String efecto, String beneficiario, String fin, boolean revocada) {}

    public record PoliticaRespuesta(String codigo, String proposito, String estado) {}
}
