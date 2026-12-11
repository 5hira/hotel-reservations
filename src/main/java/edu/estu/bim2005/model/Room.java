package edu.estu.bim2005.model;

import edu.estu.bim2005.annotation.NotBlank;
import edu.estu.bim2005.annotation.Range;

public record Room(
    int id,
    @NotBlank String roomNumber,
    RoomType type,
    @Range(min = 1, max = 10) int capacity,
    @Range(min = 100, max = 500_000) long nightlyRateCents,
    boolean maintenance
) {}