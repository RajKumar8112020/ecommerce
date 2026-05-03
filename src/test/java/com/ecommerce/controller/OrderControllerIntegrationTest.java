package com.ecommerce.controller;

import com.ecommerce.dto.CancelOrderRequest;
import com.ecommerce.dto.CustomerRequest;
import com.ecommerce.dto.OrderItemRequest;
import com.ecommerce.dto.PlaceOrderRequest;
import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Product;
import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.ProductRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@DisplayName("OrderController Integration Tests")
class OrderControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private OrderRepository orderRepository;

    private Customer customer;
    private Product laptop;
    private Product mouse;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        productRepository.deleteAll();
        customerRepository.deleteAll();

        customer = customerRepository.save(Customer.builder()
                .name("Test User").email("test@example.com")
                .phone("555-9999").address("1 Test Lane").build());

        laptop = productRepository.save(Product.builder()
                .name("Laptop").price(new BigDecimal("600.00"))
                .stockQuantity(10).category("Electronics").active(true).build());

        mouse = productRepository.save(Product.builder()
                .name("Mouse").price(new BigDecimal("30.00"))
                .stockQuantity(50).category("Electronics").active(true).build());
    }

    // ─── Place Order ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/v1/orders - place order successfully (201)")
    void placeOrder_success() throws Exception {
        PlaceOrderRequest request = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of(
                        new OrderItemRequest(laptop.getId(), 1),
                        new OrderItemRequest(mouse.getId(), 2)
                ))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.customerName").value("Test User"))
                // 600 + 60 = 660 < 1000, no discount
                .andExpect(jsonPath("$.data.discountApplied").value(false))
                .andExpect(jsonPath("$.data.totalAmount").value(660.0));
    }

    @Test
    @DisplayName("POST /api/v1/orders - applies 10% discount when total > 1000")
    void placeOrder_withDiscount() throws Exception {
        // 600*2 = 1200 > 1000 -> 10% discount = 120 -> total = 1080
        PlaceOrderRequest request = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of(new OrderItemRequest(laptop.getId(), 2)))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.discountApplied").value(true))
                .andExpect(jsonPath("$.data.discountAmount").value(120.0))
                .andExpect(jsonPath("$.data.totalAmount").value(1080.0));
    }

    @Test
    @DisplayName("POST /api/v1/orders - returns 409 when stock insufficient")
    void placeOrder_insufficientStock() throws Exception {
        PlaceOrderRequest request = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of(new OrderItemRequest(laptop.getId(), 999)))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("Insufficient stock")));
    }

    @Test
    @DisplayName("POST /api/v1/orders - returns 404 for unknown customer")
    void placeOrder_unknownCustomer() throws Exception {
        PlaceOrderRequest request = PlaceOrderRequest.builder()
                .customerId(99999L)
                .items(List.of(new OrderItemRequest(laptop.getId(), 1)))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("Customer not found")));
    }

    @Test
    @DisplayName("POST /api/v1/orders - returns 400 for empty item list")
    void placeOrder_emptyItems() throws Exception {
        PlaceOrderRequest request = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of())
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/orders - returns 400 for duplicate product IDs")
    void placeOrder_duplicateProducts() throws Exception {
        PlaceOrderRequest request = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of(
                        new OrderItemRequest(laptop.getId(), 1),
                        new OrderItemRequest(laptop.getId(), 2)
                ))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Validation")));
    }

    @Test
    @DisplayName("POST /api/v1/orders - stock is correctly deducted after order")
    void placeOrder_stockDeducted() throws Exception {
        int initialStock = laptop.getStockQuantity();

        PlaceOrderRequest request = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of(new OrderItemRequest(laptop.getId(), 3)))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Product updated = productRepository.findById(laptop.getId()).orElseThrow();
        assertThat(updated.getStockQuantity()).isEqualTo(initialStock - 3);
    }

    // ─── Cancel Order ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/v1/orders/{id}/cancel - cancels order and restores stock")
    void cancelOrder_success() throws Exception {
        // Place an order first
        PlaceOrderRequest placeRequest = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of(new OrderItemRequest(laptop.getId(), 2)))
                .build();

        MvcResult placeResult = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(placeRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        // Extract order ID
        String responseBody = placeResult.getResponse().getContentAsString();
        Long orderId = objectMapper.readTree(responseBody)
                .path("data").path("orderId").asLong();

        int stockAfterOrder = productRepository.findById(laptop.getId()).orElseThrow().getStockQuantity();

        // Now cancel it
        CancelOrderRequest cancelRequest = new CancelOrderRequest("No longer needed");

        mockMvc.perform(post("/api/v1/orders/" + orderId + "/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancellationReason").value("No longer needed"));

        // Verify stock was restored
        int stockAfterCancel = productRepository.findById(laptop.getId()).orElseThrow().getStockQuantity();
        assertThat(stockAfterCancel).isEqualTo(stockAfterOrder + 2);
    }

    @Test
    @DisplayName("POST /api/v1/orders/{id}/cancel - returns 400 for non-cancellable status")
    void cancelOrder_shipped_returns400() throws Exception {
        // Place order then manually set to SHIPPED
        PlaceOrderRequest placeRequest = PlaceOrderRequest.builder()
                .customerId(customer.getId())
                .items(List.of(new OrderItemRequest(mouse.getId(), 1)))
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(placeRequest)))
                .andExpect(status().isCreated()).andReturn();

        Long orderId = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("orderId").asLong();

        var order = orderRepository.findById(orderId).orElseThrow();
        order.setStatus(com.ecommerce.entity.OrderStatus.SHIPPED);
        orderRepository.save(order);

        CancelOrderRequest cancelRequest = new CancelOrderRequest("Tried to cancel shipped order");

        mockMvc.perform(post("/api/v1/orders/" + orderId + "/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("cannot be cancelled")));
    }

    // ─── Get Orders for Customer ──────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/orders/customer/{id} - lists all customer orders")
    void getOrdersByCustomer_success() throws Exception {
        // Place two orders
        for (int i = 0; i < 2; i++) {
            PlaceOrderRequest req = PlaceOrderRequest.builder()
                    .customerId(customer.getId())
                    .items(List.of(new OrderItemRequest(mouse.getId(), 1)))
                    .build();
            mockMvc.perform(post("/api/v1/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)));
        }

        mockMvc.perform(get("/api/v1/orders/customer/" + customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));
    }

    @Test
    @DisplayName("GET /api/v1/orders/customer/{id} - returns 404 for unknown customer")
    void getOrdersByCustomer_unknownCustomer() throws Exception {
        mockMvc.perform(get("/api/v1/orders/customer/99999"))
                .andExpect(status().isNotFound());
    }
}
