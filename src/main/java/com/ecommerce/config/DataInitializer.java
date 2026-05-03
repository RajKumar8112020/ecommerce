package com.ecommerce.config;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Product;
import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.List;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataInitializer {

    @Bean
    CommandLineRunner initData(CustomerRepository customerRepository,
                               ProductRepository productRepository) {
        return args -> {
            log.info("Seeding initial data...");

            // Customers
            Customer alice = customerRepository.save(Customer.builder()
                    .name("Alice Johnson").email("alice@example.com")
                    .phone("+1-555-0101").address("123 Maple St, Springfield").build());

            Customer bob = customerRepository.save(Customer.builder()
                    .name("Bob Smith").email("bob@example.com")
                    .phone("+1-555-0202").address("456 Oak Ave, Shelbyville").build());

            log.info("Created customers: {}, {}", alice.getId(), bob.getId());

            // Products
            List<Product> products = productRepository.saveAll(List.of(
                    Product.builder().name("Laptop Pro 15").category("Electronics")
                            .description("High-performance laptop").price(new BigDecimal("899.99"))
                            .stockQuantity(50).build(),

                    Product.builder().name("Wireless Mouse").category("Electronics")
                            .description("Ergonomic wireless mouse").price(new BigDecimal("29.99"))
                            .stockQuantity(200).build(),

                    Product.builder().name("USB-C Hub").category("Electronics")
                            .description("7-in-1 USB-C hub").price(new BigDecimal("49.99"))
                            .stockQuantity(150).build(),

                    Product.builder().name("Mechanical Keyboard").category("Electronics")
                            .description("Tactile mechanical keyboard").price(new BigDecimal("129.99"))
                            .stockQuantity(75).build(),

                    Product.builder().name("Monitor 27\"").category("Electronics")
                            .description("4K IPS monitor").price(new BigDecimal("399.99"))
                            .stockQuantity(30).build(),

                    Product.builder().name("Desk Organizer").category("Office").
                            description("Bamboo desk organizer").price(new BigDecimal("24.99"))
                            .stockQuantity(100).build(),

                    Product.builder().name("Premium Headphones").category("Audio")
                            .description("Noise-cancelling over-ear headphones").price(new BigDecimal("299.99"))
                            .stockQuantity(60).build(),

                    Product.builder().name("Webcam HD").category("Electronics")
                            .description("1080p webcam with mic").price(new BigDecimal("79.99"))
                            .stockQuantity(90).build()
            ));

            log.info("Seeded {} products", products.size());
            log.info("✅ Data initialization complete. H2 console: http://localhost:8080/h2-console");
        };
    }
}
