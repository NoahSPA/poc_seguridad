package cl.unijud.poc.shareds.cryptography.transit;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "unijud.transit.enabled", havingValue = "true")
class TransitConfiguration {
    /**
     * Propósito: crear el cliente OpenBao Transit solo cuando Transit está habilitado.
     * Detalle: lee el origen HTTPS obligatorio y las rutas de CA y token, y construye el cliente con TLS privado.
     * Observación: una propiedad ausente o un origen inválido impide arrancar el bean; no registra el token.
     */
    @Bean
    OpenBaoTransit transitKeys(Environment config) throws IOException, GeneralSecurityException {
        return new OpenBaoTransit(URI.create(config.getRequiredProperty("unijud.transit.origin")),
                path(config, "ca"), path(config, "token"));
    }

    /**
     * Propósito: crear el verificador de la aprobación firmada vinculado al clúster OpenBao.
     * Detalle: arma las expectativas de entorno, gestor, clúster, firmante, sello y snapshot, y carga manifiesto y clave pública.
     * Observación: las propiedades son obligatorias; la vigencia operativa sigue dependiendo del fence de Oracle.
     */
    @Bean
    SignedActivation signedActivation(Environment config, OpenBaoTransit keys) throws IOException, GeneralSecurityException {
        var expected = new SignedActivation.Expected(
                config.getRequiredProperty("unijud.transit.environment"),
                config.getRequiredProperty("unijud.transit.manager-id"),
                config.getRequiredProperty("unijud.transit.cluster-id"),
                config.getRequiredProperty("unijud.transit.signer-id"),
                config.getRequiredProperty("unijud.transit.seal-generation"),
                config.getRequiredProperty("unijud.transit.snapshot-id"),
                config.getRequiredProperty("unijud.transit.snapshot-sha256"));
        return new SignedActivation(path(config, "manifest"), path(config, "public-key"), expected, keys::clusterId);
    }

    /**
     * Propósito: ensamblar el cifrador Transit con el gestor de claves y la versión activa aprobada.
     * Detalle: recibe el cliente OpenBao y el registro firmado y construye el sobre que cifra y descifra documentos.
     * Observación: no cifra en la creación; las escrituras posteriores exigen que ambas fuentes coincidan en versión.
     */
    @Bean
    TransitEnvelope transitEnvelope(OpenBaoTransit keys, SignedActivation active) {
        return new TransitEnvelope(keys, active);
    }

    /**
     * Propósito: resolver una ruta de archivo Transit a partir de una propiedad obligatoria.
     * Detalle: exige la propiedad con el sufijo indicado y construye la ruta.
     * Observación: no abre el archivo; una propiedad ausente falla al crear el bean.
     */
    private static Path path(Environment config, String property) {
        return Path.of(config.getRequiredProperty("unijud.transit." + property));
    }
}
