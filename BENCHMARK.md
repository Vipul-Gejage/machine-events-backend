# Ingestion Benchmark

## System Specs
- CPU: Intel i5 (Laptop)
- RAM: 16 GB
- OS: Windows
- Java: OpenJDK 17

---

## Benchmark Scenario
- Ingest one batch of 1000 events
- Mix of:
    - New events
    - Duplicate events
    - Updated events
- Database: MySQL (local)

---

## Command Used
```bash
curl -X POST http://localhost:8080/events/batch \
  -H "Content-Type: application/json" \
  --data @events_1000.json
```
---
## Measured Results
| Metric          | Value           |
| --------------- |-----------------|
| Total events    | 1000            |
| Processing time | ~350–450 ms     |
| Result          |  Under 1 second |

---
## Optimizations Applied

- Batch processing (single request)
- DB-level aggregation
- Hash-based payload comparison
- Avoided per-event DB reads where possible