package vn.cuahangdientu.storeapi.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.AdminProductSummary;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.Brand;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.Category;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.PageResponse;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.ProductDetail;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.ProductSummary;

@Validated
@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/categories")
    public List<Category> categories() {
        return catalogService.categories();
    }

    @GetMapping("/brands")
    public List<Brand> brands() {
        return catalogService.brands();
    }

    @GetMapping("/products")
    public PageResponse<ProductSummary> products(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "newest") String sort) {
        return catalogService.products(page, size, categoryId, brandId, q,
                minPrice, maxPrice, sort);
    }

    @GetMapping("/admin/products")
    @SecurityRequirement(name = "bearerAuth")
    public List<AdminProductSummary> allProductsForAdmin() {
        return catalogService.allProductsForAdmin();
    }

    @GetMapping("/products/{productId}")
    public ProductDetail product(@PathVariable @Min(1) long productId) {
        return catalogService.product(productId);
    }
}
