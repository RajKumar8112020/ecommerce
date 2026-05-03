package com.ecommerce.service;

import com.ecommerce.dto.CancelOrderRequest;
import com.ecommerce.dto.OrderItemRequest;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PlaceOrderRequest;
import com.ecommerce.entity.*;
import com.ecommerce.exception.*;
import com.ecommerce.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService Unit Tests")
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private ProductRepository productRepository;

    @InjectMocks private OrderService orderService;

    private Customer customer;
    private Product productA;
    private Product productB;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(orderService, "discountThreshold", new BigDecimal("1000.00"));
        ReflectionTestUtils.setField(orderService, "discountPercentage", 10);

        customer = Customer.builder().id(1L).name("Alice").email("alice@test.com")
                .phone("555-0101").address("123 Test St").build();

        productA = Product.builder().id(10L).name("Laptop").price(new BigDecimal("500.00"))
                .stockQuantity(20).category("Electronics").active(true).build();

        productB = Product.builder().id(11L).name("Mouse").price(new BigDecimal("50.00"))
                .stockQuantity(100).category("Electronics").active(true).build();
    }

    // ─── Place Order ──────────────────────────────────────────────────────────

    @Nested
    @DisplayName("placeOrder")
    class PlaceOrderTests {

        @Test
        @DisplayName("Should place order successfully when stock is sufficient")
        void placeOrder_success() {
            PlaceOrderRequest request = PlaceOrderRequest.builder()
                    .customerId(1L)
                    .items(List.of(
                            new OrderItemRequest(10L, 2),
                            new OrderItemRequest(11L, 3)
                    ))
                    .build();

            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(productRepository.findById(10L)).thenReturn(Optional.of(productA));
            when(productRepository.findById(11L)).thenReturn(Optional.of(productB));
            when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(orderRepository.save(any())).thenAnswer(inv -> {
                Order o = inv.getArgument(0);
                ReflectionTestUtils.setField(o, "id", 100L);
                return o;
            });

            OrderResponse response = orderService.placeOrder(request);

            assertThat(response.getOrderId()).isEqualTo(100L);
            assertThat(response.getStatus()).isEqualTo("CONFIRMED");
            // subtotal = 500*2 + 50*3 = 1150; under discount threshold? No — 1150 > 1000
            assertThat(response.isDiscountApplied()).isTrue();
            assertThat(response.getDiscountAmount()).isEqualByComparingTo("115.00");
            assertThat(response.getTotalAmount()).isEqualByComparingTo("1035.00");
        }

        @Test
        @DisplayName("Should NOT apply discount when order total is below threshold")
        void placeOrder_noDiscount_belowThreshold() {
            PlaceOrderRequest request = PlaceOrderRequest.builder()
                    .customerId(1L)
                    .items(List.of(new OrderItemRequest(11L, 2))) // 50*2 = 100
                    .build();

            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(productRepository.findById(11L)).thenReturn(Optional.of(productB));
            when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(orderRepository.save(any())).thenAnswer(inv -> {
                Order o = inv.getArgument(0);
                ReflectionTestUtils.setField(o, "id", 101L);
                return o;
            });

            OrderResponse response = orderService.placeOrder(request);

            assertThat(response.isDiscountApplied()).isFalse();
            assertThat(response.getDiscountAmount()).isEqualByComparingTo("0.00");
            assertThat(response.getTotalAmount()).isEqualByComparingTo("100.00");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when customer does not exist")
        void placeOrder_customerNotFound() {
            when(customerRepository.findById(99L)).thenReturn(Optional.empty());

            PlaceOrderRequest request = PlaceOrderRequest.builder()
                    .customerId(99L)
                    .items(List.of(new OrderItemRequest(10L, 1)))
                    .build();

            assertThatThrownBy(() -> orderService.placeOrder(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Customer not found");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when product does not exist")
        void placeOrder_productNotFound() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(productRepository.findById(999L)).thenReturn(Optional.empty());

            PlaceOrderRequest request = PlaceOrderRequest.builder()
                    .customerId(1L)
                    .items(List.of(new OrderItemRequest(999L, 1)))
                    .build();

            assertThatThrownBy(() -> orderService.placeOrder(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Product not found");
        }

        @Test
        @DisplayName("Should throw InsufficientStockException when stock is too low")
        void placeOrder_insufficientStock() {
            productA.setStockQuantity(1); // only 1 in stock
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(productRepository.findById(10L)).thenReturn(Optional.of(productA));

            PlaceOrderRequest request = PlaceOrderRequest.builder()
                    .customerId(1L)
                    .items(List.of(new OrderItemRequest(10L, 5))) // requesting 5
                    .build();

            assertThatThrownBy(() -> orderService.placeOrder(request))
                    .isInstanceOf(InsufficientStockException.class)
                    .hasMessageContaining("Insufficient stock")
                    .hasMessageContaining("Laptop");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException for inactive product")
        void placeOrder_inactiveProduct() {
            productA.setActive(false);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(productRepository.findById(10L)).thenReturn(Optional.of(productA));

            PlaceOrderRequest request = PlaceOrderRequest.builder()
                    .customerId(1L)
                    .items(List.of(new OrderItemRequest(10L, 1)))
                    .build();

            assertThatThrownBy(() -> orderService.placeOrder(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("no longer available");
        }

        @Test
        @DisplayName("Should deduct stock correctly after order is placed")
        void placeOrder_stockDeducted() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(productRepository.findById(10L)).thenReturn(Optional.of(productA));
            when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(orderRepository.save(any())).thenAnswer(inv -> {
                Order o = inv.getArgument(0);
                ReflectionTestUtils.setField(o, "id", 1L);
                return o;
            });

            int initialStock = productA.getStockQuantity(); // 20
            orderService.placeOrder(PlaceOrderRequest.builder()
                    .customerId(1L)
                    .items(List.of(new OrderItemRequest(10L, 3)))
                    .build());

            assertThat(productA.getStockQuantity()).isEqualTo(initialStock - 3);
        }
    }

    // ─── Cancel Order ─────────────────────────────────────────────────────────

    @Nested
    @DisplayName("cancelOrder")
    class CancelOrderTests {

        private Order confirmedOrder;

        @BeforeEach
        void setUp() {
            OrderItem item = OrderItem.builder()
                    .product(productA).quantity(2)
                    .unitPrice(productA.getPrice())
                    .lineTotal(productA.getPrice().multiply(BigDecimal.valueOf(2)))
                    .build();

            confirmedOrder = Order.builder()
                    .id(50L).customer(customer)
                    .status(OrderStatus.CONFIRMED)
                    .subtotal(new BigDecimal("1000.00"))
                    .discountAmount(BigDecimal.ZERO)
                    .totalAmount(new BigDecimal("1000.00"))
                    .build();
            confirmedOrder.addOrderItem(item);
        }

        @Test
        @DisplayName("Should cancel a CONFIRMED order and restore stock")
        void cancelOrder_success() {
            when(orderRepository.findById(50L)).thenReturn(Optional.of(confirmedOrder));
            when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            int stockBefore = productA.getStockQuantity();
            OrderResponse response = orderService.cancelOrder(50L, "Changed my mind");

            assertThat(response.getStatus()).isEqualTo("CANCELLED");
            assertThat(response.getCancellationReason()).isEqualTo("Changed my mind");
            assertThat(productA.getStockQuantity()).isEqualTo(stockBefore + 2);
        }

        @Test
        @DisplayName("Should cancel a PENDING order successfully")
        void cancelOrder_pendingOrder() {
            confirmedOrder.setStatus(OrderStatus.PENDING);
            when(orderRepository.findById(50L)).thenReturn(Optional.of(confirmedOrder));
            when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OrderResponse response = orderService.cancelOrder(50L, "Mistake");
            assertThat(response.getStatus()).isEqualTo("CANCELLED");
        }

        @Test
        @DisplayName("Should throw OrderCancellationException for SHIPPED order")
        void cancelOrder_alreadyShipped() {
            confirmedOrder.setStatus(OrderStatus.SHIPPED);
            when(orderRepository.findById(50L)).thenReturn(Optional.of(confirmedOrder));

            assertThatThrownBy(() -> orderService.cancelOrder(50L, "Too late"))
                    .isInstanceOf(OrderCancellationException.class)
                    .hasMessageContaining("SHIPPED")
                    .hasMessageContaining("cannot be cancelled");
        }

        @Test
        @DisplayName("Should throw OrderCancellationException for already CANCELLED order")
        void cancelOrder_alreadyCancelled() {
            confirmedOrder.setStatus(OrderStatus.CANCELLED);
            when(orderRepository.findById(50L)).thenReturn(Optional.of(confirmedOrder));

            assertThatThrownBy(() -> orderService.cancelOrder(50L, "Retry"))
                    .isInstanceOf(OrderCancellationException.class);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException if order not found")
        void cancelOrder_notFound() {
            when(orderRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.cancelOrder(999L, "Reason"))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Order not found");
        }
    }

    // ─── Get Orders by Customer ───────────────────────────────────────────────

    @Nested
    @DisplayName("getOrdersByCustomer")
    class GetOrdersTests {

        @Test
        @DisplayName("Should return empty list when customer has no orders")
        void getOrdersByCustomer_empty() {
            when(customerRepository.existsById(1L)).thenReturn(true);
            when(orderRepository.findByCustomerIdWithItems(1L)).thenReturn(List.of());

            List<OrderResponse> orders = orderService.getOrdersByCustomer(1L);
            assertThat(orders).isEmpty();
        }

        @Test
        @DisplayName("Should throw exception for non-existent customer")
        void getOrdersByCustomer_customerNotFound() {
            when(customerRepository.existsById(999L)).thenReturn(false);

            assertThatThrownBy(() -> orderService.getOrdersByCustomer(999L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
