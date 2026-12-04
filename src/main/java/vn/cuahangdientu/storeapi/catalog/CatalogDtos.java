package vn.cuahangdientu.storeapi.catalog;

import java.math.BigDecimal;
import java.util.List;

public final class CatalogDtos {
    private CatalogDtos() {
    }

    public record Category(int id, Integer parentId, String name, String slug, String description,
                           String imageUrl, int displayOrder) {
    }

    public record Brand(int id, String name, String slug, String description, String logoUrl) {
    }

    public record ProductSummary(long id, String name, String slug, String shortDescription,
                                 String categoryName, String brandName, BigDecimal priceFrom,
                                 BigDecimal priceTo, int availableQuantity, boolean featured) {
    }

    public record AdminProductSummary(long id, String name, String slug, String shortDescription,
                                      String categoryName, String brandName, BigDecimal priceFrom,
                                      BigDecimal priceTo, int availableQuantity, boolean featured,
                                      String status, boolean visible, boolean deleted) {
    }

    public record ProductVariant(long id, String sku, String name, BigDecimal listPrice,
                                 BigDecimal salePrice, BigDecimal currentPrice, String status) {
    }

    public record ProductImage(long id, String url, String description, boolean primary,
                               int displayOrder) {
    }

    public record ProductDetail(long id, String name, String slug, String shortDescription,
                                String description, String specifications, Integer warrantyMonths,
                                String categoryName, String brandName, List<ProductVariant> variants,
                                List<ProductImage> images) {
    }

    public record PageResponse<T>(List<T> items, int page, int size, long totalItems,
                                  int totalPages) {
    }
}
