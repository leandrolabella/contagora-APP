package br.com.devleo.partecerta.auth;

import br.com.devleo.partecerta.common.text.PersonName;
import br.com.devleo.partecerta.user.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @PersonName String name,
            @NotBlank @Email @Size(max = 254) String email,
            @ValidPassword String password) {}

    /** @param remember "lembrar de mim": continua conectado depois de fechar o navegador (vazio = não) */
    public record LoginRequest(@NotBlank String email, @NotBlank String password, Boolean remember) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword, @ValidPassword String newPassword) {}

    public record MeResponse(Long id, String name, String email, boolean twoFactorEnabled) {

        public static MeResponse from(User user) {
            return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.isTwoFactorEnabled());
        }
    }

    /**
     * Resposta do login (202) quando a conta tem verificação em duas etapas: a senha estava certa, mas falta o
     * código enviado por e-mail. {@code emailHint} mostra o e-mail mascarado (le***@gmail.com).
     */
    public record TwoFactorChallenge(boolean twoFactorRequired, String emailHint) {}

    public record VerifyCodeRequest(
            @NotBlank @Pattern(regexp = "\\s*(\\d\\s*){6}", message = "O código tem 6 números.") String code) {}

    public record ForgotPasswordRequest(@NotBlank @Email @Size(max = 254) String email) {}

    public record ResetPasswordRequest(@NotBlank @Size(max = 100) String token, @ValidPassword String newPassword) {}

    public record DisableTwoFactorRequest(@NotBlank String password) {}

    /** O frontend chama GET /csrf ao abrir para garantir o cookie XSRF-TOKEN antes do primeiro POST. */
    public record CsrfResponse(String headerName, String token) {}
}
