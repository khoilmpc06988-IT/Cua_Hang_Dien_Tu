package vn.cuahangdientu.storeapi.cart;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.CallableStatementCallback;
import org.springframework.jdbc.core.CallableStatementCreator;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.cuahangdientu.storeapi.cart.CartDtos.CartItem;
import vn.cuahangdientu.storeapi.cart.CartDtos.CartResponse;
import vn.cuahangdientu.storeapi.common.ApiException;

@Service
public class CartService {
    private final JdbcTemplate jdbc;

    public CartService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public CartResponse getCart(long userId) {
        Long cartId = findActiveCart(userId);
        if (cartId == null) {
            return new CartResponse(null, List.of(), BigDecimal.ZERO, 0);
        }
        return loadCart(userId, cartId);
    }

    @Transactional
    public CartResponse addItem(long userId, long variantId, int quantity) {
        if (quantity < 1) {
            throw ApiException.badRequest("Số lượng phải lớn hơn 0.");
        }
        lockCartOwner(userId);
        boolean availableVariant = jdbc.query("""
                SELECT 1
                FROM PRD.BienTheSanPham bt
                INNER JOIN PRD.SanPham sp ON sp.MaSanPham = bt.MaSanPham
                WHERE bt.MaBienThe = ? AND bt.DaXoa = 0 AND bt.HienThi = 1
                  AND bt.TrangThai = 'DANG_BAN'
                  AND sp.DaXoa = 0 AND sp.HienThi = 1 AND sp.TrangThai = 'DANG_BAN'
                """, (ResultSetExtractor<Boolean>) rs -> rs.next(), variantId);
        if (!availableVariant) {
            throw ApiException.notFound("Không tìm thấy biến thể sản phẩm đang bán.");
        }
        jdbc.execute((CallableStatementCreator) connection -> {
            CallableStatement statement =
                    connection.prepareCall("{call USR.sp_ThemVaoGioHang(?, ?, ?)}");
            statement.setLong(1, userId);
            statement.setLong(2, variantId);
            statement.setInt(3, quantity);
            return statement;
        }, (CallableStatementCallback<Boolean>) CallableStatement::execute);
        return loadCart(userId, requireActiveCart(userId));
    }

    @Transactional
    public CartResponse updateItem(long userId, long variantId, int quantity) {
        if (quantity < 1) {
            throw ApiException.badRequest("Số lượng phải lớn hơn 0.");
        }
        lockCartOwner(userId);
        long cartId = requireActiveCart(userId);
        jdbc.execute((CallableStatementCreator) connection -> {
            CallableStatement statement =
                    connection.prepareCall("{call USR.sp_CapNhatSoLuongGioHang(?, ?, ?)}");
            statement.setLong(1, cartId);
            statement.setLong(2, variantId);
            statement.setInt(3, quantity);
            return statement;
        }, (CallableStatementCallback<Boolean>) CallableStatement::execute);
        return loadCart(userId, cartId);
    }

    @Transactional
    public CartResponse removeItem(long userId, long variantId) {
        lockCartOwner(userId);
        long cartId = requireActiveCart(userId);
        jdbc.execute((CallableStatementCreator) connection -> {
            CallableStatement statement =
                    connection.prepareCall("{call USR.sp_XoaKhoiGioHang(?, ?)}");
            statement.setLong(1, cartId);
            statement.setLong(2, variantId);
            return statement;
        }, (CallableStatementCallback<Boolean>) CallableStatement::execute);
        return loadCart(userId, cartId);
    }

    private CartResponse loadCart(long userId, long cartId) {
        List<CartItem> items = jdbc.query("""
                SELECT ct.MaBienThe, bt.SKU, sp.MaSanPham, sp.TenSanPham,
                       bt.TenBienThe, ct.SoLuong, ct.DonGia,
                       CONVERT(DECIMAL(18,2), ct.SoLuong * ct.DonGia) AS ThanhTien
                FROM USR.GioHang gh
                INNER JOIN USR.ChiTietGioHang ct ON ct.MaGioHang = gh.MaGioHang
                INNER JOIN PRD.BienTheSanPham bt ON bt.MaBienThe = ct.MaBienThe
                INNER JOIN PRD.SanPham sp ON sp.MaSanPham = bt.MaSanPham
                WHERE gh.MaGioHang = ? AND gh.MaNguoiDung = ?
                ORDER BY ct.MaChiTietGioHang
                """, (rs, rowNum) -> new CartItem(
                rs.getLong("MaBienThe"), rs.getString("SKU"), rs.getLong("MaSanPham"),
                rs.getString("TenSanPham"), rs.getString("TenBienThe"), rs.getInt("SoLuong"),
                rs.getBigDecimal("DonGia"), rs.getBigDecimal("ThanhTien")), cartId, userId);
        BigDecimal total = items.stream()
                .map(CartItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int quantity = items.stream().mapToInt(CartItem::quantity).sum();
        return new CartResponse(cartId, items, total, quantity);
    }

    private Long findActiveCart(long userId) {
        List<Long> ids = jdbc.query("""
                SELECT TOP (1) MaGioHang FROM USR.GioHang
                WHERE MaNguoiDung = ? AND TrangThai = 'HOAT_DONG'
                ORDER BY MaGioHang DESC
                """, (rs, rowNum) -> rs.getLong(1), userId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private long requireActiveCart(long userId) {
        Long cartId = findActiveCart(userId);
        if (cartId == null) {
            throw ApiException.notFound("Giỏ hàng đang hoạt động không tồn tại.");
        }
        return cartId;
    }

    private void lockCartOwner(long userId) {
        // Serialize cart mutations even when the user has no active cart yet.
        boolean active = jdbc.query("""
                SELECT 1 FROM USR.NguoiDung WITH (UPDLOCK)
                WHERE MaNguoiDung = ? AND DaKichHoat = 1 AND DaXoa = 0
                """, (ResultSetExtractor<Boolean>) rs -> rs.next(), userId);
        if (!active) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Tài khoản không còn hoạt động.");
        }
    }
}
