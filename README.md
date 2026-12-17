# Hotel Reservation & Reporting System

A Java-based command-line hotel management application built with **Java 25** and **Maven**. It supports room and guest management, booking with date-overlap validation, check-in/check-out flows, stream-based reporting, CSV export, and pluggable persistence (`file` and `db`).

---

## Features

- **Room & Guest Management:** Add, update, list, filter, and safely delete rooms and guests with delete-protection guards.
- **Reservation & Business Rules:**
  - Strict `[checkIn, checkOut)` date-overlap prevention.
  - Capacity and maintenance validation.
  - Integer-cents pricing (`totalPriceCents`) to avoid floating-point rounding errors.
  - Full lifecycle management: `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`.
- **Stream-Based Reports & Export:**
  - `revenueByRoomType()` — Total revenue grouped by `RoomType` (excluding cancelled reservations).
  - `topGuestsTop5()` — Top 5 guests ranked by total spending.
  - `occupancyToday()` — Daily occupancy ratio calculated dynamically using `Supplier<LocalDate>`.
  - `CVSexport(Path)` — Atomic CSV export using `Locale.ROOT` and `ATOMIC_MOVE`.
- **CLI & Custom Annotations:** Custom runtime annotations (`@NotBlank`, `@Range`, `@Command`) with reflection-based validation and command routing.
- **Persistence:** Supports both JSON file storage (`FileRepository` with `ConcurrentHashMap`, `AtomicInteger`, and background auto-save) and JDBC (`JdbcRepository` with SQLite/H2).

---

## Build & Run

### Prerequisites
- Java 25
- Maven (or the included `./mvnw` wrapper)

### Run Tests
```bash
./mvnw test

./mvnw clean package
java -jar target/hotel.jar

java -jar target/hotel.jar --help
java -jar target/hotel.jar --version
java -jar target/hotel.jar --storage file --data-dir ./data
java -jar target/hotel.jar --storage db

> room add --number 101 --type STANDARD --capacity 2 --rate 10000
Room added (id=1, number=101, type=STANDARD)

> room add --number 102 --type DELUXE --capacity 3 --rate 15000
Room added (id=2, number=102, type=DELUXE)

> guest add --name "Bejan" --email "bejan@gmail.com" --phone "538 000 00 00" --city "Eskişehir"
Guest added (id=1, name=Bejan)

> reserve --room 1 --guest 1 --in 2026-09-10 --out 2026-09-13 --guests 2
Reservation created (id=1, totalPriceCents=30000, status=CONFIRMED)

> checkin --id 1
Reservation #1 checked in.

> report revenue
STANDARD: 30000

> report top-guests
1. Bejan (30000)

> report occupancy
Occupancy today: 0.50

> report export --path report.csv
CSV exported to report.csv

---

## Data Structure Justifications

- **`Map<Integer, T>` (`HashMap` / `ConcurrentHashMap`):** Used to store `rooms`, `guests`, and `reservations` keyed by entity ID for $O(1)$ average-time lookup during validation, booking, and reporting. `ConcurrentHashMap` ensures thread safety during background auto-save operations.
- **`AtomicInteger`:** Provides lock-free, thread-safe ID generation and recovery across restarts.
- **`EnumSet<ReservationStatus>`:** Offers a compact, fast, and readable way to define active/blocking statuses for delete-protection guards.
- **`Predicate<Room>` & `Comparator<Room>`:** Enable flexible, composable dynamic search and sorting without duplicating query methods.
- **Java Streams (`Collectors.groupingBy`, `sorted`, `limit`):** Used in `ReportServiceImpl` to express aggregation pipelines cleanly and declaratively for revenue, top guests, and occupancy calculations.

---

## Team Contributions

- **Member 1 — Mohamed Habib Mohamed (CLI, Annotations & Domain):** Maven setup, domain records (`Room`, `Guest`, `Reservation`) & enums, custom annotations (`@NotBlank`, `@Range`, `@Command`), `AnnotationValidator`, startup CLI parser, REPL loop, and CLI tests.
- **Member 2 — Hiranur Ersoy (Storage, Concurrency & JDBC Bonus):** Generic `Repository<T, ID>` interface, custom exceptions (`BusinessRuleException`, `ValidationException`, `StorageException`), `FileRepository` with atomic writes & background auto-save, `JdbcRepository` with manual transactions, and storage/JDBC tests.
- **Member 3 — Bejan İlon Gökçen (Business Logic, Streams & Docs):** `HotelService` & `ReportService` contracts, core booking/overlap/pricing rules, `checkIn`/`checkOut`/`cancel`, delete-protection guards, dynamic room filtering, 3 Stream reports & CSV export, `HotelServiceImplTest` & `ReportServiceImplTest`, and `README.md` documentation.
