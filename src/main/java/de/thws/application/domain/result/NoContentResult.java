package de.thws.application.domain.result;

public class NoContentResult extends Result {

    // ok by default
    public NoContentResult() {
        super();
    }

    @Override
    public boolean isEmpty() {
        // "NoContent" ist inhaltlich immer leer
        return true;
    }
}
