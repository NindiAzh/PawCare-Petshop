package com.budiluhur.petshop.backend.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.budiluhur.petshop.backend.entity.GroomingScheduleBlock;

public interface GroomingScheduleBlockRepository extends JpaRepository<GroomingScheduleBlock, Long> {
    List<GroomingScheduleBlock> findByScheduleDate(LocalDate date);
    Optional<GroomingScheduleBlock> findByScheduleDateAndSlotCode(LocalDate date, String slotCode);
    boolean existsByScheduleDateAndSlotCode(LocalDate date, String slotCode);
}