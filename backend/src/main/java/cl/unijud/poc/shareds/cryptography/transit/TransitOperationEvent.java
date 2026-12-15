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

    static TransitOperationEvent start(Operation operation) {
        var event = new TransitOperationEvent();
        event.operation = operation.name();
        event.begin();
        return event;
    }

    void result(Result value) {
        result = value.name();
    }
}
