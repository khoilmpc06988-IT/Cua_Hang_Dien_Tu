package vn.cuahangdientu.storeapi.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.cuahangdientu.storeapi.order.OrderDtos.CancelRequest;
import vn.cuahangdientu.storeapi.order.OrderDtos.OrderDetail;
import vn.cuahangdientu.storeapi.order.OrderDtos.OrderSummary;
import vn.cuahangdientu.storeapi.security.UserPrincipal;

@Validated
@RestController
@RequestMapping("/api/v1/orders")
@SecurityRequirement(name = "bearerAuth")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<OrderSummary> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String status) {
        return orderService.list(principal.userId(), status);
    }

    @GetMapping("/{orderId}")
    public OrderDetail detail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Min(1) long orderId) {
        return orderService.detail(principal.userId(), orderId);
    }

    @PostMapping("/{orderId}/cancel")
    public void cancel(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Min(1) long orderId,
            @Valid @RequestBody CancelRequest request) {
        orderService.cancel(principal.userId(), orderId, request.reason());
    }
}
