package com.buyogo.machineevents.controller;

import com.buyogo.machineevents.dto.BatchIngestResponse;
import com.buyogo.machineevents.dto.EventRequest;
import com.buyogo.machineevents.dto.StatsResponse;
import com.buyogo.machineevents.service.EventIngestionService;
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
            @RequestParam Instant start,
            @RequestParam Instant end) {

        return service.getStats(machineId, start, end);
    }

}
