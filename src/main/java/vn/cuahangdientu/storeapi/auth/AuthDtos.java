package vn.cuahangdientu.storeapi.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 72) String password) {
        @Override
        public String toString() {
            return "RegisterRequest";
        }
    }

    public record LoginRequest(@NotBlank String usernameOrEmail, @NotBlank String password) {
        @Override
        public String toString() {
            return "LoginRequest";
        }
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds,
                               Account account) {
        @Override
        public String toString() {
            return "AuthResponse";
        }
    }

    public record Account(long userId, String username, String email, List<String> roles) {
    }
}
