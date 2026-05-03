package com.ecommerce.service;

import com.ecommerce.dto.*;
import com.ecommerce.entity.*;
import com.ecommerce.exception.*;
import com.ecommerce.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;

    @Value("${app.discount.threshold:1000.00}")
    private BigDecimal discountThreshold;

    @Value("${app.discount.percentage:10}")
    private int discountPercentage;

    // ─── Place Order ──────────────────────────────────────────────────────────

    @Transactional
    public OrderResponse placeOrder(PlaceOrderRequest request) {
        log.info("Placing order for customer id={}", request.getCustomerId());

        // 1. Validate customer
        Customer customer = customerRepository.findById(request.getCustomerId())
                .orElseThrow(() -> ResourceNotFoundException.customer(request.getCustomerId()));

        // 2. Validate products and check stock
        List<OrderItem> orderItems = new ArrayList<>();
        for (OrderItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> ResourceNotFoundException.product(itemRequest.getProductId()));

            if (!product.getActive()) {
                throw new IllegalArgumentException(
                        "Product '" + product.getName() + "' is no longer available.");
            }

            if (!product.hassufficientStock(itemRequest.getQuantity())) {
                throw new InsufficientStockException(
                        product.getName(), itemRequest.getQuantity(), product.getStockQuantity());
            }

            orderItems.add(OrderItem.of(product, itemRequest.getQuantity()));
        }

        // 3. Deduct stock (after all validations pass)
        for (int i = 0; i < request.getItems().size(); i++) {
            OrderItemRequest itemReq = request.getItems().get(i);
            Product product = orderItems.get(i).getProduct();
            product.deductStock(itemReq.getQuantity());
            productRepository.save(product);
        }

        // 4. Calculate totals
        BigDecimal subtotal = orderItems.stream()
                .map(OrderItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal discountAmount = calculateDiscount(subtotal);
        BigDecimal totalAmount = subtotal.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);
        boolean discountApplied = discountAmount.compareTo(BigDecimal.ZERO) > 0;

        if (discountApplied) {
            log.info("Discount of {}% applied: -{}", discountPercentage, discountAmount);
        }

        // 5. Build and persist order
        Order order = Order.builder()
                .customer(customer)
                .subtotal(subtotal)
                .discountAmount(discountAmount)
                .totalAmount(totalAmount)
                .discountApplied(discountApplied)
                .status(OrderStatus.CONFIRMED)
                .build();

        orderItems.forEach(order::addOrderItem);
        Order saved = orderRepository.save(order);

        log.info("Order {} placed successfully for customer={}, total={}",
                saved.getId(), customer.getName(), totalAmount);

        return OrderResponse.from(saved);
    }

    // ─── Cancel Order ─────────────────────────────────────────────────────────

    @Transactional
    public OrderResponse cancelOrder(Long orderId, String reason) {
        log.info("Cancelling order id={}", orderId);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ResourceNotFoundException.order(orderId));

        if (!order.isCancellable()) {
            throw OrderCancellationException.cannotCancel(orderId, order.getStatus().name());
        }

        // Restore stock for each item
        for (OrderItem item : order.getOrderItems()) {
            Product product = item.getProduct();
            product.restoreStock(item.getQuantity());
            productRepository.save(product);
            log.debug("Restored {} units of product '{}'", item.getQuantity(), product.getName());
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledDate(LocalDateTime.now());
        order.setCancellationReason(reason);

        Order saved = orderRepository.save(order);
        log.info("Order {} cancelled successfully", orderId);

        return OrderResponse.from(saved);
    }

    // ─── List Orders for Customer ─────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByCustomer(Long customerId) {
        log.debug("Fetching orders for customer id={}", customerId);

        if (!customerRepository.existsById(customerId)) {
            throw ResourceNotFoundException.customer(customerId);
        }

        return orderRepository.findByCustomerIdWithItems(customerId)
                .stream()
                .map(OrderResponse::from)
                .collect(Collectors.toList());
    }

    // ─── Get single order ─────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ResourceNotFoundException.order(orderId));
        return OrderResponse.from(order);
    }

    // ─── Business Logic: Discount Calculation ─────────────────────────────────

    private BigDecimal calculateDiscount(BigDecimal subtotal) {
        if (subtotal.compareTo(discountThreshold) > 0) {
            return subtotal
                    .multiply(BigDecimal.valueOf(discountPercentage))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO;
    }
}
