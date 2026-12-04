package vn.cuahangdientu.storeapi.cart;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public final class CartDtos {
    private CartDtos() {
    }

    public record AddItemRequest(@NotNull @Min(1) Long variantId,
                                 @Min(1) int quantity) {
    }

    public record UpdateItemRequest(@Min(1) int quantity) {
    }

    public record CartItem(long variantId, String sku, long productId, String productName,
                           String variantName, int quantity, BigDecimal unitPrice,
                           BigDecimal lineTotal) {
    }

    public record CartResponse(Long cartId, List<CartItem> items, BigDecimal total,
                               int totalQuantity) {
    }
}
