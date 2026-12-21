package com.budiluhur.petshop.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.budiluhur.petshop.backend.entity.SalesOrderItem;

public interface SalesOrderItemRepository
        extends JpaRepository<SalesOrderItem, Long> {

    List<SalesOrderItem> findByOrder_IdOrderByIdAsc(
            Long orderId
    );
}