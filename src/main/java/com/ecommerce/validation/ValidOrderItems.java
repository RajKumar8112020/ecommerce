package com.ecommerce.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = OrderItemsValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidOrderItems {
    String message() default "Order contains duplicate product IDs";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
