package edu.estu.bim2005.model;

import edu.estu.bim2005.annotation.Range;
import java.time.LocalDate;

public record Reservation(
    int id,
    int roomId,
    int guestId,
    LocalDate checkIn,
    LocalDate checkOut,
    @Range(min = 1, max = 10) int guestCount,
    long totalPriceCents,
    ReservationStatus status
) {}