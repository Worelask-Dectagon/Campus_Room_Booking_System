package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.rooms.Booking;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

public class RoomBookingRules {

    // R1 Blocked day: rooms whose code ends in an ODD digit cannot be booked on Thursday
    public static boolean isBlockedDay(String roomCode, LocalDate date) {

        char lastDigit = roomCode.charAt(roomCode.length() - 1); // finds last digit
        boolean isOdd = Character.isDigit(lastDigit) && Character.getNumericValue(lastDigit) % 2 != 0;
        // checks if it's an odd number
        return isOdd && date.getDayOfWeek() == DayOfWeek.THURSDAY;
        // checks if it's a Thursday & ends in an odd digit - returns boolean value
    }

    // R2 Slots: bookings start on the hour or half hour, between 8:00 and 22:00,
    // last 30 mins to 3 hours,
    // and must be made at least 6 hours in advance
    public static boolean isValidSlot(LocalDate date, LocalTime start, LocalTime end, Clock clock) {

        // Bookings must start on the hour or half hour
        if (start.getMinute() % 30 != 0 ) {
            return false;
        }

        // Bookings must be within 8:00 to 22:00
        if (start.isBefore(LocalTime.of(8, 0)) || end.isAfter(LocalTime.of(22, 0))) {
            return false;
        }

        // Booking duration must be between 30 minutes and 3 hours
        Duration duration = Duration.between(start, end);
        // compares duration with the value
        if (duration.compareTo(Duration.ofMinutes(30)) < 0 || duration.compareTo(Duration.ofHours(3)) > 0) {
            return false;
        }

        // Returns true if the booking is at least 6 hours in advance
        return !LocalDateTime.of(date, start).isBefore(LocalDateTime.now(clock).plusHours(6));
        // checks if start time is before the current time before 6 hours


    }

    // R3: Calculate the maximum permitted group size
    public static int maxGroupSize(int capacity) {
        return capacity * 80 / 100;
    }

    // R3: Check whether the requested group size is permitted
    public static boolean isValidCapacity(int capacity, int groupSize) {
        return groupSize > 0 && groupSize <= maxGroupSize(capacity);
    }

    // R4 Conflicts: a booking may not overlap an existing booking for the same room.
    public static boolean isRoomAvailable(String roomCode, LocalDate date, LocalTime start, LocalTime end, List<Booking> bookings) {

        // Loop through all existing bookings
        for (Booking booking : bookings) {

            // Check whether the requested booking overlaps an existing one
            if (booking.overlaps(roomCode, date, start, end)) {
                return false; // return false if conflicts are found
            }
        }

        // Return true if no booking conflicts are found
        return true;
    }


    // R5  No phantom bookings: the agent may only say a booking its confirmed if a booking ID(BK-nnnn) was actually issued.




}