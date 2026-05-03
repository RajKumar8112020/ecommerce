package com.ecommerce.exception;

public class OrderCancellationException extends RuntimeException {
    public OrderCancellationException(String message) {
        super(message);
    }

    public static OrderCancellationException cannotCancel(Long orderId, String status) {
        return new OrderCancellationException(
            String.format("Order %d cannot be cancelled because it is in '%s' status. " +
                          "Only PENDING or CONFIRMED orders can be cancelled.", orderId, status)
        );
    }
}
