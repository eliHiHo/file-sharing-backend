package de.thws.application.domain.result;

public abstract class Result {

    protected boolean hasError;
    protected ErrorCode errorCode;
    protected String errorMessage;

    protected long databaseExecutionTimeInMs;

    protected Result() {
        this.hasError = false;
    }

    public final void setTimes(long startTime, long stopTime) {
        this.databaseExecutionTimeInMs = stopTime - startTime;
    }

    public final long getDuration() {
        return this.databaseExecutionTimeInMs;
    }

    public final boolean hasError() {
        return this.hasError;
    }

    public final void setError() {
        this.hasError = true;
    }

    // added: accept ErrorCode enum directly
    public final void setError(ErrorCode errorCode, String errorMessage) {
        this.hasError = true;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    // added: accept ErrorCode enum only
    public final void setError(ErrorCode errorCode) {
        this.hasError = true;
        this.errorCode = errorCode;
    }

    public final ErrorCode getErrorCode() {
        return errorCode;
    }

    public final String getErrorMessage() {
        return errorMessage;
    }

    public abstract boolean isEmpty();
}
