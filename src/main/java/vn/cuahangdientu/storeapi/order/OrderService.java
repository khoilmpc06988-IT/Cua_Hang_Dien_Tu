package vn.cuahangdientu.storeapi.order;

import java.sql.CallableStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.CallableStatementCallback;
import org.springframework.jdbc.core.CallableStatementCreator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.cuahangdientu.storeapi.common.ApiException;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.PageResponse;
import vn.cuahangdientu.storeapi.order.OrderDtos.AdminOrderDetail;
import vn.cuahangdientu.storeapi.order.OrderDtos.AdminOrderSummary;
import vn.cuahangdientu.storeapi.order.OrderDtos.OrderDetail;
import vn.cuahangdientu.storeapi.order.OrderDtos.OrderLine;
import vn.cuahangdientu.storeapi.order.OrderDtos.OrderSummary;

@Service
public class OrderService {
    private static final Set<String> ORDER_STATUSES = Set.of(
            "CHO_XAC_NHAN", "DA_XAC_NHAN", "DANG_CHUAN_BI", "DANG_GIAO",
            "DA_GIAO", "DA_HOAN_THANH", "GIAO_THAT_BAI", "DA_HUY");

    private final JdbcTemplate jdbc;

    public OrderService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<OrderSummary> list(long userId, String status) {
        validateStatus(status);
        String sql = """
                SELECT MaDonHang, SoDonHang, TrangThai, TrangThaiThanhToan,
                       PhuongThucThanhToan, TongTien, NgayDat
                FROM ORD.DonHang
                WHERE MaNguoiDung = ? AND DaXoa = 0
                """ + (status == null || status.isBlank() ? "" : " AND TrangThai = ?")
                + " ORDER BY NgayDat DESC, MaDonHang DESC";
        RowMapper<OrderSummary> mapper = (rs, rowNum) -> new OrderSummary(
                rs.getLong("MaDonHang"), rs.getString("SoDonHang"),
                rs.getString("TrangThai"), rs.getString("TrangThaiThanhToan"),
                rs.getString("PhuongThucThanhToan"), rs.getBigDecimal("TongTien"),
                rs.getTimestamp("NgayDat").toLocalDateTime());
        if (status == null || status.isBlank()) {
            return jdbc.query(sql, mapper, userId);
        }
        return jdbc.query(sql, mapper, userId, status);
    }

    public OrderDetail detail(long userId, long orderId) {
        OrderSummary order = findOrder(userId, orderId);
        return new OrderDetail(order, orderLines(orderId));
    }

    public PageResponse<AdminOrderSummary> listAll(int page, int size, String status) {
        validatePaging(page, size);
        validateStatus(status);

        String filter = " WHERE dh.DaXoa = 0";
        List<Object> filterArgs = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            filter += " AND dh.TrangThai = ?";
            filterArgs.add(status);
        }

        Long total = jdbc.queryForObject("""
                SELECT COUNT_BIG(*)
                FROM ORD.DonHang dh
                INNER JOIN USR.NguoiDung nd ON nd.MaNguoiDung = dh.MaNguoiDung
                """ + filter, Long.class, filterArgs.toArray());

        List<Object> pageArgs = new ArrayList<>(filterArgs);
        pageArgs.add((long) page * size);
        pageArgs.add(size);
        List<AdminOrderSummary> orders = jdbc.query("""
                SELECT dh.MaDonHang, dh.SoDonHang, dh.MaNguoiDung,
                       nd.TenDangNhap, nd.Email, dh.TrangThai,
                       dh.TrangThaiThanhToan, dh.PhuongThucThanhToan,
                       dh.TongTien, dh.NgayDat
                FROM ORD.DonHang dh
                INNER JOIN USR.NguoiDung nd ON nd.MaNguoiDung = dh.MaNguoiDung
                """ + filter + "\n" + """
                ORDER BY dh.NgayDat DESC, dh.MaDonHang DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """, OrderService::mapAdminOrder, pageArgs.toArray());

        long totalItems = total == null ? 0 : total;
        return new PageResponse<>(orders, page, size, totalItems,
                (int) Math.ceil((double) totalItems / size));
    }

    public AdminOrderDetail adminDetail(long orderId) {
        List<AdminOrderSummary> orders = jdbc.query("""
                SELECT dh.MaDonHang, dh.SoDonHang, dh.MaNguoiDung,
                       nd.TenDangNhap, nd.Email, dh.TrangThai,
                       dh.TrangThaiThanhToan, dh.PhuongThucThanhToan,
                       dh.TongTien, dh.NgayDat
                FROM ORD.DonHang dh
                INNER JOIN USR.NguoiDung nd ON nd.MaNguoiDung = dh.MaNguoiDung
                WHERE dh.MaDonHang = ? AND dh.DaXoa = 0
                """, OrderService::mapAdminOrder, orderId);
        if (orders.isEmpty()) {
            throw ApiException.notFound("Không tìm thấy đơn hàng.");
        }
        return new AdminOrderDetail(orders.get(0), orderLines(orderId));
    }

    @Transactional
    public void cancel(long userId, long orderId, String reason) {
        String status = jdbc.query("""
                SELECT TrangThai FROM ORD.DonHang WITH (UPDLOCK)
                WHERE MaDonHang = ? AND MaNguoiDung = ? AND DaXoa = 0
                """, rs -> rs.next() ? rs.getString(1) : null, orderId, userId);
        if (status == null) {
            throw ApiException.notFound("Không tìm thấy đơn hàng.");
        }
        if ("DA_HOAN_THANH".equals(status) || "DA_HUY".equals(status)) {
            throw ApiException.badRequest("Đơn hàng không thể hủy ở trạng thái hiện tại.");
        }
        jdbc.execute((CallableStatementCreator) connection -> {
            CallableStatement statement =
                    connection.prepareCall("{call ORD.sp_HuyDonHang(?, ?, ?)}");
            statement.setLong(1, orderId);
            statement.setLong(2, userId);
            statement.setString(3, reason.trim());
            return statement;
        }, (CallableStatementCallback<Boolean>) CallableStatement::execute);
    }

    private OrderSummary findOrder(long userId, long orderId) {
        List<OrderSummary> orders = jdbc.query("""
                SELECT MaDonHang, SoDonHang, TrangThai, TrangThaiThanhToan,
                       PhuongThucThanhToan, TongTien, NgayDat
                FROM ORD.DonHang
                WHERE MaDonHang = ? AND MaNguoiDung = ? AND DaXoa = 0
                """, (rs, rowNum) -> new OrderSummary(
                rs.getLong("MaDonHang"), rs.getString("SoDonHang"),
                rs.getString("TrangThai"), rs.getString("TrangThaiThanhToan"),
                rs.getString("PhuongThucThanhToan"), rs.getBigDecimal("TongTien"),
                rs.getTimestamp("NgayDat").toLocalDateTime()), orderId, userId);
        if (orders.isEmpty()) {
            throw ApiException.notFound("Không tìm thấy đơn hàng.");
        }
        return orders.get(0);
    }

    private List<OrderLine> orderLines(long orderId) {
        return jdbc.query("""
                SELECT MaBienThe, SKU, TenSanPham, TenBienThe,
                       DonGia, SoLuong, GiamGia, ThanhTien
                FROM ORD.ChiTietDonHang
                WHERE MaDonHang = ?
                ORDER BY MaChiTietDonHang
                """, (rs, rowNum) -> new OrderLine(
                (Long) rs.getObject("MaBienThe"), rs.getString("SKU"), rs.getString("TenSanPham"),
                rs.getString("TenBienThe"), rs.getBigDecimal("DonGia"), rs.getInt("SoLuong"),
                rs.getBigDecimal("GiamGia"), rs.getBigDecimal("ThanhTien")), orderId);
    }

    private void validatePaging(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("page phải >= 0 và size phải nằm trong khoảng 1..100.");
        }
    }

    private void validateStatus(String status) {
        if (status != null && !status.isBlank() && !ORDER_STATUSES.contains(status)) {
            throw ApiException.badRequest("Trạng thái đơn hàng không hợp lệ.");
        }
    }

    private static AdminOrderSummary mapAdminOrder(
            java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new AdminOrderSummary(
                rs.getLong("MaDonHang"), rs.getString("SoDonHang"),
                rs.getLong("MaNguoiDung"), rs.getString("TenDangNhap"),
                rs.getString("Email"), rs.getString("TrangThai"),
                rs.getString("TrangThaiThanhToan"), rs.getString("PhuongThucThanhToan"),
                rs.getBigDecimal("TongTien"), rs.getTimestamp("NgayDat").toLocalDateTime());
    }
}
