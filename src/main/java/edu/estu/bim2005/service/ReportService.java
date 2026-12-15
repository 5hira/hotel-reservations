package edu.estu.bim2005.service;

import java.nio.file.Path;
import java.util.Map;
import java.util.List;

import edu.estu.bim2005.model.RoomType;//we can also write it like edu.estu.bim2005.model.*;
import edu.estu.bim2005.model.Guest;//in that way we import all classes

public interface ReportService {
    Map<RoomType, Long> revenueByRoomType();
    List<Guest> topGuestsTop5();
    double occupancyToday();
    void CVSexport(Path targetPath);
}