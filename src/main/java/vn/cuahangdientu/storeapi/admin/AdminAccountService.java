package vn.cuahangdientu.storeapi.admin;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.cuahangdientu.storeapi.admin.AdminDtos.AdminAccount;
import vn.cuahangdientu.storeapi.admin.AdminDtos.CreateAdminRequest;
import vn.cuahangdientu.storeapi.auth.AuthDtos.Account;
import vn.cuahangdientu.storeapi.auth.AuthDtos.AuthResponse;
import vn.cuahangdientu.storeapi.common.ApiException;
import vn.cuahangdientu.storeapi.security.JwtService;
import vn.cuahangdientu.storeapi.security.UserPrincipal;

@Service
public class AdminAccountService {
    private static final String ADMIN_ROLE = "ADMIN";

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String bootstrapToken;
    private final long expirationMinutes;

    public AdminAccountService(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${app.admin.bootstrap-token:}") String bootstrapToken,
            @Value("${app.jwt.expiration-minutes}") long expirationMinutes) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.bootstrapToken = bootstrapToken;
        this.expirationMinutes = expirationMinutes;
    }

    @Transactional
    public AuthResponse bootstrap(CreateAdminRequest request, String suppliedToken) {
        verifyBootstrapToken(suppliedToken);

        Integer adminRoleId = lockAdminRole();
        if (adminRoleId == null) {
            throw new IllegalStateException(
                    "ADMIN role is missing; run the database role seed script first.");
        }
        Integer existingAdmins = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM USR.NguoiDung_VaiTro ndvt
                INNER JOIN USR.NguoiDung nd ON nd.MaNguoiDung = ndvt.MaNguoiDung
                WHERE ndvt.MaVaiTro = ? AND nd.DaKichHoat = 1 AND nd.DaXoa = 0
                """, Integer.class, adminRoleId);
        if (existingAdmins != null && existingAdmins > 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Admin đã được khởi tạo. Hãy đăng nhập bằng tài khoản admin hiện có.");
        }

        AdminAccount account = createAccount(request, adminRoleId);
        UserPrincipal principal = new UserPrincipal(
                account.userId(), account.username(), account.roles());
        return new AuthResponse(jwtService.issueToken(principal), "Bearer",
                expirationMinutes * 60,
                new Account(account.userId(), account.username(),
                        account.email(), account.roles()));
    }

    @Transactional
    public AdminAccount createByAdmin(CreateAdminRequest request) {
        Integer adminRoleId = findAdminRole();
        if (adminRoleId == null) {
            throw new IllegalStateException(
                    "ADMIN role is missing; run the database role seed script first.");
        }
        return createAccount(request, adminRoleId);
    }

    private void verifyBootstrapToken(String suppliedToken) {
        if (bootstrapToken.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Tạo admin ban đầu chưa được bật. Hãy cấu hình ADMIN_BOOTSTRAP_TOKEN.");
        }
        if (suppliedToken == null || !MessageDigest.isEqual(
                bootstrapToken.getBytes(StandardCharsets.UTF_8),
                suppliedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Bootstrap token không hợp lệ.");
        }
    }

    private Integer lockAdminRole() {
        List<Integer> roleIds = jdbc.query("""
                SELECT MaVaiTro
                FROM USR.VaiTro WITH (UPDLOCK, HOLDLOCK)
                WHERE TenVaiTro = 'ADMIN' AND DaXoa = 0
                """, (rs, rowNum) -> rs.getInt("MaVaiTro"));
        return roleIds.isEmpty() ? null : roleIds.get(0);
    }

    private Integer findAdminRole() {
        List<Integer> roleIds = jdbc.query("""
                SELECT MaVaiTro
                FROM USR.VaiTro
                WHERE TenVaiTro = 'ADMIN' AND DaXoa = 0
                """, (rs, rowNum) -> rs.getInt("MaVaiTro"));
        return roleIds.isEmpty() ? null : roleIds.get(0);
    }

    private AdminAccount createAccount(CreateAdminRequest request, int adminRoleId) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("Mật khẩu không được vượt quá 72 byte UTF-8.");
        }

        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String passwordHash = passwordEncoder.encode(request.password());
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("""
                    INSERT INTO USR.NguoiDung
                        (TenDangNhap, Email, MatKhauMaHoa, DaKichHoat, DaXacThuc)
                    VALUES (?, ?, ?, 1, 1)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, username);
            statement.setString(2, email);
            statement.setString(3, passwordHash);
            return statement;
        }, keyHolder);

        Number generatedId = keyHolder.getKey();
        if (generatedId == null) {
            throw new IllegalStateException("SQL Server did not return the new user ID.");
        }
        long userId = generatedId.longValue();
        jdbc.update("""
                INSERT INTO USR.NguoiDung_VaiTro (MaNguoiDung, MaVaiTro)
                VALUES (?, ?)
                """, userId, adminRoleId);
        return new AdminAccount(userId, username, email, List.of(ADMIN_ROLE));
    }
}
