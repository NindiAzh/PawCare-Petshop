package com.budiluhur.petshop.backend.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.budiluhur.petshop.backend.entity.PaymentTransaction;

import jakarta.persistence.LockModeType;

public interface PaymentTransactionRepository
        extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findBySubjectTypeAndSubjectId(
            String subjectType, Long subjectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p where p.subjectType = :type and p.subjectId = :id")
    Optional<PaymentTransaction> findForUpdate(
            @Param("type") String type,
            @Param("id") Long id);

    @Query("select p from PaymentTransaction p where p.status = 'PENDING' "
            + "and p.expiresAt <= :now order by p.id")
    List<PaymentTransaction> findDue(
            @Param("now") LocalDateTime now,
            Pageable page);

    List<PaymentTransaction> findByStatus(String status);

    interface MonthlyMethodTotal {

        String getMethod();

        BigDecimal getAmount();
    }

    @Query("""
        select p.method as method, sum(p.amount) as amount
        from PaymentTransaction p
        where p.status = 'PAID'
          and p.paidAt >= :start
          and p.paidAt < :end
        group by p.method
        """)
    List<MonthlyMethodTotal> summarizePaidMonth(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("select min(p.paidAt) from PaymentTransaction p where p.status = 'PAID'")
    Optional<LocalDateTime> findEarliestPaidAt();
}