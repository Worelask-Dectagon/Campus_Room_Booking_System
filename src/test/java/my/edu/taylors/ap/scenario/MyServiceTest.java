package my.edu.taylors.ap.scenario;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.RoomBookingService;
import my.edu.taylors.ap.scenario.rooms.Booking;
import my.edu.taylors.ap.scenario.rooms.Room;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.BlockedDayException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.InvalidSlotException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.CapacityException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.BookingConflictException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 *    TODO [B1] Unit tests for YOUR service class. The house rules are deterministic Java, so they
 * must be tested WITHOUT the model. Use a fixed Clock for rules that depend on time:
 *
 * <pre>{@code
 * RenewalService s = new RenewalService(books, new RenewalRules(2, 14), at("2026-11-02T15:00"));
 * LocalDate due = s.renew("S2026001", "LB-00412");
 * assertEquals(LocalDate.parse("2026-11-16"), due);
 * }</pre>
 * Minimum for Part B: one test per house rule (K1-K4 / M1-M4 / ...), including the boundary values.
 */





import static org.junit.jupiter.api.Assertions.*;

class MyServiceTest {

    static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");

    @TempDir
    Path tempDir;

    private JsonStore<Room> rooms;
    private JsonStore<Booking> bookings;
    private RoomBookingService service;

    // Creates a fixed clock for predictable time-based tests.
    static Clock at(String isoLocal) {
        return Clock.fixed(
                LocalDateTime.parse(isoLocal).atZone(KL).toInstant(), KL);
    }

    // Prepare temporary room and booking data before every test.
    @BeforeEach
    void setUp() throws DataAccessException {

        rooms = JsonStore.of(tempDir.resolve("rooms.json"), Room.class);
        bookings = JsonStore.of(tempDir.resolve("bookings.json"), Booking.class);

        rooms.saveAll(List.of(
                new Room("C7.03", "LAB", 30, true),
                new Room("D5.04", "DISCUSSION", 8, false)
        ));

        bookings.saveAll(List.<Booking>of());

        service = new RoomBookingService(
                rooms, bookings, at("2026-11-02T08:00"));
    }

    // Helper method to validate a booking through our custom service.
    private void validate(
            String roomCode,
            String date,
            String start,
            String end,
            int groupSize)
            throws DataAccessException, RuleViolationException {

        service.validateBooking(
                roomCode,
                LocalDate.parse(date),
                LocalTime.parse(start),
                LocalTime.parse(end),
                groupSize);
    }

    // Retained original fixed-clock test.
    @Test
    void fixedClockExample() {
        assertEquals(15,
                LocalDateTime.now(at("2026-11-02T15:00")).getHour());
    }

    // ================= R1: BLOCKED DAY =================

    @Test
    void r1_blocksOddRoomOnThursday() {

        assertThrows(BlockedDayException.class,
                () -> validate("C7.03", "2026-11-05",
                        "10:00", "11:00", 10));
    }

    @Test
    void r1_allowsOddRoomOnOtherDaysAndEvenRoomOnThursday() {

        // Odd room is allowed on Wednesday.
        assertDoesNotThrow(() ->
                validate("C7.03", "2026-11-04",
                        "10:00", "11:00", 10));

        // Even room is allowed on Thursday.
        assertDoesNotThrow(() ->
                validate("D5.04", "2026-11-05",
                        "10:00", "11:00", 6));
    }

    // ================= R2: BOOKING SLOTS =================

    @Test
    void r2_acceptsOpeningClosingAndDurationBoundaries() {

        // Earliest permitted start and minimum duration.
        assertDoesNotThrow(() ->
                validate("D5.04", "2026-11-03",
                        "08:00", "08:30", 6));

        // Latest permitted ending time.
        assertDoesNotThrow(() ->
                validate("D5.04", "2026-11-03",
                        "21:30", "22:00", 6));

        // Maximum permitted duration: 3 hours.
        assertDoesNotThrow(() ->
                validate("D5.04", "2026-11-03",
                        "10:00", "13:00", 6));
    }

    @Test
    void r2_rejectsInvalidBookingSlots() {

        // Before opening time.
        assertThrows(InvalidSlotException.class,
                () -> validate("D5.04", "2026-11-03",
                        "07:30", "08:00", 6));

        // Start time is not on the hour or half hour.
        assertThrows(InvalidSlotException.class,
                () -> validate("D5.04", "2026-11-03",
                        "10:15", "11:15", 6));

        // Duration exceeds 3 hours.
        assertThrows(InvalidSlotException.class,
                () -> validate("D5.04", "2026-11-03",
                        "10:00", "13:30", 6));

        // Booking ends after closing time.
        assertThrows(InvalidSlotException.class,
                () -> validate("D5.04", "2026-11-03",
                        "22:00", "22:30", 6));
    }

    @Test
    void r2_enforcesSixHoursAdvanceNotice()
            throws DataAccessException {

        // Exactly six hours in advance: accepted.
        assertDoesNotThrow(() ->
                validate("D5.04", "2026-11-02",
                        "14:00", "15:00", 6));

        // One second less than six hours: rejected.
        RoomBookingService laterService = new RoomBookingService(
                rooms, bookings, at("2026-11-02T08:00:01"));

        assertThrows(InvalidSlotException.class,
                () -> laterService.validateBooking(
                        "D5.04",
                        LocalDate.parse("2026-11-02"),
                        LocalTime.parse("14:00"),
                        LocalTime.parse("15:00"),
                        6));
    }

    // ================= R3: CAPACITY =================

    @Test
    void r3_enforcesCapacityAndRoundsDown() {

        // 80% of 8 = 6.4, rounded down to 6.
        assertDoesNotThrow(() ->
                validate("D5.04", "2026-11-03",
                        "10:00", "11:00", 6));

        assertThrows(CapacityException.class,
                () -> validate("D5.04", "2026-11-03",
                        "10:00", "11:00", 7));

        // 80% of 30 = 24.
        assertDoesNotThrow(() ->
                validate("C7.03", "2026-11-03",
                        "10:00", "11:00", 24));

        assertThrows(CapacityException.class,
                () -> validate("C7.03", "2026-11-03",
                        "10:00", "11:00", 25));
    }

    // ================= R4: BOOKING CONFLICTS =================

    @Test
    void r4_rejectsOverlappingBookings()
            throws DataAccessException {

        bookings.saveAll(List.of(
                new Booking("BK-0001", "D5.04",
                        "2026-11-06", "10:00", "11:00",
                        4, "S001")
        ));

        assertThrows(BookingConflictException.class,
                () -> validate("D5.04", "2026-11-06",
                        "10:30", "11:30", 4));
    }

    @Test
    void r4_allowsBackToBackBookingsAndDifferentRooms()
            throws DataAccessException {

        bookings.saveAll(List.of(
                new Booking("BK-0001", "D5.04",
                        "2026-11-06", "10:00", "11:00",
                        4, "S001")
        ));

        // Starting when the previous booking ends is allowed.
        assertDoesNotThrow(() ->
                validate("D5.04", "2026-11-06",
                        "11:00", "12:00", 4));

        // Same time in a different room is allowed.
        assertDoesNotThrow(() ->
                validate("C7.03", "2026-11-06",
                        "10:00", "11:00", 4));
    }
}
