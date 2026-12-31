package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryZone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryZoneRepository extends JpaRepository<DeliveryZone, Long> {

    Optional<DeliveryZone> findByZoneCode(String zoneCode);

    boolean existsByZoneCode(String zoneCode);

    List<DeliveryZone> findByIsActiveTrueOrderByZoneNameAsc();

    List<DeliveryZone> findAllByOrderByZoneNameAsc();
}
