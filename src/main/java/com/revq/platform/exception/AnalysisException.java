package com.revq.platform.exception;

/** Raised anywhere in the clone -> reverse-engineer -> scan -> fetch pipeline. */
public class AnalysisException extends RuntimeException {

    public AnalysisException(String message) {
        super(message);
    }

    public AnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
