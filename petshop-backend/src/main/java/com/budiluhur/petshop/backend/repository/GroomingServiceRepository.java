package com.budiluhur.petshop.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.budiluhur.petshop.backend.entity.GroomingServiceEntity;

@Repository
public interface GroomingServiceRepository
        extends JpaRepository<GroomingServiceEntity, Long> {

    boolean existsByServiceCode(String serviceCode);

    boolean existsByServiceCodeAndIdNot(
            String serviceCode,
            Long id
    );
}