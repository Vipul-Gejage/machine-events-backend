package com.buyogo.machineevents.controller;

import com.buyogo.machineevents.dto.BatchIngestResponse;
import com.buyogo.machineevents.dto.EventRequest;
import com.buyogo.machineevents.dto.StatsResponse;
import com.buyogo.machineevents.dto.TopDefectLineResponse;
import com.buyogo.machineevents.service.EventIngestionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/events")
public class EventController {

    private final EventIngestionService service;

    public EventController(EventIngestionService service) {
        this.service = service;
    }

    @PostMapping("/batch")
    public BatchIngestResponse ingestBatch(
            @RequestBody List<EventRequest> events) {
        return service.ingestBatch(events);
    }

    @GetMapping("/stats")
    public StatsResponse getStats(
            @RequestParam String machineId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end
    ) {
        return service.getStats(machineId, start, end);
    }

    @GetMapping("/stats/top-defect-lines")
    public List<TopDefectLineResponse> getTopDefectLines(
            @RequestParam Instant from,
            @RequestParam Instant to,
            @RequestParam(defaultValue = "10") int limit) {

        return service.getTopDefectLines(from, to, limit);
    }



}
