package vn.cuahangdientu.storeapi.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AdminDtos {
    private AdminDtos() {
    }

    public record CreateAdminRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 12, max = 72) String password) {
        @Override
        public String toString() {
            return "CreateAdminRequest";
        }
    }

    public record AdminAccount(long userId, String username, String email, List<String> roles) {
    }
}
