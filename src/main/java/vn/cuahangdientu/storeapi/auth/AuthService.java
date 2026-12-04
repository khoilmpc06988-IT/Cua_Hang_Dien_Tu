package vn.cuahangdientu.storeapi.auth;

import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.cuahangdientu.storeapi.auth.AuthDtos.Account;
import vn.cuahangdientu.storeapi.auth.AuthDtos.AuthResponse;
import vn.cuahangdientu.storeapi.auth.AuthDtos.LoginRequest;
import vn.cuahangdientu.storeapi.auth.AuthDtos.RegisterRequest;
import vn.cuahangdientu.storeapi.common.ApiException;
import vn.cuahangdientu.storeapi.security.JwtService;
import vn.cuahangdientu.storeapi.security.UserPrincipal;

@Service
public class AuthService {
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final long expirationMinutes;

    private final RowMapper<UserRow> userRowMapper = (rs, rowNum) -> new UserRow(
            rs.getLong("MaNguoiDung"),
            rs.getString("TenDangNhap"),
            rs.getString("Email"),
            rs.getString("MatKhauMaHoa"));

    public AuthService(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${app.jwt.expiration-minutes}") long expirationMinutes) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.expirationMinutes = expirationMinutes;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("Mật khẩu không được vượt quá 72 byte UTF-8.");
        }
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String passwordHash = passwordEncoder.encode(request.password());
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            var statement = connection.prepareStatement("""
                    INSERT INTO USR.NguoiDung
                        (TenDangNhap, Email, MatKhauMaHoa, DaKichHoat, DaXacThuc)
                    VALUES (?, ?, ?, 1, 0)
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

        int roleRows = jdbcTemplate.update("""
                INSERT INTO USR.NguoiDung_VaiTro (MaNguoiDung, MaVaiTro)
                SELECT ?, MaVaiTro
                FROM USR.VaiTro
                WHERE TenVaiTro = 'KHACH_HANG' AND DaXoa = 0
                """, userId);
        if (roleRows != 1) {
            throw new IllegalStateException(
                    "Required KHACH_HANG role is missing; run the database seed script.");
        }

        return response(new UserPrincipal(userId, username, List.of("KHACH_HANG")), email);
    }

    public AuthResponse login(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Invalid credentials.");
        }
        String identifier = request.usernameOrEmail().trim();
        String email = identifier.toLowerCase(Locale.ROOT);
        UserRow user;
        try {
            user = jdbcTemplate.queryForObject("""
                    SELECT TOP (1) MaNguoiDung, TenDangNhap, Email, MatKhauMaHoa
                    FROM USR.NguoiDung
                    WHERE (TenDangNhap = ? OR Email = ?)
                      AND DaKichHoat = 1 AND DaXoa = 0
                    ORDER BY CASE WHEN Email = ? THEN 0 ELSE 1 END
                    """, userRowMapper, identifier, email, email);
        } catch (EmptyResultDataAccessException exception) {
            throw new BadCredentialsException("Invalid credentials.");
        }

        if (!passwordEncoder.matches(request.password(), user.passwordHash())) {
            throw new BadCredentialsException("Invalid credentials.");
        }

        List<String> roles = jdbcTemplate.queryForList("""
                SELECT vt.TenVaiTro
                FROM USR.NguoiDung_VaiTro ndvt
                INNER JOIN USR.VaiTro vt ON vt.MaVaiTro = ndvt.MaVaiTro
                WHERE ndvt.MaNguoiDung = ? AND vt.DaXoa = 0
                """, String.class, user.userId());
        UserPrincipal principal = new UserPrincipal(user.userId(), user.username(), roles);
        return response(principal, user.email());
    }

    private AuthResponse response(UserPrincipal principal, String email) {
        return new AuthResponse(jwtService.issueToken(principal), "Bearer",
                expirationMinutes * 60,
                new Account(principal.userId(), principal.username(), email, principal.roles()));
    }

    private record UserRow(long userId, String username, String email, String passwordHash) {
    }
}
