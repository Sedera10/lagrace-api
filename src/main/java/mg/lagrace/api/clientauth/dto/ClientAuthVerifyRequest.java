package mg.lagrace.api.clientauth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClientAuthVerifyRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Pattern(regexp = "\\d{6}") String code) {
    public ClientAuthVerifyRequest {
        email = email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
        code = code == null ? null : code.trim();
    }

    @Override
    public String toString() {
        return "ClientAuthVerifyRequest[email=<redacted>, code=<redacted>]";
    }
}
