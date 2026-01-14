package com.buyogo.machineevents.repository;

import com.buyogo.machineevents.entity.MachineEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Pageable;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MachineEventRepository extends JpaRepository<MachineEvent, Long> {
    Optional<MachineEvent> findByEventId(String eventId);
    @Query("""
    SELECT 
        COUNT(e),
        COALESCE(SUM(
            CASE 
                WHEN e.defectCount >= 0 THEN e.defectCount 
                ELSE 0 
            END
        ), 0)
    FROM MachineEvent e
    WHERE e.machineId = :machineId
      AND e.eventTime >= :start
      AND e.eventTime < :end
""")
    List<Object[]> aggregateStats(
            @Param("machineId") String machineId,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query("""
    SELECT 
        SUBSTRING_INDEX(e.machineId, '-', 1) AS lineId,
        COUNT(e) AS eventCount,
        COALESCE(SUM(
            CASE 
                WHEN e.defectCount >= 0 THEN e.defectCount 
                ELSE 0 
            END
        ), 0) AS totalDefects
    FROM MachineEvent e
    WHERE e.eventTime >= :from
      AND e.eventTime < :to
    GROUP BY lineId
    ORDER BY totalDefects DESC
""")
    List<Object[]> findTopDefectLines(
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable
    );


}
