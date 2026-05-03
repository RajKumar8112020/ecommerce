package com.ecommerce.dto;

import com.ecommerce.entity.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponse {

    private Long orderId;
    private Long customerId;
    private String customerName;
    private List<OrderItemResponse> items;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private boolean discountApplied;
    private String status;
    private LocalDateTime orderDate;
    private LocalDateTime cancelledDate;
    private String cancellationReason;

    public static OrderResponse from(Order order) {
        return OrderResponse.builder()
                .orderId(order.getId())
                .customerId(order.getCustomer().getId())
                .customerName(order.getCustomer().getName())
                .items(order.getOrderItems().stream()
                        .map(OrderItemResponse::from)
                        .collect(Collectors.toList()))
                .subtotal(order.getSubtotal())
                .discountAmount(order.getDiscountAmount())
                .totalAmount(order.getTotalAmount())
                .discountApplied(order.getDiscountApplied())
                .status(order.getStatus().name())
                .orderDate(order.getOrderDate())
                .cancelledDate(order.getCancelledDate())
                .cancellationReason(order.getCancellationReason())
                .build();
    }
}
