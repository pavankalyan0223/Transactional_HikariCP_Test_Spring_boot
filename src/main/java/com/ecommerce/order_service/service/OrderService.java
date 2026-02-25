package com.ecommerce.order_service.service;



import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.order_service.model.Order;
import com.ecommerce.order_service.model.Product;
import com.ecommerce.order_service.repository.OrderRepository;
import com.ecommerce.order_service.repository.ProductRepository;


@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }


    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void placeOrder(Long productId, Integer quantity) throws InterruptedException {

       Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));

       if(product.getStock()< quantity){
        throw new RuntimeException("Insufficient stock");
       }

       product.setStock(product.getStock()-quantity);
        productRepository.save(product);
         System.out.println("T1 updated stock to " + product.getStock());
            Thread.sleep(5000);

       Order order= new Order();
        order.setProductId(productId);
        order.setQuantity(quantity);  
       order.setStatus("CREATED");
      
    orderRepository.save(order);
    System.out.println("T1 committing...");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Integer readStock(Long productId) {
        
        int stock = productRepository.findById(productId).orElseThrow().getStock();
        System.out.println("T2 read stock: " + stock);
        return stock;
    }


    @Transactional
    public void reduceStockOptimistic(Long productId, int qty) {
        Product product = productRepository.findById(productId).orElseThrow();
        if(product.getStock() < qty) throw new RuntimeException("Not enough stock");
        product.setStock(product.getStock() - qty);
        productRepository.save(product); // OptimisticLockException if version changed
    }

    // Pessimistic locking
    @Transactional
    public void reduceStockPessimistic(Long productId, int qty) {
        Product product = productRepository.findByIdForUpdate(productId).orElseThrow();
        if(product.getStock() < qty) throw new RuntimeException("Not enough stock");
        product.setStock(product.getStock() - qty);
        productRepository.save(product); // No conflict, row is locked
    }

}