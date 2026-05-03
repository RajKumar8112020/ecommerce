package com.ecommerce.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException customer(Long id) {
        return new ResourceNotFoundException("Customer not found with id: " + id);
    }

    public static ResourceNotFoundException product(Long id) {
        return new ResourceNotFoundException("Product not found with id: " + id);
    }

    public static ResourceNotFoundException order(Long id) {
        return new ResourceNotFoundException("Order not found with id: " + id);
    }
}
