package vn.cuahangdientu.storeapi.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import java.util.List;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.AdminProductSummary;

class CatalogServiceTest {

    @Test
    void filtersAndPaginatesPublicProductsWithStableOrdering() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MSSQLServer;DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        createSchema(jdbc);
        jdbc.update("INSERT INTO PRD.DanhMuc (MaDanhMuc, TenDanhMuc) VALUES (1, 'Phones'), (2, 'Other')");
        jdbc.update("INSERT INTO PRD.ThuongHieu VALUES (1, 'Brand')");
        jdbc.update("""
                INSERT INTO PRD.SanPham (MaSanPham, TenSanPham, MaDanhMuc, MaThuongHieu,
                    HienThi, DaXoa, TrangThai, NgayTao)
                VALUES (1, 'Phone', 1, 1, TRUE, FALSE, 'DANG_BAN', TIMESTAMP '2026-01-01 10:00:00'),
                       (2, 'Phone', 1, 1, TRUE, FALSE, 'DANG_BAN', TIMESTAMP '2026-01-01 10:00:00'),
                       (3, 'Other', 2, NULL, TRUE, FALSE, 'DANG_BAN', TIMESTAMP '2026-01-01 10:00:00')
                """);

        var namedJdbc = spy(new NamedParameterJdbcTemplate(dataSource));
        // H2 does not implement SQL Server's COUNT_BIG aggregate.
        doReturn(2L).when(namedJdbc).queryForObject(
                startsWith("SELECT COUNT_BIG(*)"), any(SqlParameterSource.class), eq(Long.class));
        CatalogService service = new CatalogService(namedJdbc);
        var firstPage = service.products(0, 1, 1, null, null, null, null, "name");
        var secondPage = service.products(1, 1, null, 1, null, null, null, "name");

        assertEquals(2, firstPage.items().getFirst().id());
        assertEquals(1, secondPage.items().getFirst().id());
    }

    @Test
    void allProductsForAdminIncludesHiddenAndSoftDeletedProducts() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MSSQLServer;DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        createSchema(jdbc);
        jdbc.update("INSERT INTO PRD.DanhMuc (MaDanhMuc, TenDanhMuc) VALUES (1, 'Danh mục')");
        jdbc.update("INSERT INTO PRD.ThuongHieu VALUES (1, 'Thương hiệu')");
        jdbc.update("""
                INSERT INTO PRD.SanPham VALUES
                    (1, 'Sản phẩm hiển thị', 'san-pham-1', 'Mô tả', 1, 1, TRUE,
                     'DANG_BAN', TRUE, FALSE, TIMESTAMP '2026-01-01 10:00:00'),
                    (2, 'Sản phẩm ẩn', 'san-pham-2', 'Mô tả', 1, 1, FALSE,
                     'NGUNG_BAN', FALSE, FALSE, TIMESTAMP '2026-01-02 10:00:00'),
                    (3, 'Sản phẩm đã xóa', 'san-pham-3', 'Mô tả', 1, 1, FALSE,
                     'DA_NGUNG', TRUE, TRUE, TIMESTAMP '2026-01-03 10:00:00')
                """);
        jdbc.update("""
                INSERT INTO PRD.BienTheSanPham (MaBienThe, MaSanPham, GiaKhuyenMai, GiaBan, DaXoa)
                VALUES (1, 1, 90.00, 100.00, FALSE)
                """);
        jdbc.update("INSERT INTO INV.Kho VALUES (1, FALSE, TRUE)");
        jdbc.update("INSERT INTO INV.TonKho VALUES (1, 1, 10, 2)");

        CatalogService service = new CatalogService(new NamedParameterJdbcTemplate(dataSource));

        List<AdminProductSummary> products = service.allProductsForAdmin();

        assertEquals(3, products.size());
        assertEquals(3, products.get(0).id());
        assertTrue(products.get(0).deleted());
        assertEquals(2, products.get(1).id());
        assertFalse(products.get(1).visible());
        assertEquals(1, products.get(2).id());
        assertEquals(90.00, products.get(2).priceFrom().doubleValue());
        assertEquals(90.00, products.get(2).priceTo().doubleValue());
        assertEquals(8, products.get(2).availableQuantity());
    }

    private void createSchema(JdbcTemplate jdbc) {
        jdbc.execute("CREATE SCHEMA PRD");
        jdbc.execute("CREATE SCHEMA INV");
        jdbc.execute("""
                CREATE TABLE PRD.DanhMuc (
                    MaDanhMuc INT PRIMARY KEY,
                    TenDanhMuc VARCHAR(100),
                    HienThi BIT DEFAULT TRUE,
                    DaXoa BIT DEFAULT FALSE
                )
                """);
        jdbc.execute("""
                CREATE TABLE PRD.ThuongHieu (
                    MaThuongHieu INT PRIMARY KEY,
                    TenThuongHieu VARCHAR(100)
                )
                """);
        jdbc.execute("""
                CREATE TABLE PRD.SanPham (
                    MaSanPham BIGINT PRIMARY KEY,
                    TenSanPham VARCHAR(100),
                    DuongDan VARCHAR(100),
                    MoTaNgan VARCHAR(200),
                    MaDanhMuc INT,
                    MaThuongHieu INT,
                    NoiBat BOOLEAN,
                    TrangThai VARCHAR(32),
                    HienThi BOOLEAN,
                    DaXoa BOOLEAN,
                    NgayTao TIMESTAMP
                )
                """);
        jdbc.execute("""
                CREATE TABLE PRD.BienTheSanPham (
                    MaBienThe BIGINT PRIMARY KEY,
                    MaSanPham BIGINT,
                    GiaKhuyenMai DECIMAL(18, 2),
                    GiaBan DECIMAL(18, 2),
                    DaXoa BOOLEAN,
                    HienThi BIT DEFAULT TRUE,
                    TrangThai VARCHAR(32) DEFAULT 'DANG_BAN'
                )
                """);
        jdbc.execute("""
                CREATE TABLE INV.TonKho (
                    MaBienThe BIGINT,
                    MaKho INT,
                    SoLuongTon INT,
                    SoLuongDat INT
                )
                """);
        jdbc.execute("""
                CREATE TABLE INV.Kho (
                    MaKho INT,
                    DaXoa BOOLEAN,
                    HienThi BOOLEAN
                )
                """);
    }
}
