package vn.cuahangdientu.storeapi.order;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.cuahangdientu.storeapi.catalog.CatalogDtos.PageResponse;
import vn.cuahangdientu.storeapi.order.OrderDtos.AdminOrderDetail;
import vn.cuahangdientu.storeapi.order.OrderDtos.AdminOrderSummary;

@Validated
@RestController
@RequestMapping("/api/v1/admin/orders")
@SecurityRequirement(name = "bearerAuth")
public class AdminOrderController {
    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public PageResponse<AdminOrderSummary> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String status) {
        return orderService.listAll(page, size, status);
    }

    @GetMapping("/{orderId}")
    public AdminOrderDetail detail(@PathVariable @Min(1) long orderId) {
        return orderService.adminDetail(orderId);
    }
}
