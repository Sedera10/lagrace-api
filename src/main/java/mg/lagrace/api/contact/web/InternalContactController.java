package mg.lagrace.api.contact.web;

import java.util.Map;
import mg.lagrace.api.clientauth.application.ClientAuthService;
import mg.lagrace.api.contact.application.ContactInputValidator;
import mg.lagrace.api.contact.application.ContactMessageService;
import mg.lagrace.api.contact.dto.ContactMessageInput;
import mg.lagrace.api.shared.api.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Création d'un message de contact. Appelé uniquement par le serveur Next.js (clé interne),
 * jamais par un navigateur : la route est exclue du CORS dans SecurityConfig.
 */
@RestController
@RequestMapping("/internal/contact-messages")
public class InternalContactController {
    public static final String CLIENT_SESSION_HEADER = "X-Client-Session";

    private final InternalKeyVerifier keyVerifier;
    private final ContactInputValidator validator;
    private final ContactMessageService messages;
    private final ClientAuthService clientAuth;

    public InternalContactController(InternalKeyVerifier keyVerifier, ContactInputValidator validator,
            ContactMessageService messages, ClientAuthService clientAuth) {
        this.keyVerifier = keyVerifier;
        this.validator = validator;
        this.messages = messages;
        this.clientAuth = clientAuth;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CreatedContactMessage>> create(
            @RequestHeader(value = InternalKeyVerifier.HEADER, required = false) String internalKey,
            @RequestHeader(value = CLIENT_SESSION_HEADER, required = false) String clientSession,
            @RequestBody(required = false) Map<String, Object> body) {
        keyVerifier.assertInternalKey(internalKey);
        ContactMessageInput input = validator.validateContactInput(body);
        Long customerId = clientAuth.resolveCustomerId(clientSession).orElse(null);
        Long id = messages.create(input, customerId).id();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(new CreatedContactMessage(id)));
    }

    public record CreatedContactMessage(Long id) { }
}
