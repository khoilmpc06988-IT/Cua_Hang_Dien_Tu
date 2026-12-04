package vn.cuahangdientu.storeapi.admin;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.cuahangdientu.storeapi.admin.AdminDtos.AdminAccount;
import vn.cuahangdientu.storeapi.admin.AdminDtos.CreateAdminRequest;
import vn.cuahangdientu.storeapi.auth.AuthDtos.AuthResponse;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminAccountController {
    private final AdminAccountService adminAccountService;

    public AdminAccountController(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @PostMapping("/bootstrap")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse bootstrap(
            @Valid @RequestBody CreateAdminRequest request,
            @RequestHeader(value = "X-Admin-Bootstrap-Token", required = false) String token) {
        return adminAccountService.bootstrap(request, token);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminAccount createAdmin(@Valid @RequestBody CreateAdminRequest request) {
        return adminAccountService.createByAdmin(request);
    }
}
