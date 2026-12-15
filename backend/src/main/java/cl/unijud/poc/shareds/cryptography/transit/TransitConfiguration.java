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
    @Bean
    OpenBaoTransit transitKeys(Environment config) throws IOException, GeneralSecurityException {
        return new OpenBaoTransit(URI.create(config.getRequiredProperty("unijud.transit.origin")),
                path(config, "ca"), path(config, "token"));
    }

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

    @Bean
    TransitEnvelope transitEnvelope(OpenBaoTransit keys, SignedActivation active) {
        return new TransitEnvelope(keys, active);
    }

    private static Path path(Environment config, String property) {
        return Path.of(config.getRequiredProperty("unijud.transit." + property));
    }
}
