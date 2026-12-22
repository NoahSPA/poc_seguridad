import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Activity } from './activity';
import { CausaModelo, DocumentoModelo, ReglaModelo, SimulacionModelo } from './models';

@Injectable({ providedIn: 'root' })
export class ModeloCliente {
  private readonly http = inject(HttpClient);
  private readonly activity = inject(Activity);

  /**
   * Propósito: consultar una causa del modelo con la sesión actual.
   * Detalle: envía el RIT a la proyección autorizada y devuelve la respuesta HTTP.
   * Observación: no manda tribunal ni carátula. El servidor decide el alcance.
   */
  consultar(rit: string) {
    return this.http.get<CausaModelo>('/api/v1/modelo/causas', { params: { rit } });
  }

  /**
   * Propósito: crear una causa con clasificación explícita.
   * Detalle: publica RIT, carátula y clasificación; el tribunal lo resuelve el servidor.
   * Observación: la carátula no vuelve en la respuesta.
   */
  crear(rit: string, caratula: string, clasificacion: 'PUBLICA' | 'RESERVADO' | 'RESTRINGIDO') {
    return this.activity.csrfPost<CausaModelo>('/api/v1/modelo/causas', { rit, caratula, clasificacion });
  }

  /**
   * Propósito: cambiar el estado operativo de una causa.
   * Detalle: envía el RIT y el estado permitido por el modelo.
   * Observación: no envía texto de carátula.
   */
  modificarCausa(rit: string, estado: string) {
    return this.activity.csrfPost<CausaModelo>('/api/v1/modelo/causas/modificacion', { rit, estado });
  }

  /**
   * Propósito: incorporar un documento cifrado a una causa.
   * Detalle: envía RIT, nombre y contenido al alta documental.
   * Observación: el contenido claro solo viaja en esta solicitud.
   */
  crearDocumento(rit: string, nombre: string, contenido: string) {
    return this.activity.csrfPost<DocumentoModelo>('/api/v1/modelo/documentos', { rit, nombre, contenido });
  }

  /**
   * Propósito: incorporar un PDF a una causa mediante carga de archivo.
   * Detalle: arma el formulario con RIT y archivo y lo envía con CSRF.
   * Observación: el archivo viaja en claro solo en esta solicitud.
   */
  crearArchivo(rit: string, archivo: File) {
    const form = new FormData();
    form.append('rit', rit);
    form.append('archivo', archivo, archivo.name);
    return this.activity.csrfUpload<DocumentoModelo>('/api/v1/modelo/documentos/archivo', form);
  }

  /**
   * Propósito: listar los documentos de una causa sin abrirlos.
   * Detalle: consulta por RIT y devuelve identificador, versión y clasificación.
   * Observación: la lista no trae el contenido.
   */
  listarDocumentos(rit: string) {
    return this.http.get<DocumentoModelo[]>('/api/v1/modelo/documentos', { params: { rit } });
  }

  /**
   * Propósito: leer el contenido autorizado de un documento.
   * Detalle: pide el identificador que devolvió el listado.
   * Observación: quien no tiene descarga recibe denegación vacía.
   */
  descargar(id: string) {
    return this.http.get<{ contenido: string }>(`/api/v1/modelo/documentos/${id}/contenido`);
  }

  /**
   * Propósito: pedir el contenido de un documento para el visor.
   * Detalle: consulta la ruta de visualización con el identificador.
   * Observación: quien no tiene el permiso recibe denegación; no descarga el archivo.
   */
  visualizar(id: string) {
    return this.http.get<{ contenido: string; contenidoBase64: string }>(`/api/v1/modelo/documentos/${id}/visualizacion`);
  }

  /**
   * Propósito: aplicar la reserva de una causa.
   * Detalle: envía solo el RIT al alta de reserva.
   * Observación: el cliente no elige la clasificación.
   */
  reservar(rit: string) {
    return this.activity.csrfPost<CausaModelo>('/api/v1/modelo/reservas', { rit });
  }

  /**
   * Propósito: levantar una reserva vigente.
   * Detalle: envía el RIT al levantamiento.
   * Observación: si no hay reserva vigente el servidor responde 409 y no borra la causa.
   */
  levantar(rit: string) {
    return this.activity.csrfPost<CausaModelo>('/api/v1/modelo/reservas/levantamiento', { rit });
  }

  /**
   * Propósito: otorgar un acceso temporal sobre una causa.
   * Detalle: envía beneficiario, minutos y motivo.
   * Observación: la respuesta de éxito no trae el motivo.
   */
  autorizar(rit: string, beneficiario: string, minutos: number, motivo: string) {
    return this.activity.csrfPost<void>('/api/v1/modelo/autorizaciones', { rit, beneficiario, minutos, motivo });
  }

  /**
   * Propósito: revocar el acceso vigente de un beneficiario.
   * Detalle: envía el RIT y la cuenta.
   * Observación: no elimina la causa.
   */
  revocar(rit: string, beneficiario: string) {
    return this.activity.csrfPost<void>('/api/v1/modelo/autorizaciones/revocacion', { rit, beneficiario });
  }

  /**
   * Propósito: simular el acceso de otra cuenta sin concederlo.
   * Detalle: consulta el efecto para el RIT y el beneficiario.
   * Observación: la simulación no inserta una autorización.
   */
  simular(rit: string, beneficiario: string) {
    return this.http.get<SimulacionModelo>('/api/v1/modelo/simulacion', { params: { rit, beneficiario } });
  }

  /**
   * Propósito: consultar las reglas de una causa sin el motivo.
   * Detalle: pide el listado por RIT.
   * Observación: el motivo cifrado no viene en el cuerpo.
   */
  reglas(rit: string) {
    return this.http.get<ReglaModelo[]>('/api/v1/modelo/reglas', { params: { rit } });
  }

  /**
   * Propósito: asignar un rol abierto a otra cuenta.
   * Detalle: envía el usuario y el código de rol.
   * Observación: la cuenta no puede asignarse un rol a sí misma.
   */
  asignarRol(usuario: string, rol: string) {
    return this.activity.csrfPost<void>('/api/v1/modelo/roles', { usuario, rol });
  }

  /**
   * Propósito: cerrar un rol vigente de otra cuenta.
   * Detalle: envía el usuario y el código de rol.
   * Observación: no abre un rol nuevo en la misma llamada.
   */
  cerrarRol(usuario: string, rol: string) {
    return this.activity.csrfPost<void>('/api/v1/modelo/roles/cierre', { usuario, rol });
  }

  /**
   * Propósito: agregar un subject judicial activo.
   * Detalle: envía solo el nombre de la cuenta.
   * Observación: la respuesta no trae clave ni semilla.
   */
  crearUsuario(usuario: string) {
    return this.activity.csrfPost<{ usuario: string; estado: string; clave: string | null; semilla: string | null }>('/api/v1/modelo/usuarios', { usuario });
  }

  /**
   * Propósito: dar de baja una cuenta activa.
   * Detalle: envía el subject que debe quedar cerrado.
   * Observación: la propia sesión no puede bajarse a sí misma.
   */
  cerrarUsuario(usuario: string) {
    return this.activity.csrfPost<void>('/api/v1/modelo/usuarios/baja', { usuario });
  }

  /**
   * Propósito: listar los permisos que se pueden marcar en un rol nuevo.
   * Detalle: pide el catálogo activo.
   * Observación: sin ROL_ADMINISTRAR el servidor responde 403.
   */
  catalogoPermisos() {
    return this.http.get<{ codigo: string; operacion: string }[]>('/api/v1/modelo/catalogo/permisos');
  }

  /**
   * Propósito: crear un rol con los permisos elegidos.
   * Detalle: envía código, nombre y la lista de códigos.
   * Observación: no asigna el rol a la cuenta que lo crea.
   */
  crearRol(codigo: string, nombre: string, permisos: string[]) {
    return this.activity.csrfPost<{ codigo: string; permisos: string[] }>('/api/v1/modelo/roles/definicion', { codigo, nombre, permisos });
  }

  /**
   * Propósito: asignar un permiso a un rol.
   * Detalle: envía el rol y el código de permiso.
   * Observación: DOCUMENTO_EXPORTAR se rechaza en el servidor.
   */
  asignarPermiso(rol: string, permiso: string) {
    return this.activity.csrfPost<void>('/api/v1/modelo/permisos', { rol, permiso });
  }
}
