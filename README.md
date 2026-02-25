### Order Service Transaction Tests

This module contains small experiments to demonstrate **transaction isolation** and **locking** in a Spring Boot + JPA application backed by MySQL.

### 1. Isolation level – `READ_COMMITTED`

- **Service methods**
  - `OrderService.placeOrder(Long productId, Integer quantity)` is annotated with `@Transactional(isolation = Isolation.READ_COMMITTED)`.
  - `OrderService.readStock(Long productId)` is also annotated with `@Transactional(isolation = Isolation.READ_COMMITTED)`.
- **Test class**
  - `OrderServiceApplicationTests.readCommittedPreventsDirtyRead` starts two concurrent tasks:
    - **T1**: calls `placeOrder`, which:
      - Loads the product.
      - Decreases stock by `quantity`.
      - Sleeps for a few seconds before committing the transaction.
    - **T2**: waits briefly then calls `readStock` while T1 is still sleeping.
  - **Expectation under `READ_COMMITTED`**:
    - T2 must see the **original stock value** (no dirty read of T1’s uncommitted change).
    - After T1 commits, a subsequent read sees the **reduced stock**.
  - The test asserts:
    - Stock seen by T2 before commit is the original value.
    - Final stock in the database equals the original minus the ordered quantity.

### 2. Locking – optimistic vs pessimistic

#### 2.1 Optimistic locking

- **Entity**
  - `Product` has a `@Version` field (`Integer version`), which enables **optimistic locking**.
- **Service method**
  - `OrderService.reduceStockOptimistic(Long productId, int qty)`:
    - Reads the product normally (`findById`).
    - Checks stock and reduces it.
    - Calls `productRepository.save(product)`.
    - If another transaction has modified the same row and incremented `version` in the meantime, Hibernate throws an `OptimisticLockException`.
- **Test**
  - `LockConcurrencyTest.simulateOptimisticLocking` runs two concurrent calls to `reduceStockOptimistic` against the same product.
  - Intended behavior:
    - One transaction commits successfully.
    - The other detects the changed `version` and fails with an optimistic locking exception, which is logged in the test output.

#### 2.2 Pessimistic locking

- **Repository**
  - `ProductRepository.findByIdForUpdate(Long id)`:
    - Uses `@Lock(LockModeType.PESSIMISTIC_WRITE)` and a custom `@Query("SELECT p FROM Product p WHERE p.id = :id")`.
    - This issues a `SELECT ... FOR UPDATE` under the hood, acquiring an exclusive row lock.
- **Service method**
  - `OrderService.reduceStockPessimistic(Long productId, int qty)`:
    - Loads the product with `findByIdForUpdate`.
    - Reduces stock and saves it.
    - Because the row is pessimistically locked, concurrent transactions trying to lock the same row will **block** until the lock is released.
- **Tests**
  - `LockConcurrencyTest.simulatePessimisticLocking`:
    - Runs two concurrent calls to `reduceStockPessimistic` on the same product.
    - First call acquires the lock; the second waits.
    - After both complete, the final stock reflects both reductions (assuming sufficient stock).
  - `stressTestPessimisticLocking.stressTestPessimisticLocking`:
    - Starts a fixed thread pool with many threads (e.g. 20) all calling `reduceStockPessimistic` with `qty = 1` against the same product.
    - Demonstrates that only as many successful updates as available stock are applied, while other threads either block or fail, and the final stock reflects the total successful decrements.

### 3. How to run these tests

- From the `order-service` directory:

```bash
./gradlew test --tests com.ecommerce.order_service.OrderServiceApplicationTests
./gradlew test --tests com.ecommerce.order_service.LockConcurrencyTest
./gradlew test --tests com.ecommerce.order_service.stressTestPessimisticLocking
```

- In an IDE (e.g. Cursor/VS Code with Java support), open each test class and use the **Run Test** action on the class or individual test methods.

