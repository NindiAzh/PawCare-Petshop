package com.budiluhur.petshop.backend.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import com.budiluhur.petshop.backend.entity.GroomingCalendarMutex;
import jakarta.persistence.LockModeType;

public interface GroomingCalendarMutexRepository extends JpaRepository<GroomingCalendarMutex, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from GroomingCalendarMutex m where m.id = 1")
    Optional<GroomingCalendarMutex> lockCalendar();
}