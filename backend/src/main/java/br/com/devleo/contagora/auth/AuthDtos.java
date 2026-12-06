package br.com.devleo.contagora.auth;

import br.com.devleo.contagora.security.AuthenticatedUser;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @ValidPassword String password) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword, @ValidPassword String newPassword) {}

    public record MeResponse(Long id, String name, String email) {

        public static MeResponse from(AuthenticatedUser user) {
            return new MeResponse(user.id(), user.name(), user.email());
        }
    }

    /** O frontend chama GET /csrf ao abrir para garantir o cookie XSRF-TOKEN antes do primeiro POST. */
    public record CsrfResponse(String headerName, String token) {}
}
