package cl.unijud.poc.shareds.cryptography.transit;

import jdk.jfr.Category;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;

@Name("cl.unijud.TransitOperation")
@Label("Operación de documento Transit")
@Category({"UNIJUD", "Criptografía"})
@StackTrace(false)
final class TransitOperationEvent extends Event {
    enum Operation { READ, WRITE, REWRAP }
    enum Result { CONFIRMED, ALREADY_APPLIED, NOT_FOUND, CONFLICT, ACTIVATION_DENIED, FAILED }

    String operation;
    String result = Result.FAILED.name();
    int approvedVersion;

    /**
     * Propósito: iniciar un evento JFR de operación Transit con resultado de fallo por defecto.
     * Detalle: crea el evento, asigna el nombre de la operación y marca el inicio temporal.
     * Observación: si el llamador no confirma otro resultado, el evento queda registrado como fallo.
     */
    static TransitOperationEvent start(Operation operation) {
        var event = new TransitOperationEvent();
        event.operation = operation.name();
        event.begin();
        return event;
    }

    /**
     * Propósito: fijar el resultado observable de la operación antes de confirmar el evento.
     * Detalle: copia el nombre del resultado enumerado al campo del evento.
     * Observación: no confirma el evento; el llamador debe hacerlo en un finally.
     */
    void result(Result value) {
        result = value.name();
    }
}
