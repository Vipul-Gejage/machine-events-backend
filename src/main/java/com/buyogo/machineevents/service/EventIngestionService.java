package com.buyogo.machineevents.service;

import com.buyogo.machineevents.dto.EventRequest;
import com.buyogo.machineevents.dto.BatchIngestResponse;
import com.buyogo.machineevents.dto.StatsResponse;
import com.buyogo.machineevents.dto.TopDefectLineResponse;
import com.buyogo.machineevents.entity.MachineEvent;
import com.buyogo.machineevents.repository.MachineEventRepository;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import org.springframework.data.domain.Pageable;
import java.time.Instant;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class EventIngestionService {

    private final MachineEventRepository repository;

    public EventIngestionService(MachineEventRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public IngestResult ingestSingle(EventRequest request) {

        // 1. Validation
        validate(request);

        String payloadHash = computePayloadHash(request);
        Instant now = Instant.now();

        Optional<MachineEvent> existingOpt =
                repository.findByEventId(request.getEventId());

        // 2. New event
        if (existingOpt.isEmpty()) {
            MachineEvent event = toEntity(request, payloadHash, now);
            try {
                repository.save(event);
                return IngestResult.ACCEPTED;
            } catch (DataIntegrityViolationException ex) {
                // Another thread inserted same eventId
                return IngestResult.DEDUPED;
            }

        }

        MachineEvent existing = existingOpt.get();

// 3. Same payload → dedupe (NO update, NO time check)
        if (existing.getPayloadHash().equals(payloadHash)) {
            return IngestResult.DEDUPED;
        }

// 4. Different payload → update only if newer
        if (now.isAfter(existing.getReceivedTime())) {
            existing.setEventTime(request.getEventTime());
            existing.setMachineId(request.getMachineId());
            existing.setDurationMs(request.getDurationMs());
            existing.setDefectCount(request.getDefectCount());
            existing.setPayloadHash(payloadHash);
            existing.setReceivedTime(now);

            repository.save(existing);
            return IngestResult.UPDATED;
        }

        // 5. Older event → ignore
        return IngestResult.IGNORED;
    }

    public BatchIngestResponse ingestBatch(List<EventRequest> requests) {

        BatchIngestResponse response = new BatchIngestResponse();

        for (EventRequest request : requests) {
            try {
                IngestResult result = ingestSingle(request);

                switch (result) {
                    case ACCEPTED -> response.incrementAccepted();
                    case DEDUPED -> response.incrementDeduped();
                    case UPDATED -> response.incrementUpdated();
                    case IGNORED -> response.incrementDeduped();
                }

            } catch (IllegalArgumentException ex) {
                response.incrementRejected(
                        request.getEventId(),
                        ex.getMessage()
                );
            }
        }

        return response;
    }


    private void validate(EventRequest request) {
        if (request.getDurationMs() < 0 ||
                request.getDurationMs() > Duration.ofHours(6).toMillis()) {
            throw new IllegalArgumentException("INVALID_DURATION");
        }

        if (request.getEventTime()
                .isAfter(Instant.now().plus(Duration.ofMinutes(15)))) {
            throw new IllegalArgumentException("EVENT_TIME_IN_FUTURE");
        }
    }

    private String computePayloadHash(EventRequest r) {
        String raw = r.getEventId()
                + r.getMachineId()
                + r.getEventTime()
                + r.getDurationMs()
                + r.getDefectCount();
        return DigestUtils.sha256Hex(raw);
    }

    private MachineEvent toEntity(EventRequest r,
                                  String hash,
                                  Instant receivedTime) {
        MachineEvent e = new MachineEvent();
        e.setEventId(r.getEventId());
        e.setMachineId(r.getMachineId());
        e.setEventTime(r.getEventTime().truncatedTo(ChronoUnit.MILLIS));
        e.setDurationMs(r.getDurationMs());
        e.setDefectCount(r.getDefectCount());
        e.setPayloadHash(hash);
        e.setReceivedTime(receivedTime.truncatedTo(ChronoUnit.MILLIS));
        return e;
    }

    public StatsResponse getStats(
            String machineId,
            Instant start,
            Instant end) {

        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("INVALID_TIME_WINDOW");
        }

        List<Object[]> rows =
                repository.aggregateStats(machineId, start, end);

        long eventsCount = 0;
        long defectsCount = 0;

        if (!rows.isEmpty()) {
            Object[] row = rows.get(0);

            // IMPORTANT: cast via Number, NOT Long
            eventsCount = ((Number) row[0]).longValue();
            defectsCount = ((Number) row[1]).longValue();
        }

        double windowHours =
                Duration.between(start, end).toSeconds() / 3600.0;

        double avgDefectRate =
                windowHours > 0 ? defectsCount / windowHours : 0.0;

        String status =
                avgDefectRate < 2.0 ? "Healthy" : "Warning";

        return new StatsResponse(
                machineId,
                start,
                end,
                eventsCount,
                defectsCount,
                round(avgDefectRate),
                status
        );
    }

    public List<TopDefectLineResponse> getTopDefectLines(
            Instant from,
            Instant to,
            int limit) {

        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("INVALID_TIME_WINDOW");
        }

        Pageable pageable = (Pageable) PageRequest.of(0, limit);

        List<Object[]> rows =
                repository.findTopDefectLines(from, to, pageable);

        List<TopDefectLineResponse> result = new ArrayList<>();

        for (Object[] row : rows) {
            String lineId = (String) row[0];
            long eventCount = (long) row[1];
            long totalDefects = (long) row[2];

            double defectsPercent =
                    eventCount > 0
                            ? round((totalDefects * 100.0) / eventCount)
                            : 0.0;

            result.add(new TopDefectLineResponse(
                    lineId,
                    totalDefects,
                    eventCount,
                    defectsPercent
            ));
        }

        return result;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

}
