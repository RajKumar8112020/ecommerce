package com.ecommerce.controller;

import com.ecommerce.dto.*;
import com.ecommerce.service.OrderService;
//import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for order management.
 *
 * Base path: /api/v1/orders
 *
 * Endpoints:
 *   POST   /api/v1/orders               - Place a new order
 *   POST   /api/v1/orders/{id}/cancel   - Cancel an existing order
 *   GET    /api/v1/orders/{id}          - Get a specific order
 *   GET    /api/v1/orders/customer/{customerId} - List all orders for a customer
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /*public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }*/

    /**
     * Place a new order.
     *
     * Business rules enforced:
     * - Customer must exist
     * - All products must be active and in stock
     * - No duplicate products in a single order
     * - Discount of 10% applied if subtotal > $1000
     *
     * @param request The order placement request with customer and item details
     * @return Created order with pricing and status information
     */
    @PostMapping
    public ResponseEntity<ApiResponse<OrderResponse>> placeOrder(
            @Valid @RequestBody PlaceOrderRequest request) {
        OrderResponse response = orderService.placeOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Order placed successfully", response));
    }

    /**
     * Cancel an existing order.
     *
     * Only orders in PENDING or CONFIRMED status can be cancelled.
     * Cancelling restores inventory for all items in the order.
     *
     * @param orderId The ID of the order to cancel
     * @param request The cancellation request containing the reason
     * @return Updated order with CANCELLED status
     */
    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody CancelOrderRequest request) {
        OrderResponse response = orderService.cancelOrder(orderId, request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Order cancelled successfully", response));
    }

    /**
     * Get a specific order by its ID.
     *
     * @param orderId The ID of the order
     * @return Full order details
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<ApiResponse<OrderResponse>> getOrder(@PathVariable Long orderId) {
        OrderResponse response = orderService.getOrder(orderId);
        return ResponseEntity.ok(ApiResponse.success("Order retrieved", response));
    }

    /**
     * List all orders for a given customer.
     *
     * Returns orders sorted by most recent first.
     *
     * @param customerId The customer's ID
     * @return List of all orders placed by the customer
     */
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> getOrdersByCustomer(
            @PathVariable Long customerId) {
        List<OrderResponse> orders = orderService.getOrdersByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success(
                "Found " + orders.size() + " order(s) for customer " + customerId, orders));
    }
}
