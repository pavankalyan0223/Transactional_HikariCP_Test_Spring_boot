package com.ecommerce.order_service;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.ecommerce.order_service.model.Product;
import com.ecommerce.order_service.repository.ProductRepository;
import com.ecommerce.order_service.service.OrderService;

@SpringBootTest
public class stressTestPessimisticLocking {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository productRepository;

    private Long productId;

    @BeforeEach
    void setup() {
        productRepository.deleteAll();
        Product product = new Product();
        product.setName("Laptop");
        product.setStock(10);
        Product saved = productRepository.save(product);
        productId = saved.getId();
    }

@Test
void stressTestPessimisticLocking() throws InterruptedException {
    ExecutorService executor = Executors.newFixedThreadPool(20);

    for (int i = 0; i < 20; i++) {
        executor.submit(() -> {
            try {
                orderService.reduceStockPessimistic(productId, 1);
                System.out.println(Thread.currentThread().getName() + " succeeded");
            } catch (Exception e) {
                System.out.println(Thread.currentThread().getName() + " failed: " + e.getMessage());
            }
        });
    }

    executor.shutdown();
    executor.awaitTermination(20, TimeUnit.SECONDS);

    System.out.println("Final Stock: " + productRepository.findById(productId).get().getStock());
}
}