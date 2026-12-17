# Hotel Reservation & Reporting System

A Java command-line hotel reservation and management application built with **Java 25** and **Maven**. It supports room and guest management, booking with date-overlap and maintenance validation, check-in/check-out/cancel workflows, Stream-based reporting, atomic CSV export, and pluggable persistence (`file` JSON and `db` H2 JDBC).

---

## Features

- **Room & Guest Management:** Add, list, filter available rooms, and safely delete rooms/guests with active-reservation guards (`CONFIRMED` and `CHECKED_IN`).
- **Reservation & Business Rules:**
  - Strict `[checkIn, checkOut)` date-overlap prevention.
  - Room capacity and maintenance flag enforcement.
  - Integer-cents pricing (`totalPriceCents`) to avoid floating-point rounding errors.
  - Full lifecycle management: `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`.
- **Stream-Based Reports & Export:**
  - `revenueByRoomType()` — Total revenue grouped by `RoomType` (excluding cancelled reservations).
  - `topGuestsTop5()` — Top 5 guests ranked by total spending.
  - `occupancyToday()` — Daily occupancy ratio (`0.0–1.0`, rendered as a percentage in the CLI).
  - `CVSexport(Path)` — UTF-8 atomic CSV export using a temp file and `ATOMIC_MOVE` (with `REPLACE_EXISTING` fallback).
- **CLI & Custom Annotations:** Custom runtime annotations (`@NotBlank`, `@Range`, `@Command`) with reflection-based validation (`AnnotationValidator`) and command routing (`CommandDispatcher`).
- **Pluggable Persistence:**
  - `--storage file` (default): `FileRepository` (JSON with `ConcurrentHashMap`, `AtomicInteger`, atomic temp-file writes) plus background `AutoSaver` daemon and JVM shutdown hook.
  - `--storage db`: `JdbcRepository` backed by embedded **H2** (`jdbc:h2:file:<dataDir>/hotel`) with synchronized manual transactions (`Database` / `TransactionRunner`).

---

## Build & Run

### Prerequisites
- Java 25
- Maven Wrapper (`./mvnw` or `.\mvnw.cmd`)

### Run Tests
```bash
./mvnw test
```

### Package Executable JAR
```bash
./mvnw clean package
```

### Launch Options
```bash
java -jar target/hotel.jar --help
java -jar target/hotel.jar --version
java -jar target/hotel.jar --storage file --data-dir ./data
java -jar target/hotel.jar --storage db --data-dir ./data
```
*(The `HOTEL_DATA_DIR` environment variable sets the default data directory when `--data-dir` is omitted.)*

### Sample Interactive Session
```text
hotel> room add 101 STANDARD 2 10000
Added room #1 (101, STANDARD, cap=2, rate=$100.00, maintenance=false)
hotel> room add 102 DELUXE 3 15000
Added room #2 (102, DELUXE, cap=3, rate=$150.00, maintenance=false)
hotel> guest add "Hiranur Ersoy" hira@estu.edu.tr 5551234567 "Eskisehir"
Registered guest #1: Hiranur Ersoy (hira@estu.edu.tr, Eskisehir)
hotel> reserve 1 1 2026-12-20 2026-12-23 2
Reservation #1 CONFIRMED (guest=1, room=1, 2026-12-20 to 2026-12-23, total=$300.00)
hotel> checkin 1
Checked in reservation #1
hotel> reservations
hotel> report revenue
hotel> report top-guests
hotel> report occupancy
hotel> report export report.csv
hotel> exit
```

---

## Data Structure Justifications

- **`ConcurrentHashMap<Integer, T>`:** Stores entities keyed by ID in `FileRepository` and in-memory test repositories for `O(1)` average-time lookup and thread-safe background auto-save flushes.
- **`AtomicInteger`:** Provides lock-free, monotonic ID generation that recovers `MAX(id)` from JSON or H2 across restarts.
- **`EnumSet<ReservationStatus>`:** Compactly represents active/blocking reservation statuses (`CONFIRMED`, `CHECKED_IN`) for overlap and delete-protection guards.
- **`Predicate<Room>` & `Comparator<Room>`:** Enable composable room filtering and sorting without duplicating query methods.
- **Java Streams (`Collectors.groupingBy`, `sorted`, `limit`):** Express revenue aggregation, top-guest ranking, and occupancy calculation cleanly and declaratively in `ReportServiceImpl`.

---

## Team Contributions

- **Hiranur Ersoy (`feat/cli-annotations`, `feat/final-integration`) — CLI, Annotations, Domain & Final Integration:** Maven setup, domain records (`Room`, `Guest`, `Reservation`) & enums, custom annotations (`@NotBlank`, `@Range`, `@Command`), `AnnotationValidator`, `CliUsageException`, `CliOptions`, `CommandDispatcher`, `HotelCommands`, `ReplShell`, `Main` integration wiring, repository/service alignment & integration fixes, CLI/annotation/integration tests, and final `README.md` updates.
- **Mohamed Habib Mohamed (`feat/storage-jdbc`) — Storage, Concurrency & H2 JDBC:** Generic `Repository<T, ID>` interface, custom exceptions (`BusinessRuleException`, `StorageException`, `ValidationException`), `FileRepository` with atomic temp-file writes, `AutoSaver` scheduled daemon + shutdown hook, `TransactionRunner` / `NoTransactionRunner`, embedded H2 `Database`, `JdbcRepository`, and `JdbcStorage`.
- **Bejan İlon Gökçen (`feat/service-reports`) — Business Logic, Stream Reports & Service Tests:** `HotelService` & `ReportService` contracts, `HotelServiceImpl` booking/overlap/pricing/lifecycle rules, `ReportServiceImpl` Stream reports & CSV export, `HotelServiceImplTest`, `ReportServiceImplTest`, and initial `README.md`.