package com.freshbulk.repository;

import com.freshbulk.entity.DeliverySlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliverySlotRepository extends JpaRepository<DeliverySlot, Long> {

    Optional<DeliverySlot> findBySlotCode(String slotCode);

    List<DeliverySlot> findByIsActiveTrueOrderByDisplayOrderAsc();

    List<DeliverySlot> findAllByOrderByDisplayOrderAsc();
}
