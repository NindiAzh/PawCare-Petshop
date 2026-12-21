package com.budiluhur.petshop.backend.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.budiluhur.petshop.backend.entity.GroomingBooking;
import com.budiluhur.petshop.backend.model.PaymentStatus;
import jakarta.persistence.LockModeType;

public interface GroomingBookingRepository extends JpaRepository<GroomingBooking, Long> {
    boolean existsByActiveSlotKey(String activeSlotKey);
    boolean existsByActiveSlotKeyAndIdNot(String activeSlotKey, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from GroomingBooking b where b.id = :id")
    Optional<GroomingBooking> findByIdForUpdate(@Param("id") Long id);

    Optional<GroomingBooking> findByPublicTokenHash(String tokenHash);

    @Query("select b.slotCode from GroomingBooking b where b.bookingDate = :date and b.activeSlotKey is not null")
    List<String> findOccupiedSlotCodesByDate(@Param("date") LocalDate date);

    List<GroomingBooking> findByBookingDateAndActiveSlotKeyIsNotNull(LocalDate date);
    List<GroomingBooking> findByPaymentStatusAndPaymentExpiresAtLessThanEqualOrderByIdAsc(
            PaymentStatus paymentStatus, LocalDateTime now);
}