package mg.lagrace.api.clientauth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClientAuthEmailRequest(@NotBlank @Email @Size(max = 255) String email) {
    public ClientAuthEmailRequest {
        email = email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public String toString() {
        return "ClientAuthEmailRequest[email=<redacted>]";
    }
}
