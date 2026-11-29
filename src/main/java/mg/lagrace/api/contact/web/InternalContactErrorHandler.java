package mg.lagrace.api.contact.web;

import jakarta.servlet.http.HttpServletRequest;
import mg.lagrace.api.contact.application.ContactValidationException;
import mg.lagrace.api.shared.api.ApiResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Erreurs de l'endpoint interne de contact, avec des codes stables et sans détail technique.
 * Limité à InternalContactController pour ne pas modifier le comportement des autres routes.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = InternalContactController.class)
public class InternalContactErrorHandler {
    private static final System.Logger LOGGER = System.getLogger(InternalContactErrorHandler.class.getName());

    private final InternalKeyVerifier keyVerifier;

    public InternalContactErrorHandler(InternalKeyVerifier keyVerifier) {
        this.keyVerifier = keyVerifier;
    }

    @ExceptionHandler(InternalKeyVerifier.InternalKeyException.class)
    public ResponseEntity<ApiResponse<Void>> unauthorized(InternalKeyVerifier.InternalKeyException exception) {
        LOGGER.log(System.Logger.Level.WARNING, "Internal contact call rejected: missing or invalid key.");
        return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Accès refusé.");
    }

    @ExceptionHandler(ContactValidationException.class)
    public ResponseEntity<ApiResponse<Void>> invalid(ContactValidationException exception) {
        ApiResponse<Void> body = ApiResponse.apiError("VALIDATION_ERROR", "Certains champs sont invalides.",
                exception.getErrors().get(0).field());
        body.setDetails(exception.getErrors());
        return ResponseEntity.badRequest().body(body);
    }

    /** Le JSON est lu avant l'entrée dans le contrôleur : on vérifie quand même la clé en premier. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> unreadable(HttpMessageNotReadableException exception,
            HttpServletRequest request) {
        if (!keyVerifier.isValidInternalKey(request.getHeader(InternalKeyVerifier.HEADER))) {
            return unauthorized(new InternalKeyVerifier.InternalKeyException());
        }
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Le corps de la requête est invalide.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception exception) {
        LOGGER.log(System.Logger.Level.ERROR, "Contact message creation failed.", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Une erreur interne est survenue.");
    }

    private static ResponseEntity<ApiResponse<Void>> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(ApiResponse.apiError(code, message));
    }
}
