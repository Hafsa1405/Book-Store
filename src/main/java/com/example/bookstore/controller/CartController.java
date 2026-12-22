package com.example.bookstore.controller;

import com.example.bookstore.dto.cart.AddCartItemRequest;
import com.example.bookstore.dto.cart.CartResponse;
import com.example.bookstore.dto.cart.UpdateCartItemRequest;
import com.example.bookstore.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(
        name = "Cart",
        description = "APIs for managing the shopping cart"
)
@RestController
@RequestMapping("/api/cart")
@SecurityRequirement(name = "basicAuth")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @Operation(
            summary = "Get cart",
            description = "Retrieves the current state of the logged-in user's cart"
    )
    @GetMapping
    public ResponseEntity<CartResponse> getCart() {
        return ResponseEntity.ok(cartService.getCart());
    }

    @Operation(
            summary = "Add item to cart",
            description = "Adds a new item to the logged-in user's cart"
    )
    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(
            @Valid @RequestBody AddCartItemRequest request) {

        return ResponseEntity.ok(cartService.addItem(request));
    }

    @Operation(
            summary = "Update item in cart",
            description = "Updates the quantity of an existing item in the logged-in user's cart"
    )
    @PutMapping("/items/{bookId}")
    public ResponseEntity<CartResponse> updateItem(
            @PathVariable Long bookId,
            @Valid @RequestBody UpdateCartItemRequest request) {

        return ResponseEntity.ok(
                cartService.updateItem(bookId, request)
        );
    }

    @Operation(
            summary = "Remove item from cart",
            description = "Removes an existing item from the logged-in user's cart"
    )
    @DeleteMapping("/items/{bookId}")
    public ResponseEntity<CartResponse> removeItem(
            @PathVariable Long bookId) {

        return ResponseEntity.ok(
                cartService.removeItem(bookId)
        );
    }
}