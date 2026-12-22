package cl.unijud.poc.shareds.cryptography.transit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import jdk.jfr.ValueDescriptor;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TransitOperationEventTest {
    /**
     * Propósito: comprobar que el evento Transit solo registra campos agregados de la operación.
     * Detalle: emite un evento de escritura denegada, lo lee del JFR y exige operación, resultado, versión y el conjunto de campos.
     * Observación: no incluye material de clave, token ni identificador de documento.
     */
    @Test
    void recordsOnlyAggregateOperationFields(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("transit.jfr");
        String name = "cl.unijud.TransitOperation";
        try (var recording = new Recording()) {
            recording.enable(TransitOperationEvent.class);
            recording.start();
            var event = TransitOperationEvent.start(TransitOperationEvent.Operation.WRITE);
            event.approvedVersion = 2;
            event.result(TransitOperationEvent.Result.ACTIVATION_DENIED);
            event.commit();
            recording.stop();
            recording.dump(file);
        }
        var events = RecordingFile.readAllEvents(file).stream()
                .filter(event -> event.getEventType().getName().equals(name)).toList();
        assertEquals(1, events.size());
        var event = events.getFirst();
        assertEquals("WRITE", event.getString("operation"));
        assertEquals("ACTIVATION_DENIED", event.getString("result"));
        assertEquals(2, event.getInt("approvedVersion"));
        var standardFields = Set.of("startTime", "duration", "eventThread", "stackTrace");
        var customFields = event.getEventType().getFields().stream()
                .map(ValueDescriptor::getName)
                .filter(field -> !standardFields.contains(field))
                .collect(Collectors.toSet());
        assertEquals(Set.of("approvedVersion", "operation", "result"), customFields);
    }
}
