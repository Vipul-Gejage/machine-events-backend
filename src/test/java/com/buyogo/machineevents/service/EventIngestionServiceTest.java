package com.buyogo.machineevents.service;

import com.buyogo.machineevents.BaseIntegrationTest;
import com.buyogo.machineevents.dto.EventRequest;
import com.buyogo.machineevents.repository.MachineEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class EventIngestionServiceTest extends BaseIntegrationTest {

    @Autowired
    private EventIngestionService service;
    @Autowired
    private MachineEventRepository repository;


    private EventRequest baseEvent() {
        EventRequest e = new EventRequest();
        e.setEventId("E-1");
        e.setMachineId("L1-M-1");
        e.setEventTime(Instant.now().minusSeconds(60));
        e.setDurationMs(1000);
        e.setDefectCount(1);
        return e;
    }

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    // 1️⃣ Identical duplicate → deduped
    @Test
    void identicalEventShouldBeDeduped() {
        EventRequest e = baseEvent();

        assertEquals(IngestResult.ACCEPTED, service.ingestSingle(e));
        assertEquals(IngestResult.DEDUPED, service.ingestSingle(e));
    }

    // 2️⃣ Invalid duration rejected
    @Test
    void invalidDurationShouldBeRejected() {
        EventRequest e = baseEvent();
        e.setDurationMs(-10);

        assertThrows(IllegalArgumentException.class,
                () -> service.ingestSingle(e));
    }

    // 3️⃣ Future eventTime rejected
    @Test
    void futureEventTimeShouldBeRejected() {
        EventRequest e = baseEvent();
        e.setEventTime(Instant.now().plusSeconds(3600));

        assertThrows(IllegalArgumentException.class,
                () -> service.ingestSingle(e));
    }

    // 4️⃣ Defect count -1 ignored in stats
    @Test
    void defectMinusOneIgnoredInStats() {
        EventRequest e = baseEvent();
        e.setDefectCount(-1);
        service.ingestSingle(e);

        var stats = service.getStats(
                "L1-M-1",
                Instant.now().minusSeconds(3600),
                Instant.now()
        );

        assertEquals(0, stats.getDefectsCount());
    }

    // 5️⃣ Different payload + newer receivedTime → update
    @Test
    void newerPayloadShouldUpdate() {
        EventRequest e = baseEvent();
        service.ingestSingle(e);

        EventRequest updated = baseEvent();
        updated.setDurationMs(2000);

        assertEquals(IngestResult.UPDATED, service.ingestSingle(updated));
    }

    // 6️⃣ start inclusive, end exclusive
    @Test
    void startInclusiveEndExclusive() {
        Instant start = Instant.now().minusSeconds(100);
        Instant end = Instant.now().minusSeconds(50);

        EventRequest e = baseEvent();
        e.setEventTime(start);
        service.ingestSingle(e);

        var stats = service.getStats("L1-M-1", start, end);
        assertEquals(1, stats.getEventsCount());

        var stats2 = service.getStats("L1-M-1", start, start);
        assertEquals(0, stats2.getEventsCount());
    }

    @Test
    void concurrentIngestionShouldBeThreadSafe() throws Exception {

        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);

        EventRequest e = baseEvent();

        List<Callable<IngestResult>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            tasks.add(() -> service.ingestSingle(e));
        }

        List<Future<IngestResult>> results = executor.invokeAll(tasks);
        executor.shutdown();

        long acceptedCount = results.stream()
                .filter(f -> {
                    try {
                        return f.get() == IngestResult.ACCEPTED;
                    } catch (Exception ex) {
                        return false;
                    }
                })
                .count();

        assertEquals(1, acceptedCount);
    }


}
