package de.thws.application.domain.result;

public class SingleResult<T> extends Result {

    private T result;
    private boolean found;

    // leer = nicht gefunden
    public SingleResult() {
        this.found = false;
    }

    // gefunden
    public SingleResult(T result) {
        this.result = result;
        this.found = result != null;
    }

    public T getResult() {
        return result;
    }

    public void setResult(T result) {
        this.result = result;
        this.found = result != null;
    }

    @Override
    public boolean isEmpty() {
        return !found;
    }
}
