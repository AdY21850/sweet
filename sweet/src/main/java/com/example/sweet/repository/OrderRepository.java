package com.example.sweet.repository;

import com.example.sweet.model.Order;
import com.example.sweet.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    // ✅ Fetch orders for a user (order history)
    List<Order> findByUserOrderByCreatedAtDesc(User user);

    Optional<Order> findByPaymentIntentId(String paymentIntentId);

    boolean existsByUserAndPaymentStatus(User user, String paymentStatus);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.paymentIntentId = :paymentIntentId")
    Optional<Order> findByPaymentIntentIdForUpdate(
            @Param("paymentIntentId") String paymentIntentId
    );
}
