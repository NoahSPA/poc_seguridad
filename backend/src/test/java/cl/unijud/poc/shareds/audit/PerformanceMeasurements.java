package cl.unijud.poc.shareds.audit;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.aopalliance.intercept.MethodInterceptor;
import org.mockito.Mockito;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

final class PerformanceMeasurements {
    private static final Map<String, Map<String, String>> STAGES = Map.of(
            "ReservedCaseAuthorization", Map.of("evaluate", "autorizacion_incluye_grants"),
            "DelegationStore", Map.of("activeGrantors", "lectura_grants"),
            "ReservedDocumentStore", Map.of("latest", "lectura_sobre"),
            "ReservedDocumentVerification", Map.of("deliver", "servicio_entrega"),
            "PublicCaseController", Map.of("findByRit", "servicio_publico"),
            "AuditTrail", Map.of("record", "auditoria"));
    private static volatile ConcurrentLinkedQueue<String> samples;

    private PerformanceMeasurements() {}

    static void begin() {
        samples = new ConcurrentLinkedQueue<>();
    }

    static List<String> end() {
        var recorded = samples;
        samples = null;
        return List.copyOf(recorded);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Configuration {
        @Bean
        static BeanPostProcessor measurePerformanceStages() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String name) {
                    if (System.getenv("UNIJUD_B08_RESULTS") == null) {
                        return bean;
                    }
                    var type = AopUtils.getTargetClass(bean).getSimpleName();
                    if ("EnvelopeCrypto".equals(type)) {
                        // El espía inline conserva el proveedor real y permite medir la clase final.
                        return Mockito.mock(bean.getClass(), Mockito.withSettings().spiedInstance(bean)
                                .defaultAnswer(invocation -> {
                                    var recording = samples;
                                    if (recording == null || !"decrypt".equals(invocation.getMethod().getName())) {
                                        return invocation.callRealMethod();
                                    }
                                    long started = System.nanoTime();
                                    try {
                                        return invocation.callRealMethod();
                                    } finally {
                                        recording.add("descifrado_envelope," + (System.nanoTime() - started));
                                    }
                                }));
                    }
                    var stages = STAGES.get(type);
                    if (stages == null) {
                        return bean;
                    }
                    MethodInterceptor meter = invocation -> {
                        var stage = stages.get(invocation.getMethod().getName());
                        var recording = samples;
                        if (recording == null || stage == null) {
                            return invocation.proceed();
                        }
                        long started = System.nanoTime();
                        try {
                            return invocation.proceed();
                        } finally {
                            recording.add(stage + "," + (System.nanoTime() - started));
                        }
                    };
                    if (bean instanceof Advised advised) {
                        advised.addAdvice(0, meter);
                        return bean;
                    }
                    var factory = new ProxyFactory(bean);
                    factory.setProxyTargetClass(true);
                    factory.addAdvice(meter);
                    return factory.getProxy();
                }
            };
        }
    }
}
