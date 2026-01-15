# Backend Intern Assignment – Machine Events Processing

## Overview
This project implements a backend system to ingest, store, and analyze machine-generated events for a factory environment.
The system supports batch ingestion, deduplication and updates, time-window-based statistics, and ranking of production lines by defect count.

The implementation focuses on correctness, thread safety, performance, and explainability.

---

## Tech Stack
- Language: Java 17
- Framework: Spring Boot
- Database: MySQL (H2 for tests)
- ORM: Spring Data JPA (Hibernate)
- Build Tool: Maven
- Testing: JUnit 5, Spring Boot Test

---

## Architecture

Controller (REST APIs)  
↓  
Service (Business logic, validation, dedupe rules)  
↓  
Repository (JPA + aggregation queries)  
↓  
Database (MySQL / H2)

### Why this architecture?
- Clear separation of concerns
- Business rules isolated in service layer
- Database used for concurrency control and aggregation
- Easy to test and reason about

---

## Data Model

### Table: `machine_events`

| Column            | Purpose                       |
|-------------------|-------------------------------|
| event_id (unique) | Deduplication key             |
| machine_id        | Machine identifier            |
| event_time        | Used for stats query windows  |
| received_time     | Used to resolve updates       |
| duration_ms       | Validation and future metrics |
| defect_count      | Defect calculations           |
| payload_hash      | Fast payload comparison       |

A unique constraint on `event_id` ensures thread safety during concurrent ingestion.

---

## Deduplication & Update Logic

For each incoming event:

1. If eventId does not exist → Insert (ACCEPTED)
2. If same eventId + identical payload → Ignore (DEDUPED)
3. If same eventId + different payload:
    - Newer receivedTime → Update (UPDATED)
    - Older receivedTime → Ignore

Payload comparison is done using a SHA-256 hash of relevant fields.

---

## Validation Rules

- `durationMs < 0` or > `6 hours` → Rejected
- `eventTime > now + 15 minutes` → Rejected
- `defectCount = -1` → Stored but ignored in defect calculations

Rejected events do not block batch ingestion.

---

## Thread Safety

Thread safety is achieved via:
- Database-level unique constraint on event_id
- Transactional boundaries in service layer
- No shared mutable in-memory state

Concurrency tests simulate multiple parallel ingestion requests.

---

## APIs

### 1. Batch Ingestion
`POST /events/batch`

- Accepts list of events
- Partial failures allowed
- Returns counts of accepted, deduped, updated, rejected events

---

### 2. Stats Query
`GET /events/stats?machineId=&start=&end=`

- Uses `eventTime`
- Start inclusive, end exclusive
- Returns:
    - eventsCount
    - defectsCount (ignoring -1)
    - avgDefectRate (defects/hour)
    - status (Healthy / Warning)

---

### 3. Top Defect Lines
`GET /events/stats/top-defect-lines?from=&to=&limit=
`
Assumption:
- `lineId` is derived from `machineId` prefix (e.g., `L1-M-001` → `L1`)

Returns:
- lineId
- totalDefects
- eventCount
- defectsPercent (per 100 events)

---

## Performance Strategy

- Batch ingestion
- DB-level aggregation (COUNT / SUM)
- Hash-based payload comparison
- Minimal object allocation inside loops

---

## Tests

The test suite covers:
- Deduplication
- Update vs ignore
- Validation failures
- Defect count = -1 handling
- Time window boundaries
- Thread safety with concurrent ingestion

H2 in-memory database is used for fast, isolated testing.

---

## Setup & Run Instructions

### Run locally
```bash
mvn spring-boot:run
```

### Run locally
```bash
mvn test
```
---
## Improvements With More Time

- Add pagination for stats endpoints
- Introduce proper factory/line entity model
- Add index optimizations for large datasets
- Support streaming ingestion (Kafka)
- Add API-level validation annotations