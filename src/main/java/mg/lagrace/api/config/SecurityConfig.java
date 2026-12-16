package mg.lagrace.api.config;

import mg.lagrace.api.jwt.JwtAuthenticationFilter;
import mg.lagrace.api.clientauth.web.ClientSessionFilter;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.beans.factory.annotation.Value;


@Configuration
public class SecurityConfig {
    private final JwtAuthenticationFilter jwtAuthFilter;
    private final String allowedOrigins;
    public SecurityConfig(JwtAuthenticationFilter jwtAuthFilter,
            @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:5174,http://localhost:3000,http://localhost:3001}") String allowedOrigins) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.allowedOrigins = allowedOrigins;
    }
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ClientSessionFilter clientSessionFilter)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers("/client/auth/request-code", "/client/auth/verify-code", "/client/auth/logout").permitAll()
                        .requestMatchers("/client/auth/session", "/client/me", "/client/bookings", "/client/bookings/**", "/client/folios/**").hasRole("CLIENT")
                        .requestMatchers("/public/**").permitAll()
                        // Appels serveur à serveur (Next.js) : la clé X-Internal-Key est vérifiée par le contrôleur.
                        .requestMatchers("/internal/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                    .authenticationEntryPoint(authenticationEntryPoint())
                    .accessDeniedHandler(accessDeniedHandler()))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtAuthFilter,
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(clientSessionFilter, JwtAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public FilterRegistrationBean<ClientSessionFilter> clientSessionFilterRegistration(ClientSessionFilter filter) {
        FilterRegistrationBean<ClientSessionFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    // =======
    // Gestion erreur

    private AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, exception) -> {
            String error = (String) request.getAttribute("jwt.error");
            String message;

            if ("TOKEN_REVOKED".equals(error)) {
                message = "Session terminée : le token a été révoqué";
            } else if ("TOKEN_INVALID_OR_EXPIRED".equals(error)) {
                message = "Session expirée ou token invalide";
            } else if ("USER_DISABLED".equals(error)) {
                message = "Ce compte est désactivé";
            } else {
                error = "AUTHENTICATION_REQUIRED";
                message = "Authentification requise";
            }

                writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, error, message);
        };
    }

    private AccessDeniedHandler accessDeniedHandler() {
        return (request, response, exception) -> writeJson(
            response,
            HttpServletResponse.SC_FORBIDDEN,
            "ACCESS_DENIED",
            "Vous n'avez pas la permission d'accéder à cette ressource");
    }

    private void writeJson(HttpServletResponse response, int status,
                   String error, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":\"error\",\"error\":\""
            + escapeJson(error) + "\",\"message\":\""
            + escapeJson(message) + "\",\"timestamp\":"
            + System.currentTimeMillis() + "}");
        }

        private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // =========
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOrigins(List.of(allowedOrigins.split("\\s*,\\s*")));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS","PATCH"));
        config.setAllowedHeaders(List.of("*"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        // Aucun en-tête CORS pour /internal/** : un navigateur n'a aucune raison d'appeler ces routes.
        return request -> request.getRequestURI().startsWith(request.getContextPath() + "/internal/")
                ? null
                : source.getCorsConfiguration(request);
    }
    @Bean
    public AuthenticationManager
    authenticationManager(AuthenticationConfiguration config) throws Exception
    {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
