package com.ecommerce.validation;

import com.ecommerce.dto.OrderItemRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates that an order does not contain duplicate product IDs.
 * Business rule: Each product can appear only once per order.
 */
public class OrderItemsValidator implements ConstraintValidator<ValidOrderItems, List<OrderItemRequest>> {

    @Override
    public boolean isValid(List<OrderItemRequest> items, ConstraintValidatorContext context) {
        if (items == null || items.isEmpty()) {
            return true; // @Size/@NotNull handles empty/null
        }

        Set<Long> seen = new HashSet<>();
        for (OrderItemRequest item : items) {
            if (item.getProductId() != null && !seen.add(item.getProductId())) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate(
                        "Duplicate product ID detected: " + item.getProductId() +
                        ". Combine quantities for the same product into a single line item."
                ).addConstraintViolation();
                return false;
            }
        }
        return true;
    }
}
