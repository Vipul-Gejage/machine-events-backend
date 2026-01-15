package com.buyogo.machineevents.service;

import com.buyogo.machineevents.BaseIntegrationTest;
import com.buyogo.machineevents.dto.EventRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class EventIngestionServiceTest extends BaseIntegrationTest {

    @Autowired
    private EventIngestionService service;

    private EventRequest baseEvent() {
        EventRequest e = new EventRequest();
        e.setEventId("E-1");
        e.setMachineId("L1-M-1");
        e.setEventTime(Instant.now().minusSeconds(60));
        e.setDurationMs(1000);
        e.setDefectCount(1);
        return e;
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
}
