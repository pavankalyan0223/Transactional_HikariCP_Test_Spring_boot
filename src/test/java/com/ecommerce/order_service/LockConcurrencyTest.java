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
public class LockConcurrencyTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository repo;

    private Long productId;

    @BeforeEach
    void setup() {
        repo.deleteAll();
        Product product = new Product();
        product.setName("Laptop");
        product.setStock(10);
        Product saved = repo.save(product);
        productId = saved.getId();
    }

    @Test
    void simulateOptimisticLocking() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(2);

        executor.submit(() -> {
            try { orderService.reduceStockOptimistic(productId, 5); } 
            catch(Exception e) { System.out.println("T1 Exception: " + e.getMessage()); }
        }); 

        executor.submit(() -> {
            try { orderService.reduceStockOptimistic(productId, 5); } 
            catch(Exception e) { System.out.println("T2 Exception: " + e.getMessage()); }
        });

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        System.out.println("Final Stock: " + repo.findById(productId).get().getStock());
    }

    @Test
    void simulatePessimisticLocking() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(2);

        executor.submit(() -> { orderService.reduceStockPessimistic(productId, 5); });
        executor.submit(() -> { orderService.reduceStockPessimistic(productId, 5); });

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        System.out.println("Final Stock: " + repo.findById(productId).get().getStock());
    }
}