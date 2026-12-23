package com.example.bookstore.repo;

import com.example.bookstore.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderJpaRepository extends JpaRepository<Order, Long> {

    Page<Order> findByUserId(Long userId, Pageable pageable);

    List<Order> findByUserId(Long userId);

    @EntityGraph(attributePaths = {
            "items",
            "items.book"
    })
    Optional<Order> findByIdAndUserId(Long orderId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {
            "items",
            "items.book"
    })
    @Query("""
            SELECT o
            FROM Order o
            WHERE o.id = :orderId
            AND o.user.id = :userId
            """)
    Optional<Order> findByIdAndUserIdWithLock(
            @Param("orderId") Long orderId,
            @Param("userId") Long userId
    );
}
