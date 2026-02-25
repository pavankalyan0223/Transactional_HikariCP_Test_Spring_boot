package com.ecommerce.order_service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.ecommerce.order_service.model.Product;
import com.ecommerce.order_service.repository.OrderRepository;
import com.ecommerce.order_service.repository.ProductRepository;
import com.ecommerce.order_service.service.OrderService;


@SpringBootTest
class OrderServiceApplicationTests {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    private Long productId;



    @Test
    void readCommittedPreventsDirtyRead() throws Exception {
        // clean up the database
        orderRepository.deleteAll();
        productRepository.deleteAll();

        // create a product
        Product product = new Product();
        product.setName("Laptop");
        product.setStock(10);
        product.setPrice(1000.0);

        Product saved = productRepository.save(product);
        productId = saved.getId();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        AtomicReference<Integer> valueSeenByReader = new AtomicReference<>();

        // T1: place order in its own transaction (updates stock then sleeps before commit)
        executor.submit(() -> {
            try {
                orderService.placeOrder(productId, 5);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        // T2: read stock while T1 transaction has not yet committed
        executor.submit(() -> {
            try {
                // wait a bit so that T1 has updated in its transaction but is still sleeping
                Thread.sleep(1000);
                valueSeenByReader.set(orderService.readStock(productId));
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        executor.shutdown();
        executor.awaitTermination(20, TimeUnit.SECONDS);

        // Under READ_COMMITTED, the reader must not see the uncommitted change
        assertEquals(10, valueSeenByReader.get(), "Reader should see original stock before T1 commits");

        // After both tasks complete, the committed value should be visible
        Integer finalStock = productRepository.findById(productId).orElseThrow().getStock();
        assertEquals(5, finalStock);
    }

  
}
