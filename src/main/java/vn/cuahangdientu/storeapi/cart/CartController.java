package vn.cuahangdientu.storeapi.cart;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.cuahangdientu.storeapi.cart.CartDtos.AddItemRequest;
import vn.cuahangdientu.storeapi.cart.CartDtos.CartResponse;
import vn.cuahangdientu.storeapi.cart.CartDtos.UpdateItemRequest;
import vn.cuahangdientu.storeapi.security.UserPrincipal;

@RestController
@RequestMapping("/api/v1/cart")
@SecurityRequirement(name = "bearerAuth")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse getCart(@AuthenticationPrincipal UserPrincipal principal) {
        return cartService.getCart(principal.userId());
    }

    @PostMapping("/items")
    public CartResponse addItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddItemRequest request) {
        return cartService.addItem(principal.userId(), request.variantId(), request.quantity());
    }

    @PutMapping("/items/{variantId}")
    public CartResponse updateItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Min(1) long variantId,
            @Valid @RequestBody UpdateItemRequest request) {
        return cartService.updateItem(principal.userId(), variantId, request.quantity());
    }

    @DeleteMapping("/items/{variantId}")
    public CartResponse removeItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Min(1) long variantId) {
        return cartService.removeItem(principal.userId(), variantId);
    }
}
