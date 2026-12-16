package mg.lagrace.api.clientauth.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import mg.lagrace.api.clientauth.application.ClientAuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ClientSessionFilter extends OncePerRequestFilter {
    private final ClientAuthService auth;
    private final String cookieName;

    public ClientSessionFilter(ClientAuthService auth,
            @Value("${app.client-auth.cookie-name:lagrace_client_session}") String cookieName) {
        this.auth = auth;
        this.cookieName = cookieName;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.endsWith("/client/auth/session")
                && !uri.endsWith("/client/me")
                && !uri.contains("/client/folios")
                && !uri.contains("/client/bookings");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // A staff bearer token must never satisfy client-session routes.
        SecurityContextHolder.clearContext();
        String token = null;
        if (request.getCookies() != null) {
            for (var cookie : request.getCookies()) {
                if (cookieName.equals(cookie.getName())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }
        auth.resolveCustomerId(token).ifPresent(customerId -> {
            var principal = new ClientPrincipal(customerId);
            var authentication = new UsernamePasswordAuthenticationToken(principal, null,
                    java.util.List.of(new SimpleGrantedAuthority("ROLE_CLIENT")));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        });
        chain.doFilter(request, response);
    }
}
