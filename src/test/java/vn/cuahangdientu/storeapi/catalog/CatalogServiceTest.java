package vn.cuahangdientu.storeapi.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.AdminProductSummary;

class CatalogServiceTest {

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

    @ParameterizedTest(name = "GET /api/v1/products sort={0}")
    @MethodSource("productSortOrders")
    void publicProductsReturnSortedPages(String sort, List<Integer> expectedIds) throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MSSQLServer;DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        createSchema(jdbc);
        jdbc.update("""
                INSERT INTO PRD.DanhMuc (MaDanhMuc, TenDanhMuc)
                VALUES (1, 'Danh mục chính'), (2, 'Danh mục khác')
                """);
        jdbc.update("""
                INSERT INTO PRD.SanPham VALUES
                    (1, 'Zebra', 'zebra', NULL, 1, NULL, FALSE, 'DANG_BAN', TRUE, FALSE,
                     TIMESTAMP '2026-01-03 10:00:00'),
                    (2, 'Alpha', 'alpha-2', NULL, 1, NULL, FALSE, 'DANG_BAN', TRUE, FALSE,
                     TIMESTAMP '2026-01-01 10:00:00'),
                    (3, 'Alpha', 'alpha-3', NULL, 1, NULL, FALSE, 'DANG_BAN', TRUE, FALSE,
                     TIMESTAMP '2026-01-01 10:00:00'),
                    (4, 'Bravo', 'bravo', NULL, 1, NULL, FALSE, 'DANG_BAN', TRUE, FALSE,
                     TIMESTAMP '2026-01-03 10:00:00'),
                    (5, 'Other', 'other', NULL, 2, NULL, FALSE, 'DANG_BAN', TRUE, FALSE,
                     TIMESTAMP '2026-01-04 10:00:00')
                """);
        jdbc.update("""
                INSERT INTO PRD.BienTheSanPham (MaBienThe, MaSanPham, GiaKhuyenMai, GiaBan, DaXoa)
                VALUES (1, 1, 40.00, 100.00, FALSE), (2, 2, NULL, 90.00, FALSE),
                       (3, 3, NULL, 70.00, FALSE), (4, 4, NULL, 70.00, FALSE),
                       (5, 5, NULL, 10.00, FALSE)
                """);

        // H2 returns BIGINT from COUNT(*) but does not implement SQL Server's COUNT_BIG(*).
        var namedJdbc = new NamedParameterJdbcTemplate(dataSource) {
            @Override
            public <T> T queryForObject(String sql, SqlParameterSource params, Class<T> type) {
                return super.queryForObject(sql.replace("COUNT_BIG(*)", "COUNT(*)"), params, type);
            }
        };
        CatalogService service = new CatalogService(namedJdbc);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new CatalogController(service)).build();

        if (sort == null) {
            mvc.perform(get("/api/v1/products"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[0].id").value(5))
                    .andExpect(jsonPath("$.totalItems").value(5));
        }

        for (int page = 0; page < 2; page++) {
            var request = get("/api/v1/products")
                    .param("categoryId", "1")
                    .param("page", Integer.toString(page))
                    .param("size", "2");
            if (sort != null) {
                request.param("sort", sort);
            }
            mvc.perform(request)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(2))
                    .andExpect(jsonPath("$.items[0].id").value(expectedIds.get(2 * page).intValue()))
                    .andExpect(jsonPath("$.items[1].id").value(expectedIds.get(2 * page + 1).intValue()))
                    .andExpect(jsonPath("$.page").value(page))
                    .andExpect(jsonPath("$.totalItems").value(4))
                    .andExpect(jsonPath("$.totalPages").value(2));
        }
    }

    private static Stream<Arguments> productSortOrders() {
        return Stream.of(
                Arguments.of("newest", List.of(4, 1, 3, 2)),
                Arguments.of("name", List.of(3, 2, 4, 1)),
                Arguments.of("price_asc", List.of(1, 4, 3, 2)),
                Arguments.of("price_desc", List.of(2, 4, 3, 1)),
                Arguments.of(null, List.of(4, 1, 3, 2)));
    }

    private void createSchema(JdbcTemplate jdbc) {
        jdbc.execute("CREATE SCHEMA PRD");
        jdbc.execute("CREATE SCHEMA INV");
        jdbc.execute("""
                CREATE TABLE PRD.DanhMuc (
                    MaDanhMuc INT PRIMARY KEY,
                    TenDanhMuc VARCHAR(100),
                    DaXoa BOOLEAN DEFAULT FALSE,
                    HienThi BOOLEAN DEFAULT TRUE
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
                    HienThi BOOLEAN DEFAULT TRUE,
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
