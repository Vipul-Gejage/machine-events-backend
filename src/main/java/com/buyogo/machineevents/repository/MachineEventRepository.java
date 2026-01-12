package com.buyogo.machineevents.repository;

import com.buyogo.machineevents.entity.MachineEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MachineEventRepository extends JpaRepository<MachineEvent, Long> {

    Optional<MachineEvent> findByEventId(String eventId);
}
