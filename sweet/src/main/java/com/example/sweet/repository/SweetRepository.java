package com.example.sweet.repository;

import com.example.sweet.model.Sweet;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

import java.util.List;

public interface SweetRepository extends JpaRepository<Sweet, Long> {

    List<Sweet> findByNameContainingIgnoreCase(String name);

    List<Sweet> findByCategoryIgnoreCase(String category);

    List<Sweet> findByPriceBetween(Double min, Double max);

    List<Sweet> findByIdInAndActiveTrue(List<Long> ids);
    List<Sweet> findByIdIn(List<Long> ids);

    // ✅ Optional safe helper
    boolean existsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Sweet s WHERE s.id = :id")
    Optional<Sweet> findByIdForUpdate(@Param("id") Long id);
}
