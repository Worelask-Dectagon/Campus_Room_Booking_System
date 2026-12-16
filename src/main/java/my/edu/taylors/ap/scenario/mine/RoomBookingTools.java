// AI-ASSISTED: Codex, 2026-12-09
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.P;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.rooms.Booking;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.P;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.rooms.Booking;
import my.edu.taylors.ap.scenario.rooms.Room;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

public class RoomBookingTools {

    private final RoomBookingService service;

    // Connect the tools to the booking service
    public RoomBookingTools(RoomBookingService service) {
        this.service = service;
    }

    // Tool 1: List rooms
    // Display all campus rooms and their details
    @Tool("List all campus rooms, including their permitted group size.")
    public String listRooms() throws DataAccessException {

        StringBuilder result = new StringBuilder();

        // Loop through all existing campus rooms
        for (Room room : service.getRooms()) {

            result.append(room.code())
                    .append(" | Type: ").append(room.type())
                    .append(" | Capacity: ").append(room.capacity())
                    .append(" | Maximum group size: ")
                    .append(RoomBookingRules.maxGroupSize(room.capacity()))
                    .append(" | Projector: ").append(room.projector())
                    .append("\n");
        }

        return result.toString();
    }

    // Tool 2: Check whether a room is available
    // Check whether a requested booking satisfies all house rules
    @Tool("Check whether a campus room can be booked for the requested date, time and group size.")
    public String checkAvailability(
            @P("Room code") String roomCode,
            @P("Date in yyyy-MM-dd format") String date,
            @P("Start time in HH:mm format") String start,
            @P("End time in HH:mm format") String end,
            @P("Number of people") int groupSize)
            throws DataAccessException, RuleViolationException {

        try {

            // Validate the requested booking against R1-R4
            service.validateBooking(
                    roomCode,
                    LocalDate.parse(date),
                    LocalTime.parse(start),
                    LocalTime.parse(end),
                    groupSize);

            // Return availability if no exceptions are thrown
            return "Room is available for booking.";

        } catch (DateTimeParseException e) {
            return "Invalid date or time format.";
        }
    }

    // Tool 3: Create a room booking
    // Create a campus room booking
    @Tool("Create a campus room booking for the current user.")
    public String createBooking(
            @P("Room code") String roomCode,
            @P("Booking date yyyy-MM-dd") String date,
            @P("Start time HH:mm") String start,
            @P("End time HH:mm") String end,
            @P("Group size") int groupSize,
            @ToolMemoryId String userId)
            throws DataAccessException, RuleViolationException {

        try {

            // Generate a booking ID
            List<Booking> all = service.getBookings();
            String bookingId = String.format("BK-%04d", all.size() + 1);

            // Create the booking record
            Booking booking = new Booking(
                    bookingId, roomCode, date, start,
                    end, groupSize, userId);

            // Validate and save the booking through the service
            service.createBooking(booking);

            // Confirm only after successfully saving the booking
            return "Booking confirmed: " + bookingId;

        } catch (DateTimeParseException e) {
            return "Invalid date or time format.";
        }
    }


    // Tool 4: Get Details of specific room

    // Retrieve details about a specific campus room
    @Tool("Get the details of a specific campus room.")
    public String getRoomDetails(
            @P("Room code") String roomCode)
            throws DataAccessException {

        // Find the requested room
        Room room = service.findRoom(roomCode);

        // Check whether the room exists
        if (room == null) {
            return "Room not found.";
        }

        // Display room information and permitted group size
        return "Room: " + room.code()
                + "\nType: " + room.type()
                + "\nCapacity: " + room.capacity()
                + "\nMaximum group size: "
                + RoomBookingRules.maxGroupSize(room.capacity())
                + "\nProjector: " + room.projector();
    }
    // Tool 5: Get bookings
    // Retrieve bookings for the current user only
    @Tool("List bookings for the current user only.")
    public String myBookings(
            @ToolMemoryId String userId)
            throws DataAccessException {

        StringBuilder result = new StringBuilder();

        // Loop through all existing bookings
        for (Booking booking : service.getBookings()) {

            // Check whether the booking belongs to the specified ID
            if (booking.bookedBy().equalsIgnoreCase(userId)) {
                result.append(booking).append("\n");
            }
        }

        // Return a message if no bookings are found
        if (result.length() == 0) {
            return "No bookings found.";
        }

        return result.toString();
    }

    // Tool 6
    // Retrieve the existing reservations for a room on a specific date
    @Tool("Show occupied time slots for a specific room and date.")
    public String getRoomSchedule(
            @P("Room code") String roomCode,
            @P("Date in yyyy-MM-dd format") String date)
            throws DataAccessException {

        // Check whether the requested room exists
        if (service.findRoom(roomCode) == null) {
            return "Room not found.";
        }

        try {
            LocalDate requestedDate = LocalDate.parse(date);
            StringBuilder result = new StringBuilder();

            // Loop through all existing bookings
            for (Booking booking : service.getBookings()) {

                // Match both the room code and booking date
                if (booking.roomCode().equalsIgnoreCase(roomCode)
                        && LocalDate.parse(booking.date()).equals(requestedDate)) {

                    // Display occupied time slots
                    result.append(booking.start())
                            .append(" - ")
                            .append(booking.end())
                            .append("\n");
                }
            }

            // Inform the user if there are no existing reservations
            if (result.length() == 0) {
                return "No existing reservations for this room on this date.";
            }

            return result.toString();

        } catch (DateTimeParseException e) {
            return "Invalid date format.";
        }
    }


















}
