package vn.cuahangdientu.storeapi.catalog;

import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.AdminProductSummary;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.Brand;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.Category;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.PageResponse;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.ProductDetail;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.ProductImage;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.ProductSummary;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.ProductVariant;
import vn.cuahangdientu.storeapi.common.ApiException;

@Service
public class CatalogService {
    private static final String PRODUCT_FROM = """
            FROM PRD.SanPham sp
            INNER JOIN PRD.DanhMuc dm ON dm.MaDanhMuc = sp.MaDanhMuc
            """;

    private static final String PRODUCT_FILTER = """
            WHERE sp.DaXoa = 0 AND sp.HienThi = 1 AND sp.TrangThai = 'DANG_BAN'
              AND dm.DaXoa = 0 AND dm.HienThi = 1
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public CatalogService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Category> categories() {
        return jdbc.query("""
                SELECT MaDanhMuc, MaDanhMucCha, TenDanhMuc, DuongDan, MoTa,
                       AnhDanhMuc, ThuTuHienThi
                FROM PRD.DanhMuc
                WHERE DaXoa = 0 AND HienThi = 1
                ORDER BY ThuTuHienThi, TenDanhMuc
                """, (rs, rowNum) -> new Category(
                rs.getInt("MaDanhMuc"),
                (Integer) rs.getObject("MaDanhMucCha"),
                rs.getString("TenDanhMuc"),
                rs.getString("DuongDan"),
                rs.getString("MoTa"),
                rs.getString("AnhDanhMuc"),
                rs.getInt("ThuTuHienThi")));
    }

    public List<Brand> brands() {
        return jdbc.query("""
                SELECT MaThuongHieu, TenThuongHieu, DuongDan, MoTa, Logo
                FROM PRD.ThuongHieu
                WHERE DaXoa = 0 AND HienThi = 1
                ORDER BY ThuTuHienThi, TenThuongHieu
                """, (rs, rowNum) -> new Brand(
                rs.getInt("MaThuongHieu"), rs.getString("TenThuongHieu"),
                rs.getString("DuongDan"), rs.getString("MoTa"), rs.getString("Logo")));
    }

    public List<AdminProductSummary> allProductsForAdmin() {
        return jdbc.query("""
                SELECT sp.MaSanPham, sp.TenSanPham, sp.DuongDan, sp.MoTaNgan,
                       dm.TenDanhMuc, th.TenThuongHieu,
                       MIN(CASE WHEN bt.GiaKhuyenMai IS NOT NULL AND bt.GiaKhuyenMai < bt.GiaBan
                                THEN bt.GiaKhuyenMai ELSE bt.GiaBan END) AS minPrice,
                       MAX(CASE WHEN bt.GiaKhuyenMai IS NOT NULL AND bt.GiaKhuyenMai < bt.GiaBan
                                THEN bt.GiaKhuyenMai ELSE bt.GiaBan END) AS maxPrice,
                       COALESCE(SUM(CASE WHEN k.MaKho IS NOT NULL
                                         THEN tk.SoLuongTon - tk.SoLuongDat ELSE 0 END), 0)
                           AS availableQuantity,
                       sp.NoiBat, sp.TrangThai, sp.HienThi, sp.DaXoa
                FROM PRD.SanPham sp
                LEFT JOIN PRD.DanhMuc dm ON dm.MaDanhMuc = sp.MaDanhMuc
                LEFT JOIN PRD.ThuongHieu th ON th.MaThuongHieu = sp.MaThuongHieu
                LEFT JOIN PRD.BienTheSanPham bt
                    ON bt.MaSanPham = sp.MaSanPham AND bt.DaXoa = 0
                LEFT JOIN INV.TonKho tk ON tk.MaBienThe = bt.MaBienThe
                LEFT JOIN INV.Kho k ON k.MaKho = tk.MaKho AND k.DaXoa = 0 AND k.HienThi = 1
                GROUP BY sp.MaSanPham, sp.TenSanPham, sp.DuongDan, sp.MoTaNgan,
                         dm.TenDanhMuc, th.TenThuongHieu, sp.NoiBat, sp.TrangThai,
                         sp.HienThi, sp.DaXoa, sp.NgayTao
                ORDER BY sp.NgayTao DESC, sp.MaSanPham DESC
                """, (rs, rowNum) -> new AdminProductSummary(
                rs.getLong("MaSanPham"),
                rs.getString("TenSanPham"),
                rs.getString("DuongDan"),
                rs.getString("MoTaNgan"),
                rs.getString("TenDanhMuc"),
                rs.getString("TenThuongHieu"),
                rs.getBigDecimal("minPrice"),
                rs.getBigDecimal("maxPrice"),
                rs.getInt("availableQuantity"),
                rs.getBoolean("NoiBat"),
                rs.getString("TrangThai"),
                rs.getBoolean("HienThi"),
                rs.getBoolean("DaXoa")));
    }

    public PageResponse<ProductSummary> products(
            int page, int size, Integer categoryId, Integer brandId, String query,
            java.math.BigDecimal minPrice, java.math.BigDecimal maxPrice, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("page phải >= 0 và size phải nằm trong khoảng 1..100.");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw ApiException.badRequest("minPrice không được lớn hơn maxPrice.");
        }

        if ((minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)) {
            throw ApiException.badRequest("Giá lọc không được âm.");
        }
        MapSqlParameterSource params = new MapSqlParameterSource();
        String orderBy = switch (sort == null ? "newest" : sort) {
            case "price_asc" -> "minPrice ASC, sp.MaSanPham DESC";
            case "price_desc" -> "minPrice DESC, sp.MaSanPham DESC";
            case "name" -> "sp.TenSanPham ASC, sp.MaSanPham DESC";
            case "newest" -> "sp.NgayTao DESC, sp.MaSanPham DESC";
            default -> throw ApiException.badRequest(
                    "sort hỗ trợ: newest, name, price_asc, price_desc.");
        };
        String filters = productFilters(params, categoryId, brandId, query, minPrice, maxPrice);
        Long total = jdbc.queryForObject(
                "SELECT COUNT_BIG(*) " + PRODUCT_FROM + filters, params, Long.class);
        String sql = """
                SELECT sp.MaSanPham, sp.TenSanPham, sp.DuongDan, sp.MoTaNgan,
                       dm.TenDanhMuc, th.TenThuongHieu,
                       MIN(CASE WHEN bt.GiaKhuyenMai IS NOT NULL AND bt.GiaKhuyenMai < bt.GiaBan
                                THEN bt.GiaKhuyenMai ELSE bt.GiaBan END) AS minPrice,
                       MAX(CASE WHEN bt.GiaKhuyenMai IS NOT NULL AND bt.GiaKhuyenMai < bt.GiaBan
                                THEN bt.GiaKhuyenMai ELSE bt.GiaBan END) AS maxPrice,
                       COALESCE(SUM(CASE WHEN k.MaKho IS NOT NULL
                                         THEN tk.SoLuongTon - tk.SoLuongDat ELSE 0 END), 0)
                           AS availableQuantity,
                       sp.NoiBat
                """ + PRODUCT_FROM + """
                LEFT JOIN PRD.ThuongHieu th ON th.MaThuongHieu = sp.MaThuongHieu
                LEFT JOIN PRD.BienTheSanPham bt
                    ON bt.MaSanPham = sp.MaSanPham AND bt.DaXoa = 0 AND bt.HienThi = 1
                       AND bt.TrangThai = 'DANG_BAN'
                LEFT JOIN INV.TonKho tk ON tk.MaBienThe = bt.MaBienThe
                LEFT JOIN INV.Kho k ON k.MaKho = tk.MaKho AND k.DaXoa = 0 AND k.HienThi = 1
                """ + filters + "\n" + """
                GROUP BY sp.MaSanPham, sp.TenSanPham, sp.DuongDan, sp.MoTaNgan,
                         dm.TenDanhMuc, th.TenThuongHieu, sp.NoiBat, sp.NgayTao
                ORDER BY %s
                OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY
                """.formatted(orderBy);
        params.addValue("offset", (long) page * size).addValue("size", size);

        List<ProductSummary> items = jdbc.query(sql, params, (rs, rowNum) -> new ProductSummary(
                rs.getLong("MaSanPham"),
                rs.getString("TenSanPham"),
                rs.getString("DuongDan"),
                rs.getString("MoTaNgan"),
                rs.getString("TenDanhMuc"),
                rs.getString("TenThuongHieu"),
                rs.getBigDecimal("minPrice"),
                rs.getBigDecimal("maxPrice"),
                rs.getInt("availableQuantity"),
                rs.getBoolean("NoiBat")));
        long totalItems = total == null ? 0 : total;
        return new PageResponse<>(items, page, size, totalItems,
                (int) Math.ceil((double) totalItems / size));
    }

    private String productFilters(
            MapSqlParameterSource params, Integer categoryId, Integer brandId, String query,
            java.math.BigDecimal minPrice, java.math.BigDecimal maxPrice) {
        StringBuilder filters = new StringBuilder(PRODUCT_FILTER);
        if (categoryId != null) {
            filters.append(" AND sp.MaDanhMuc = :categoryId");
            params.addValue("categoryId", categoryId);
        }
        if (brandId != null) {
            filters.append(" AND sp.MaThuongHieu = :brandId");
            params.addValue("brandId", brandId);
        }
        if (query != null && !query.isBlank()) {
            filters.append(" AND (sp.TenSanPham LIKE :query OR sp.MaSanPhamCode LIKE :query)");
            params.addValue("query", "%" + query.trim() + "%");
        }
        if (minPrice != null || maxPrice != null) {
            filters.append("""
                     AND EXISTS (
                        SELECT 1 FROM PRD.BienTheSanPham b
                        WHERE b.MaSanPham = sp.MaSanPham AND b.DaXoa = 0
                          AND b.HienThi = 1 AND b.TrangThai = 'DANG_BAN'
                    """);
            if (minPrice != null) {
                filters.append("""
                          AND CASE WHEN b.GiaKhuyenMai IS NOT NULL AND b.GiaKhuyenMai < b.GiaBan
                                   THEN b.GiaKhuyenMai ELSE b.GiaBan END >= :minPrice
                        """);
                params.addValue("minPrice", minPrice);
            }
            if (maxPrice != null) {
                filters.append("""
                          AND CASE WHEN b.GiaKhuyenMai IS NOT NULL AND b.GiaKhuyenMai < b.GiaBan
                                   THEN b.GiaKhuyenMai ELSE b.GiaBan END <= :maxPrice
                        """);
                params.addValue("maxPrice", maxPrice);
            }
            filters.append(" )");
        }
        return filters.toString();
    }

    public ProductDetail product(long productId) {
        List<ProductDetail> products = jdbc.getJdbcOperations().query("""
                SELECT sp.MaSanPham, sp.TenSanPham, sp.DuongDan, sp.MoTaNgan,
                       sp.MoTaChiTiet, sp.ThongSoKyThuat, sp.BaoHanhThang,
                       dm.TenDanhMuc, th.TenThuongHieu
                FROM PRD.SanPham sp
                INNER JOIN PRD.DanhMuc dm ON dm.MaDanhMuc = sp.MaDanhMuc
                LEFT JOIN PRD.ThuongHieu th ON th.MaThuongHieu = sp.MaThuongHieu
                WHERE sp.MaSanPham = ? AND sp.DaXoa = 0 AND sp.HienThi = 1
                  AND sp.TrangThai = 'DANG_BAN' AND dm.DaXoa = 0 AND dm.HienThi = 1
                """, (rs, rowNum) -> new ProductDetail(
                rs.getLong("MaSanPham"), rs.getString("TenSanPham"), rs.getString("DuongDan"),
                rs.getString("MoTaNgan"), rs.getString("MoTaChiTiet"),
                rs.getString("ThongSoKyThuat"), (Integer) rs.getObject("BaoHanhThang"),
                rs.getString("TenDanhMuc"), rs.getString("TenThuongHieu"),
                List.of(), List.of()), productId);
        if (products.isEmpty()) {
            throw ApiException.notFound("Không tìm thấy sản phẩm.");
        }

        List<ProductVariant> variants = jdbc.getJdbcOperations().query("""
                SELECT MaBienThe, SKU, TenBienThe, GiaBan, GiaKhuyenMai,
                       CASE WHEN GiaKhuyenMai IS NOT NULL AND GiaKhuyenMai < GiaBan
                            THEN GiaKhuyenMai ELSE GiaBan END AS GiaHienTai,
                       TrangThai
                FROM PRD.BienTheSanPham
                WHERE MaSanPham = ? AND DaXoa = 0 AND HienThi = 1
                  AND TrangThai = 'DANG_BAN'
                ORDER BY MaBienThe
                """, (rs, rowNum) -> new ProductVariant(
                rs.getLong("MaBienThe"), rs.getString("SKU"), rs.getString("TenBienThe"),
                rs.getBigDecimal("GiaBan"), rs.getBigDecimal("GiaKhuyenMai"),
                rs.getBigDecimal("GiaHienTai"), rs.getString("TrangThai")), productId);
        List<ProductImage> images = jdbc.getJdbcOperations().query("""
                SELECT MaHinhAnh, DuongDanHinhAnh, MoTa, LaAnhChinh, ThuTuHienThi
                FROM PRD.HinhAnhSanPham
                WHERE MaSanPham = ? AND DaXoa = 0
                ORDER BY LaAnhChinh DESC, ThuTuHienThi, MaHinhAnh
                """, (rs, rowNum) -> new ProductImage(
                rs.getLong("MaHinhAnh"), rs.getString("DuongDanHinhAnh"), rs.getString("MoTa"),
                rs.getBoolean("LaAnhChinh"), rs.getInt("ThuTuHienThi")), productId);
        ProductDetail product = products.get(0);
        return new ProductDetail(product.id(), product.name(), product.slug(),
                product.shortDescription(), product.description(), product.specifications(),
                product.warrantyMonths(), product.categoryName(), product.brandName(),
                variants, images);
    }
}
