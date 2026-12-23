package com.example.bookstore.repo;

import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class BookJpaRepositoryLockingIntegrationTest {

    @Autowired
    private BookJpaRepository bookJpaRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long bookId;

    @AfterEach
    void cleanUp() {

        if (bookId != null) {
            TransactionTemplate transactionTemplate =
                    new TransactionTemplate(transactionManager);

            transactionTemplate.executeWithoutResult(status ->
                    bookJpaRepository.deleteById(bookId)
            );
        }
    }

    @Test
    @Timeout(15)
    void secondTransactionShouldWaitUntilFirstTransactionReleasesLock()
            throws Exception {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        // Create and commit a book before starting the two transactions.
        Book savedBook = transactionTemplate.execute(status ->
                bookJpaRepository.saveAndFlush(
                        Book.builder()
                                .title("Clean Code")
                                .author("Robert C. Martin")
                                .genre(BookGenre.values()[0])
                                .price(new BigDecimal("500.00"))
                                .availableQuantity(10)
                                .build()
                )
        );

        bookId = savedBook.getId();

        CountDownLatch firstLockAcquired = new CountDownLatch(1);
        CountDownLatch releaseFirstLock = new CountDownLatch(1);

        CountDownLatch secondTransactionAttemptingLock =
                new CountDownLatch(1);

        CountDownLatch secondLockAcquired = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            // Transaction A: acquire the lock and keep the transaction open.
            Future<?> firstTransaction = executor.submit(() ->
                    transactionTemplate.executeWithoutResult(status -> {

                        bookJpaRepository.findByIdForUpdate(bookId)
                                .orElseThrow();

                        firstLockAcquired.countDown();

                        awaitLatch(releaseFirstLock);
                    })
            );

            // Ensure Transaction A has acquired the lock first.
            assertThat(firstLockAcquired.await(5, TimeUnit.SECONDS))
                    .isTrue();

            // Transaction B: attempt to acquire the same lock.
            Future<?> secondTransaction = executor.submit(() ->
                    transactionTemplate.executeWithoutResult(status -> {

                        secondTransactionAttemptingLock.countDown();

                        bookJpaRepository.findByIdForUpdate(bookId)
                                .orElseThrow();

                        secondLockAcquired.countDown();
                    })
            );

            // Ensure Transaction B has reached the lock request.
            assertThat(secondTransactionAttemptingLock.await(
                    5, TimeUnit.SECONDS
            )).isTrue();

            // B should not acquire the lock while A still holds it.
            assertThat(secondLockAcquired.await(
                    500, TimeUnit.MILLISECONDS
            )).isFalse();

            // Release A's lock by allowing its transaction to finish.
            releaseFirstLock.countDown();

            // B should now be able to acquire the lock.
            assertThat(secondLockAcquired.await(
                    5, TimeUnit.SECONDS
            )).isTrue();

            firstTransaction.get(5, TimeUnit.SECONDS);
            secondTransaction.get(5, TimeUnit.SECONDS);

        } finally {
            // Always release A, even if an assertion fails.
            releaseFirstLock.countDown();

            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private void awaitLatch(CountDownLatch latch) {

        try {
            latch.await();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Transaction was interrupted while holding the lock",
                    exception
            );
        }
    }
}
