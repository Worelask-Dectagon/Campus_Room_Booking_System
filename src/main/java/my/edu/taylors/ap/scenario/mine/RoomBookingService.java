package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.rooms.Booking;
import java.util.List;
import my.edu.taylors.ap.data.DataAccessException;
import java.time.LocalDate;
import java.time.LocalTime;
import my.edu.taylors.ap.scenario.rooms.Room;
import java.time.Clock;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.P;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.rooms.Booking;
import my.edu.taylors.ap.scenario.rooms.Room;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.BlockedDayException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.InvalidSlotException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.CapacityException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.BookingConflictException;
import my.edu.taylors.ap.scenario.rooms.RoomExceptions.UnknownRoomException;



public class RoomBookingService { // constructor that connects rooms and bookings
    // Stores the room information from rooms.json
    private final JsonStore<Room> rooms;
    // Stores existing and newly created room bookings
    private final JsonStore<Booking> bookings;
    // Constructor connects the room and booking data stores to the service
    // Provides the current date and time for R2 validation
    private final Clock clock;
    public RoomBookingService(JsonStore<Room> rooms,
                              JsonStore<Booking> bookings, Clock clock) {

        this.rooms = rooms;
        this.bookings = bookings;
        this.clock = clock;
    }
    // Retrieves all campus room records from the JSON data store
    public List<Room> getRooms() throws DataAccessException {
        return rooms.findAll();
    }

    // Retrieve a specific room using its room code
    public Room findRoom(String roomCode) throws DataAccessException {

        for (Room room : rooms.findAll()) {

            // Check whether the room codes match
            if (room.code().equalsIgnoreCase(roomCode)) {
                return room;
            }
        }

        // Return null if the room does not exist
        return null;
    }



    // Retrieves all existing booking records from the runtime JSON file
    public List<Booking> getBookings() throws DataAccessException {
        return bookings.findAll();
    }
    // R4: Pass existing booking records to the rules class for validation
    public boolean isRoomAvailable(String roomCode, LocalDate date,
                                   LocalTime start, LocalTime end)
            throws DataAccessException {

        return RoomBookingRules.isRoomAvailable(
                roomCode, date, start, end, bookings.findAll());
    }
    // creates new booking after checking house rules


    // Validate the requested booking against R1-R4
    public void validateBooking(String roomCode, LocalDate date,
                                LocalTime start, LocalTime end,
                                int groupSize)
            throws DataAccessException, RuleViolationException {

        // Find the requested room
        Room room = findRoom(roomCode);

        // Throw an exception if the room does not exist
        if (room == null) {
            throw new UnknownRoomException(roomCode);
        }

        // R1: Reject bookings on blocked Thursdays
        if (RoomBookingRules.isBlockedDay(roomCode, date)) {
            throw new BlockedDayException(roomCode, "Thursday");
        }

        // R2: Reject bookings that violate the slot requirements
        if (!RoomBookingRules.isValidSlot(date, start, end, clock)) {
            throw new InvalidSlotException(
                    "Booking does not meet the slot requirements.");
        }

        // Reject zero or negative group sizes
        if (groupSize <= 0) {
            throw new RuleViolationException(
                    "R3", "Group size must be greater than zero.");
        }

        // R3: Reject bookings exceeding the permitted capacity
        if (!RoomBookingRules.isValidCapacity(room.capacity(), groupSize)) {
            throw new CapacityException(
                    roomCode,
                    RoomBookingRules.maxGroupSize(room.capacity()),
                    groupSize);
        }

        // R4: Reject overlapping bookings
        if (!isRoomAvailable(roomCode, date, start, end)) {
            throw new BookingConflictException(
                    roomCode, "during the requested period");
        }
    }


    // Create a booking after validating all house rules
    public boolean createBooking(Booking booking)
            throws DataAccessException, RuleViolationException {

        // Validate the booking against R1-R4
        validateBooking(
                booking.roomCode(),
                LocalDate.parse(booking.date()),
                LocalTime.parse(booking.start()),
                LocalTime.parse(booking.end()),
                booking.groupSize());

        // Save the booking if no exceptions are thrown
        bookings.append(booking);

        return true;
    }









}