package mg.lagrace.api.clientauth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import mg.lagrace.api.clientauth.application.ClientAuthService;
import mg.lagrace.api.clientauth.application.ClientAuthService.VerifyStatus;
import mg.lagrace.api.clientauth.dto.ClientAuthEmailRequest;
import mg.lagrace.api.clientauth.dto.ClientAuthVerifyRequest;
import mg.lagrace.api.clientauth.dto.ClientSessionResponse;
import mg.lagrace.api.shared.api.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/client/auth")
public class ClientAuthController {
    private static final String REQUEST_MESSAGE =
            "Si une fiche client correspond à cette adresse, un code de connexion va être envoyé.";

    private final ClientAuthService auth;
    private final String cookieName;
    private final boolean secureCookie;

    public ClientAuthController(ClientAuthService auth,
            @Value("${app.client-auth.cookie-name:lagrace_client_session}") String cookieName,
            @Value("${app.client-auth.cookie-secure:false}") boolean secureCookie) {
        this.auth = auth;
        this.cookieName = cookieName;
        this.secureCookie = secureCookie;
    }

    @PostMapping("/request-code")
    public ResponseEntity<ApiResponse<Void>> requestCode(
            @Valid @RequestBody ClientAuthEmailRequest request, HttpServletRequest servletRequest) {
        if (!auth.requestCode(request.email(), servletRequest.getRemoteAddr())) {
            return ResponseEntity.unprocessableEntity().body(ApiResponse.error("CLIENT_RESERVATION_REQUIRED",
                "Aucune réservation avec une ligne de séjour ou de service ne correspond à cette adresse. "
                    + "Créez une réservation pour accéder à votre espace client."));
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success(null, REQUEST_MESSAGE));
    }

    @PostMapping("/verify-code")
    public ResponseEntity<ApiResponse<ClientSessionResponse>> verifyCode(
            @Valid @RequestBody ClientAuthVerifyRequest request, HttpServletRequest servletRequest) {
        var result = auth.verifyCode(request.email(), request.code());
        if (result.status() == VerifyStatus.INVALID_CODE) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("CLIENT_CODE_INVALID",
                            "Le code est invalide, expiré ou a déjà été utilisé."));
        }
        if (result.status() == VerifyStatus.CONTACT_RECEPTION) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("CLIENT_RECORD_AMBIGUOUS",
                            "Nous ne pouvons pas confirmer une fiche client unique. Veuillez contacter la réception."));
        }

        ResponseCookie cookie = sessionCookie(result.rawSessionToken(), auth.sessionLifetime(), servletRequest);
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success(result.client(), "Connexion à l’espace client réussie."));
    }

    @GetMapping("/session")
    public ResponseEntity<ApiResponse<ClientSessionResponse>> session(HttpServletRequest request) {
        String rawToken = readCookie(request);
        return auth.currentSession(rawToken)
                .map(client -> ResponseEntity.ok(ApiResponse.success(client)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error("CLIENT_SESSION_REQUIRED", "Connectez-vous à votre espace client.")));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest servletRequest) {
        String rawToken = readCookie(servletRequest);
        auth.logout(rawToken);
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE,
                sessionCookie("", Duration.ZERO, servletRequest).toString())
                .body(ApiResponse.success(null, "Déconnexion réussie."));
    }

    private String readCookie(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        for (var cookie : request.getCookies()) {
            if (cookieName.equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }

    private ResponseCookie sessionCookie(String value, Duration maxAge, HttpServletRequest request) {
        String contextPath = request.getContextPath();
        String path = (contextPath == null || contextPath.isBlank() ? "" : contextPath) + "/client";
        return ResponseCookie.from(cookieName, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
