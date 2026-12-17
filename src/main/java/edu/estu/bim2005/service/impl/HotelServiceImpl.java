package edu.estu.bim2005.service.impl;

import edu.estu.bim2005.exceptions.BusinessRuleException;
import edu.estu.bim2005.exceptions.ValidationException;
import edu.estu.bim2005.model.Guest;
import edu.estu.bim2005.model.Reservation;
import edu.estu.bim2005.model.ReservationStatus;
import edu.estu.bim2005.model.Room;
import edu.estu.bim2005.repo.NoTransactionRunner;
import edu.estu.bim2005.repo.Repository;
import edu.estu.bim2005.repo.TransactionRunner;
import edu.estu.bim2005.service.HotelService;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class HotelServiceImpl implements HotelService {

    private static final EnumSet<ReservationStatus> ACTIVE_STATUSES =
            EnumSet.of(ReservationStatus.CONFIRMED, ReservationStatus.CHECKED_IN);

    private final Repository<Room, Integer> roomRepo;
    private final Repository<Guest, Integer> guestRepo;
    private final Repository<Reservation, Integer> reservationRepo;
    private final TransactionRunner tx;

    public HotelServiceImpl() {
        this(
            new InMemoryRepository<>(Room::id,
                    (r, id) -> new Room(id, r.roomNumber(), r.type(), r.capacity(),
                            r.nightlyRateCents(), r.maintenance())),
            new InMemoryRepository<>(Guest::id,
                    (g, id) -> new Guest(id, g.fullName(), g.email(), g.phone(), g.city())),
            new InMemoryRepository<>(Reservation::id,
                    (res, id) -> new Reservation(id, res.roomId(), res.guestId(), res.checkIn(),
                            res.checkOut(), res.guestCount(), res.totalPriceCents(), res.status())),
            new NoTransactionRunner()
        );
    }

    public HotelServiceImpl(
            Repository<Room, Integer> roomRepo,
            Repository<Guest, Integer> guestRepo,
            Repository<Reservation, Integer> reservationRepo) {
        this(roomRepo, guestRepo, reservationRepo, new NoTransactionRunner());
    }

    public HotelServiceImpl(
            Repository<Room, Integer> roomRepo,
            Repository<Guest, Integer> guestRepo,
            Repository<Reservation, Integer> reservationRepo,
            TransactionRunner tx) {
        this.roomRepo = roomRepo;
        this.guestRepo = guestRepo;
        this.reservationRepo = reservationRepo;
        this.tx = tx != null ? tx : new NoTransactionRunner();
    }

    @Override
    public Room addRoom(Room room) {
        if (room == null) {
            throw new ValidationException("Room cannot be null.");
        }
        return tx.inTransaction(() -> {
            if (room.id() > 0 && roomRepo.existsById(room.id())) {
                throw new BusinessRuleException("Room already exists with id: " + room.id());
            }
            return roomRepo.save(room);
        });
    }

    @Override
    public void deleteRoom(int roomId) {
        tx.inTransactionRunnable(() -> {
            if (!roomRepo.existsById(roomId)) {
                throw new BusinessRuleException("Room not found: " + roomId);
            }
            boolean hasActive = reservationRepo.findAll().stream()
                    .anyMatch(r -> r.roomId() == roomId && ACTIVE_STATUSES.contains(r.status()));
            if (hasActive) {
                throw new BusinessRuleException("Cannot delete room with active reservations.");
            }
            roomRepo.deleteById(roomId);
        });
    }

    @Override
    public Optional<Room> findRoomById(int roomId) {
        return roomRepo.findById(roomId);
    }

    @Override
    public List<Room> getAllRooms() {
        return roomRepo.findAll();
    }

    @Override
    public List<Room> filterAndSortRooms(Predicate<Room> filter, Comparator<Room> sortOrder) {
        Stream<Room> stream = roomRepo.findAll().stream();
        if (filter != null) {
            stream = stream.filter(filter);
        }
        if (sortOrder != null) {
            stream = stream.sorted(sortOrder);
        }
        return stream.toList();
    }

    @Override
    public Guest addGuest(Guest guest) {
        if (guest == null) {
            throw new ValidationException("Guest cannot be null.");
        }
        return tx.inTransaction(() -> {
            if (guest.id() > 0 && guestRepo.existsById(guest.id())) {
                throw new BusinessRuleException("Guest already exists with id: " + guest.id());
            }
            return guestRepo.save(guest);
        });
    }

    @Override
    public void deleteGuest(int guestId) {
        tx.inTransactionRunnable(() -> {
            if (!guestRepo.existsById(guestId)) {
                throw new BusinessRuleException("Guest not found: " + guestId);
            }
            boolean hasActive = reservationRepo.findAll().stream()
                    .anyMatch(r -> r.guestId() == guestId && ACTIVE_STATUSES.contains(r.status()));
            if (hasActive) {
                throw new BusinessRuleException("Cannot delete guest with active reservations.");
            }
            guestRepo.deleteById(guestId);
        });
    }

    @Override
    public Optional<Guest> findGuestById(int guestId) {
        return guestRepo.findById(guestId);
    }

    @Override
    public List<Guest> getAllGuests() {
        return guestRepo.findAll();
    }

    @Override
    public Reservation createReservation(
            int guestId, int roomId, LocalDate checkIn, LocalDate checkOut, int guestCount) {
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn) || guestCount <= 0) {
            throw new ValidationException("Invalid reservation dates or guest count.");
        }

        return tx.inTransaction(() -> {
            Room room = roomRepo.findById(roomId)
                    .orElseThrow(() -> new BusinessRuleException("Room not found: " + roomId));
            if (room.maintenance()) {
                throw new BusinessRuleException("Room is under maintenance: " + roomId);
            }
            if (!guestRepo.existsById(guestId)) {
                throw new BusinessRuleException("Guest not found: " + guestId);
            }
            if (guestCount > room.capacity()) {
                throw new BusinessRuleException(
                        "Guest count exceeds room capacity: " + guestCount + " > " + room.capacity());
            }
            if (!isRoomAvailable(roomId, checkIn, checkOut)) {
                throw new BusinessRuleException("Room is already booked for these dates.");
            }

            long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
            long totalPriceCents = nights * room.nightlyRateCents();
            Reservation reservation = new Reservation(
                    0, roomId, guestId, checkIn, checkOut, guestCount,
                    totalPriceCents, ReservationStatus.CONFIRMED);
            return reservationRepo.save(reservation);
        });
    }

    @Override
    public void checkIn(int reservationId) {
        tx.inTransactionRunnable(() -> {
            Reservation r = reservationRepo.findById(reservationId)
                    .orElseThrow(() -> new BusinessRuleException("Reservation not found: " + reservationId));
            if (r.status() != ReservationStatus.CONFIRMED) {
                throw new BusinessRuleException("Only CONFIRMED reservations can be checked in.");
            }
            reservationRepo.save(new Reservation(
                    r.id(), r.roomId(), r.guestId(), r.checkIn(), r.checkOut(),
                    r.guestCount(), r.totalPriceCents(), ReservationStatus.CHECKED_IN));
        });
    }

    @Override
    public void checkOut(int reservationId) {
        tx.inTransactionRunnable(() -> {
            Reservation r = reservationRepo.findById(reservationId)
                    .orElseThrow(() -> new BusinessRuleException("Reservation not found: " + reservationId));
            if (r.status() != ReservationStatus.CHECKED_IN) {
                throw new BusinessRuleException("Only CHECKED_IN reservations can be checked out.");
            }
            reservationRepo.save(new Reservation(
                    r.id(), r.roomId(), r.guestId(), r.checkIn(), r.checkOut(),
                    r.guestCount(), r.totalPriceCents(), ReservationStatus.CHECKED_OUT));
        });
    }

    @Override
    public void cancelReservation(int reservationId) {
        tx.inTransactionRunnable(() -> {
            Reservation existing = reservationRepo.findById(reservationId)
                    .orElseThrow(() -> new BusinessRuleException("Reservation not found: " + reservationId));
            if (existing.status() != ReservationStatus.CONFIRMED) {
                throw new BusinessRuleException("Only CONFIRMED reservations can be cancelled.");
            }
            reservationRepo.save(new Reservation(
                    existing.id(), existing.roomId(), existing.guestId(),
                    existing.checkIn(), existing.checkOut(), existing.guestCount(),
                    existing.totalPriceCents(), ReservationStatus.CANCELLED));
        });
    }

    @Override
    public Optional<Reservation> findReservationById(int reservationId) {
        return reservationRepo.findById(reservationId);
    }

    @Override
    public List<Reservation> getAllReservations() {
        return reservationRepo.findAll();
    }

    @Override
    public List<Room> findAvailableRooms(LocalDate checkIn, LocalDate checkOut, int guestCount) {
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new ValidationException("Invalid check-in or check-out dates.");
        }
        if (guestCount <= 0) {
            throw new ValidationException("Guest count must be greater than zero.");
        }
        return roomRepo.findAll().stream()
                .filter(room -> !room.maintenance())
                .filter(room -> room.capacity() >= guestCount)
                .filter(room -> isRoomAvailable(room.id(), checkIn, checkOut))
                .toList();
    }

    private boolean isRoomAvailable(int roomId, LocalDate checkIn, LocalDate checkOut) {
        return reservationRepo.findAll().stream().noneMatch(r -> r.roomId() == roomId
                && ACTIVE_STATUSES.contains(r.status())
                && checkIn.isBefore(r.checkOut())
                && checkOut.isAfter(r.checkIn()));
    }

    private static final class InMemoryRepository<T> implements Repository<T, Integer> {
        private final Map<Integer, T> store = new ConcurrentHashMap<>();
        private final AtomicInteger idSequence = new AtomicInteger(0);
        private final Function<T, Integer> idExtractor;
        private final BiFunction<T, Integer, T> idAssigner;

        InMemoryRepository(Function<T, Integer> idExtractor, BiFunction<T, Integer, T> idAssigner) {
            this.idExtractor = idExtractor;
            this.idAssigner = idAssigner;
        }

        @Override
        public T save(T entity) {
            if (entity == null) {
                throw new ValidationException("Cannot save a null record.");
            }
            Integer currentId = idExtractor.apply(entity);
            int finalId;
            T toStore;
            if (currentId == null || currentId <= 0) {
                finalId = idSequence.incrementAndGet();
                toStore = idAssigner.apply(entity, finalId);
            } else {
                finalId = currentId;
                toStore = entity;
                idSequence.accumulateAndGet(finalId, Math::max);
            }
            store.put(finalId, toStore);
            return toStore;
        }

        @Override
        public Optional<T> findById(Integer id) {
            return id == null ? Optional.empty() : Optional.ofNullable(store.get(id));
        }

        @Override
        public List<T> findAll() {
            List<T> list = new ArrayList<>(store.values());
            list.sort(Comparator.comparingInt(e -> {
                Integer id = idExtractor.apply(e);
                return id != null ? id : 0;
            }));
            return list;
        }

        @Override
        public boolean existsById(Integer id) {
            return id != null && store.containsKey(id);
        }

        @Override
        public boolean deleteById(Integer id) {
            return id != null && store.remove(id) != null;
        }

        @Override
        public long count() {
            return store.size();
        }
    }
}