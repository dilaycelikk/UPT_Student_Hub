package pt.upt.studenthub;

import org.json.JSONException;

import java.net.SocketTimeoutException;

/** Immutable description of a failed request: the type and, for HTTP errors, the status code. */
public final class Failure {

    public final ErrorType type;
    public final int httpCode;

    /** Creates a failure; {@code httpCode} is only used for HTTP errors. */
    public Failure(ErrorType type, int httpCode) {
        this.type = type;
        this.httpCode = httpCode;
    }

    /**
     * Maps an exception thrown by HttpClient / ExplorerParser to a Failure.
     * Order matters: HttpStatusException and SocketTimeoutException are IOExceptions too.
     */
    public static Failure fromException(Exception e) {
        if (e instanceof HttpClient.HttpStatusException) {
            return new Failure(ErrorType.HTTP, ((HttpClient.HttpStatusException) e).code);
        }
        if (e instanceof SocketTimeoutException) {
            return new Failure(ErrorType.TIMEOUT, 0);
        }
        if (e instanceof JSONException || e instanceof RuntimeException) {
            return new Failure(ErrorType.PARSE, 0);
        }
        return new Failure(ErrorType.NO_CONNECTION, 0);
    }
}
