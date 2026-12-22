package cl.unijud.poc.features.modelo;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ModeloController {
    private final ModeloServicio modelo;

    /**
     * Propósito: exponer los casos del modelo 1.0 detrás de la sesión ya autenticada.
     * Detalle: delega cada ruta al servicio y no decide el permiso.
     * Observación: el cuerpo de error queda vacío. La sesión Spring no reemplaza al rol de USUARIO_ROL.
     */
    ModeloController(ModeloServicio modelo) {
        this.modelo = modelo;
    }

    /**
     * Propósito: devolver los permisos vigentes de quien inició sesión.
     * Detalle: toma el nombre autenticado y responde la lista que el servicio leyó en la base.
     * Observación: ignora cualquier usuario que el cliente intente enviar.
     */
    @GetMapping("/api/v1/modelo/permisos")
    ResponseEntity<Object> permisos(Authentication autenticacion) {
        return responder(modelo.permisos(autenticacion.getName()));
    }

    /**
     * Propósito: consultar o listar causas según haya RIT.
     * Detalle: si viene el RIT busca una causa; si no, lista las del tribunal.
     * Observación: no acepta la carátula como filtro ni la incluye en la salida.
     */
    @GetMapping("/api/v1/modelo/causas")
    ResponseEntity<Object> causas(Authentication autenticacion, @RequestParam(name = "rit", required = false) String rit) {
        if (rit == null) {
            return responder(modelo.listar(autenticacion.getName()));
        }
        return responder(modelo.consultar(autenticacion.getName(), rit));
    }

    /**
     * Propósito: crear una causa con el rol que tiene CAUSA_CREAR.
     * Detalle: envía RIT, carátula y clasificación al servicio.
     * Observación: el tribunal no viaja en el cuerpo. El servicio decide si la clasificación es aceptable.
     */
    @PostMapping("/api/v1/modelo/causas")
    ResponseEntity<Object> crearCausa(Authentication autenticacion, @RequestBody AltaCausa cuerpo) {
        return responder(modelo.crearCausa(autenticacion.getName(), cuerpo.rit(), cuerpo.caratula(), cuerpo.clasificacion()));
    }

    /**
     * Propósito: modificar el estado operativo de una causa.
     * Detalle: pasa el RIT y el estado al servicio.
     * Observación: no hay campo de carátula en este cuerpo.
     */
    @PostMapping("/api/v1/modelo/causas/modificacion")
    ResponseEntity<Object> modificarCausa(Authentication autenticacion, @RequestBody EstadoCausa cuerpo) {
        return responder(modelo.modificarCausa(autenticacion.getName(), cuerpo.rit(), cuerpo.estado()));
    }

    /**
     * Propósito: incorporar un documento cifrado.
     * Detalle: pasa RIT, nombre y contenido al servicio.
     * Observación: el contenido solo vive en el cuerpo de entrada.
     */
    @PostMapping("/api/v1/modelo/documentos")
    ResponseEntity<Object> crearDocumento(Authentication autenticacion, @RequestBody AltaDocumento cuerpo) {
        return responder(modelo.crearDocumento(autenticacion.getName(), cuerpo.rit(), cuerpo.nombre(), cuerpo.contenido()));
    }

    /**
     * Propósito: incorporar un archivo PDF a la causa.
     * Detalle: pasa el RIT y el multipart al servicio.
     * Observación: no lee ni valida el PDF en el controlador.
     */
    @PostMapping(value = "/api/v1/modelo/documentos/archivo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<Object> crearArchivo(Authentication autenticacion,
            @RequestParam("rit") String rit, @RequestPart("archivo") MultipartFile archivo) {
        return responder(modelo.crearArchivo(autenticacion.getName(), rit, archivo));
    }

    /**
     * Propósito: listar documentos sin abrirlos.
     * Detalle: pide al servicio el resumen de la causa indicada.
     * Observación: no existe un parámetro de contenido.
     */
    @GetMapping("/api/v1/modelo/documentos")
    ResponseEntity<Object> documentos(Authentication autenticacion, @RequestParam(name = "rit", defaultValue = "") String rit) {
        return responder(modelo.listarDocumentos(autenticacion.getName(), rit));
    }

    /**
     * Propósito: descargar el contenido para quien tiene ese permiso.
     * Detalle: pasa el identificador del documento, el request y la autenticación al servicio.
     * Observación: un identificador mal formado lo resuelve el servicio como ausente.
     */
    @GetMapping("/api/v1/modelo/documentos/{id}/contenido")
    ResponseEntity<Object> descargar(Authentication autenticacion, HttpServletRequest request, @PathVariable("id") String id) {
        return responder(modelo.descargar(autenticacion.getName(), id, request, autenticacion));
    }

    /**
     * Propósito: visualizar el contenido para quien tiene ese permiso.
     * Detalle: pasa el identificador del documento, el request y la autenticación al servicio.
     * Observación: no exige el permiso de descarga en el controlador.
     */
    @GetMapping("/api/v1/modelo/documentos/{id}/visualizacion")
    ResponseEntity<Object> visualizar(Authentication autenticacion, HttpServletRequest request, @PathVariable("id") String id) {
        return responder(modelo.visualizar(autenticacion.getName(), id, request, autenticacion));
    }

    /**
     * Propósito: guardar una versión nueva del documento.
     * Detalle: pasa el identificador y el contenido nuevo.
     * Observación: no recibe el texto anterior.
     */
    @PostMapping("/api/v1/modelo/documentos/{id}/modificacion")
    ResponseEntity<Object> modificarDocumento(Authentication autenticacion, @PathVariable("id") String id,
            @RequestBody ContenidoDocumento cuerpo) {
        return responder(modelo.modificarDocumento(autenticacion.getName(), id, cuerpo.contenido()));
    }

    /**
     * Propósito: aplicar la reserva de una causa.
     * Detalle: envía el RIT al servicio.
     * Observación: no acepta una clasificación libre.
     */
    @PostMapping("/api/v1/modelo/reservas")
    ResponseEntity<Object> reservar(Authentication autenticacion, @RequestBody RitCuerpo cuerpo) {
        return responder(modelo.reservar(autenticacion.getName(), cuerpo.rit()));
    }

    /**
     * Propósito: levantar la reserva vigente.
     * Detalle: envía el RIT al servicio.
     * Observación: no borra la causa aunque no haya reserva.
     */
    @PostMapping("/api/v1/modelo/reservas/levantamiento")
    ResponseEntity<Object> levantar(Authentication autenticacion, @RequestBody RitCuerpo cuerpo) {
        return responder(modelo.levantarReserva(autenticacion.getName(), cuerpo.rit()));
    }

    /**
     * Propósito: otorgar un acceso temporal a otra cuenta.
     * Detalle: pasa beneficiario, minutos y motivo.
     * Observación: el motivo no se devuelve en la respuesta vacía.
     */
    @PostMapping("/api/v1/modelo/autorizaciones")
    ResponseEntity<Object> autorizar(Authentication autenticacion, HttpServletRequest request, @RequestBody Autorizacion cuerpo) {
        return responder(modelo.autorizar(autenticacion.getName(), cuerpo.rit(), cuerpo.beneficiario(),
                cuerpo.minutos(), cuerpo.motivo(), request, autenticacion));
    }

    /**
     * Propósito: revocar el acceso temporal.
     * Detalle: pasa la causa y el beneficiario.
     * Observación: no recibe un motivo nuevo.
     */
    @PostMapping("/api/v1/modelo/autorizaciones/revocacion")
    ResponseEntity<Object> revocar(Authentication autenticacion, HttpServletRequest request, @RequestBody Revocacion cuerpo) {
        return responder(modelo.revocar(autenticacion.getName(), cuerpo.rit(), cuerpo.beneficiario(), request, autenticacion));
    }

    /**
     * Propósito: simular el efecto de acceso sin concederlo.
     * Detalle: evalúa el RIT para el beneficiario indicado.
     * Observación: la respuesta es ALLOW o DENY, sin cuerpo de la causa.
     */
    @GetMapping("/api/v1/modelo/simulacion")
    ResponseEntity<Object> simular(Authentication autenticacion, @RequestParam(name = "rit", defaultValue = "") String rit,
            @RequestParam(name = "beneficiario", defaultValue = "") String beneficiario) {
        return responder(modelo.simular(autenticacion.getName(), rit, beneficiario));
    }

    /**
     * Propósito: consultar las reglas visibles de una causa.
     * Detalle: pide el listado por RIT.
     * Observación: no hay un parámetro para pedir el motivo.
     */
    @GetMapping("/api/v1/modelo/reglas")
    ResponseEntity<Object> reglas(Authentication autenticacion, @RequestParam(name = "rit", defaultValue = "") String rit) {
        return responder(modelo.reglas(autenticacion.getName(), rit));
    }

    /**
     * Propósito: asignar un rol a otra cuenta.
     * Detalle: pasa usuario destino y código de rol.
     * Observación: no asigna el rol de la sesión aunque el cuerpo lo pida para sí mismo.
     */
    @PostMapping("/api/v1/modelo/roles")
    ResponseEntity<Object> asignarRol(Authentication autenticacion, @RequestBody AsignacionRol cuerpo) {
        return responder(modelo.asignarRol(autenticacion.getName(), cuerpo.usuario(), cuerpo.rol()));
    }

    /**
     * Propósito: agregar un subject judicial.
     * Detalle: pasa el nombre de la cuenta nueva.
     * Observación: el cuerpo de éxito lo arma el servicio, incluida la credencial de esta PoC.
     */
    @PostMapping("/api/v1/modelo/usuarios")
    ResponseEntity<Object> crearUsuario(Authentication autenticacion, @RequestBody Cuenta cuerpo) {
        return responder(modelo.crearUsuario(autenticacion.getName(), cuerpo.usuario()));
    }

    /**
     * Propósito: dar de baja una cuenta distinta de la sesión.
     * Detalle: pasa el subject que queda CERRADO.
     * Observación: no reabre la cuenta ni borra su historial.
     */
    @PostMapping("/api/v1/modelo/usuarios/baja")
    ResponseEntity<Object> cerrarUsuario(Authentication autenticacion, @RequestBody Cuenta cuerpo) {
        return responder(modelo.cerrarUsuario(autenticacion.getName(), cuerpo.usuario()));
    }

    /**
     * Propósito: cerrar la vigencia de un rol ya asignado.
     * Detalle: pasa la cuenta y el rol que se cierra.
     * Observación: no abre un rol distinto en la misma llamada.
     */
    @PostMapping("/api/v1/modelo/roles/cierre")
    ResponseEntity<Object> cerrarRol(Authentication autenticacion, @RequestBody AsignacionRol cuerpo) {
        return responder(modelo.cerrarRol(autenticacion.getName(), cuerpo.usuario(), cuerpo.rol()));
    }

    /**
     * Propósito: listar los permisos marcables de un rol nuevo.
     * Detalle: no recibe filtros. El servicio exige ROL_ADMINISTRAR.
     * Observación: no devuelve la matriz de una cuenta.
     */
    @GetMapping("/api/v1/modelo/catalogo/permisos")
    ResponseEntity<Object> catalogoPermisos(Authentication autenticacion) {
        return responder(modelo.catalogoPermisos(autenticacion.getName()));
    }

    /**
     * Propósito: crear un rol con los permisos seleccionados.
     * Detalle: pasa código, nombre y la lista de permisos.
     * Observación: no asigna ese rol a la cuenta que lo crea.
     */
    @PostMapping("/api/v1/modelo/roles/definicion")
    ResponseEntity<Object> crearRol(Authentication autenticacion, @RequestBody DefinicionRol cuerpo) {
        return responder(modelo.crearRol(autenticacion.getName(), cuerpo.codigo(), cuerpo.nombre(), cuerpo.permisos()));
    }

    /**
     * Propósito: asignar un permiso a un rol.
     * Detalle: pasa el código de rol y el de permiso al servicio.
     * Observación: no decide si el permiso está prohibido; eso lo resuelve el servicio.
     */
    @PostMapping("/api/v1/modelo/permisos")
    ResponseEntity<Object> asignarPermiso(Authentication autenticacion, @RequestBody AsignacionPermiso cuerpo) {
        return responder(modelo.asignarPermiso(autenticacion.getName(), cuerpo.rol(), cuerpo.permiso()));
    }

    /**
     * Propósito: modificar el borrador de una política.
     * Detalle: pasa el código y el propósito nuevo.
     * Observación: no publica ni aprueba la política.
     */
    @PostMapping("/api/v1/modelo/politicas/borrador")
    ResponseEntity<Object> modificarPolitica(Authentication autenticacion, @RequestBody Borrador cuerpo) {
        return responder(modelo.modificarPolitica(autenticacion.getName(), cuerpo.codigo(), cuerpo.proposito()));
    }

    /**
     * Propósito: traducir la salida del servicio a una respuesta HTTP sin caché.
     * Detalle: usa el estado de la salida y, si el cuerpo es nulo, responde vacío; si no, serializa el cuerpo.
     * Observación: no agrega un mensaje de error. Cache-Control queda en no-store.
     */
    private static ResponseEntity<Object> responder(ModeloServicio.Salida salida) {
        var respuesta = ResponseEntity.status(salida.status()).cacheControl(CacheControl.noStore());
        if (salida.body() == null) {
            return respuesta.build();
        }
        return respuesta.body(salida.body());
    }

    record AltaCausa(String rit, String caratula, String clasificacion) {}

    record EstadoCausa(String rit, String estado) {}

    record AltaDocumento(String rit, String nombre, String contenido) {}

    record ContenidoDocumento(String contenido) {}

    record RitCuerpo(String rit) {}

    record Autorizacion(String rit, String beneficiario, int minutos, String motivo) {}

    record Revocacion(String rit, String beneficiario) {}

    record AsignacionRol(String usuario, String rol) {}

    record Cuenta(String usuario) {}

    record AsignacionPermiso(String rol, String permiso) {}

    record DefinicionRol(String codigo, String nombre, java.util.List<String> permisos) {}

    record Borrador(String codigo, String proposito) {}
}
