package cl.unijud.poc.features.documento.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import cl.unijud.poc.shareds.audit.AuditTrail;
import cl.unijud.poc.shareds.authorization.ReservedCaseAuthorization;
import cl.unijud.poc.shareds.cryptography.transit.TransitDocumentStore;
import cl.unijud.poc.shareds.security.DevicePossession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

@ExtendWith(MockitoExtension.class)
class TransitDocumentAuthorizationTest {
    private static final byte[] CONTENIDO = "sintetico-transit".getBytes();
    private static final Authentication LECTOR = new UsernamePasswordAuthenticationToken("lector-civil", "n/a",
            java.util.List.of());

    @Mock
    private ReservedCaseAuthorization policy;
    @Mock
    private DevicePossession possession;
    @Mock
    private TransitDocumentStore store;
    @Mock
    private AuditTrail audit;
    private TransitDocumentController controlador;

    /**
     * Propósito: ejercitar el controlador Transit real con colaboradores sustituidos.
     * Detalle: no arranca el contexto Spring ni abre Oracle u OpenBao.
     * Observación: el resultado no demuestra el bean condicional del proceso desplegado.
     */
    @BeforeEach
    void controlador() {
        controlador = new TransitDocumentController(policy, possession, store, audit);
    }

    /**
     * Propósito: entregar el documento sintético cuando la política, la posesión y la bitácora aceptan.
     * Detalle: GET responde 200, no-store y los bytes del fixture.
     * Observación: el contenido no sale de una causa real.
     */
    @Test
    void lecturaAutorizadaEntregaBytes() throws Exception {
        permitir();
        when(possession.consume(any(), eq("lector-civil"), eq(DevicePossession.Operation.LECTURA_TRANSIT), eq("C-310-2026"),
                any())).thenReturn(true);
        when(store.binding("C-310-2026")).thenReturn(Optional.of(new TransitDocumentStore.Binding("doc-1", "lector-civil")));
        when(store.read("doc-1", 1)).thenReturn(Optional.of(CONTENIDO));
        when(audit.record(any(), any(), any(), any(), any(), any(), any())).thenReturn(true);

        var respuesta = controlador.read(LECTOR, peticion(false), "C-310-2026", 1);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(200);
        assertThat(respuesta.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(respuesta.getBody()).isEqualTo(CONTENIDO);
    }

    /**
     * Propósito: denegar la lectura a un rol que la política rechaza.
     * Detalle: responde 403 sin cuerpo y no lee el almacén.
     * Observación: la denegación no incluye metadatos del documento.
     */
    @Test
    void lecturaConRolIncorrectoResponde403SinBytes() {
        when(policy.evaluate(any(), eq(ReservedCaseAuthorization.Action.READ_RESTRICTED_DOCUMENT), eq("C-310-2026")))
                .thenReturn(denegada());
        when(audit.record(any(), any(), any(), any(), any(), any(), any())).thenReturn(true);

        var respuesta = controlador.read(LECTOR, peticion(false), "C-310-2026", 1);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(403);
        assertThat(respuesta.getBody()).isNull();
        verify(store, never()).read(any(), anyInt());
    }

    /**
     * Propósito: aceptar la escritura del actor que la política y el almacén reconocen como escritor.
     * Detalle: POST responde 201 sin devolver el contenido.
     * Observación: el cuerpo de entrada es el fixture sintético.
     */
    @Test
    void escrituraAutorizadaConfirmaAlta() throws Exception {
        permitir();
        when(possession.consume(any(), eq("lector-civil"), eq(DevicePossession.Operation.ESCRITURA_TRANSIT), eq("C-310-2026"),
                any())).thenReturn(true);
        when(store.binding("C-310-2026")).thenReturn(Optional.of(new TransitDocumentStore.Binding("doc-1", "lector-civil")));
        when(store.write(eq("doc-1"), eq(1), any(), any(), any())).thenReturn(true);
        when(audit.record(any(), any(), any(), any(), any(), any(), any())).thenReturn(true);

        var respuesta = controlador.write(LECTOR, peticion(true), "C-310-2026", 1, UUID.randomUUID());
        assertThat(respuesta.getStatusCode().value()).isEqualTo(201);
        assertThat(respuesta.getBody()).isNull();
    }

    /**
     * Propósito: impedir la escritura cuando el rol no está autorizado.
     * Detalle: responde 403 vacío y no llama a write del almacén.
     * Observación: el rechazo queda antes de persistir el arreglo.
     */
    @Test
    void escrituraConRolIncorrectoResponde403SinBytes() throws Exception {
        when(policy.evaluate(any(), eq(ReservedCaseAuthorization.Action.READ_RESTRICTED_DOCUMENT), eq("C-310-2026")))
                .thenReturn(denegada());
        when(audit.record(any(), any(), any(), any(), any(), any(), any())).thenReturn(true);

        var respuesta = controlador.write(LECTOR, peticion(true), "C-310-2026", 1, UUID.randomUUID());
        assertThat(respuesta.getStatusCode().value()).isEqualTo(403);
        assertThat(respuesta.getBody()).isNull();
        verify(store, never()).write(any(), anyInt(), any(), any(), any());
    }

    /**
     * Propósito: preparar una petición sintética con sesión y, si aplica, cuerpo binario.
     * Detalle: fija el RIT, la prueba de dispositivo y el contenido solo en escritura.
     * Observación: no adjunta carátula ni secreto.
     */
    private static MockHttpServletRequest peticion(boolean escritura) {
        var request = new MockHttpServletRequest();
        request.setParameter("rit", "C-310-2026");
        request.addHeader("X-Device-Proof", "prueba");
        request.getSession(true);
        if (escritura) {
            request.setContent(CONTENIDO);
        }
        return request;
    }

    /**
     * Propósito: stub de una decisión permitida para el RIT de prueba.
     * Detalle: evaluate devuelve ALLOWED.
     * Observación: no lee perfiles de la base.
     */
    private void permitir() {
        when(policy.evaluate(any(), eq(ReservedCaseAuthorization.Action.READ_RESTRICTED_DOCUMENT), eq("C-310-2026")))
                .thenReturn(new ReservedCaseAuthorization.Decision(true, ReservedCaseAuthorization.Reason.ALLOWED,
                        "UC-06-v1", UUID.randomUUID()));
    }

    /**
     * Propósito: representar el rechazo por rol incorrecto.
     * Detalle: construye una decisión no permitida con ROLE_DENIED.
     * Observación: el identificador no se guarda.
     */
    private static ReservedCaseAuthorization.Decision denegada() {
        return new ReservedCaseAuthorization.Decision(false, ReservedCaseAuthorization.Reason.ROLE_DENIED, "UC-06-v1",
                UUID.randomUUID());
    }
}
