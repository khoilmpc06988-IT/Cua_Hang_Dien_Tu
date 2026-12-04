package vn.cuahangdientu.storeapi.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record CancelRequest(@NotBlank @Size(max = 1000) String reason) {
    }

    public record OrderSummary(long id, String orderNumber, String status,
                               String paymentStatus, String paymentMethod,
                               BigDecimal total, LocalDateTime orderedAt) {
    }

    public record AdminOrderSummary(long id, String orderNumber, long userId,
                                    String username, String email, String status,
                                    String paymentStatus, String paymentMethod,
                                    BigDecimal total, LocalDateTime orderedAt) {
    }

    public record OrderLine(Long variantId, String sku, String productName,
                            String variantName, BigDecimal unitPrice, int quantity,
                            BigDecimal discount, BigDecimal lineTotal) {
    }

    public record OrderDetail(OrderSummary order, List<OrderLine> items) {
    }

    public record AdminOrderDetail(AdminOrderSummary order, List<OrderLine> items) {
    }
}
