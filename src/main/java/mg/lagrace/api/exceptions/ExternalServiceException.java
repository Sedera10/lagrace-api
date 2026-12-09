package mg.lagrace.api.exceptions;

/** Un service externe (ex. Cloudinary) est injoignable ou a coupé la connexion. */
public class ExternalServiceException extends RuntimeException {
    public ExternalServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
