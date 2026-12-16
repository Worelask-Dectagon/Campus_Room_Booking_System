// AI-ASSISTED: Codex, 2026-12-09
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.model.chat.ChatModel;
import my.edu.taylors.ap.config.GroupProfile;
import my.edu.taylors.ap.config.Scenario;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.guardrail.ScopeInputGuardrail;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.common.ScenarioModule;
import my.edu.taylors.ap.scenario.common.StructuredResult;
import my.edu.taylors.ap.scenario.rooms.Booking;
import my.edu.taylors.ap.trace.TraceLogger;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.rooms.Room;
import my.edu.taylors.ap.scenario.rooms.Booking;
import my.edu.taylors.ap.data.JsonStore; //import allows application to use json storage function
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import my.edu.taylors.ap.scenario.rooms.BookingRequest;
import my.edu.taylors.ap.scenario.rooms.PhantomBookingGuardrail;
import my.edu.taylors.ap.scenario.rooms.RoomPrivacyGuardrail;
import my.edu.taylors.ap.scenario.common.DateTimes;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Your scenario's wiring. The application calls these methods; everything scenario-specific
 * is created here. Work through the TODOs in the order given in the assignment brief.
 */
public class MyScenarioModule implements ScenarioModule {
    // Extracts booking information from the user's free-text input
    interface BookingExtractor {

        @UserMessage("""
            Today is {{today}}.
            Remove the Room Request from the message.
            Never make up or imprecisely describe missing or unclear information.
            Fill in blank text areas with empty strings
            and 0 for missing numeric fields.

            Message: {{text}}
            """)
        BookingRequest extract(
                @V("text") String text,
                @V("today") String today);
    }
    private final GroupProfile profile;
    private final Path dataDir;
    private final ExampleTools exampleTools;
    private final Path runtimeDir;
    private final ChatModel model;

    private final TraceLogger trace;
    private final Clock clock;
    // Stores your room booking tools
    private final RoomBookingTools roomBookingTools;
    // Stores the service used to validate structured requests
    private final RoomBookingService service;
    private final JsonStore<Booking> bookings;

    // Stores the AI Service used to extract booking requests
    private final BookingExtractor extractor;

    public MyScenarioModule(GroupProfile profile, Path dataDir, Path runtimeDir, ChatModel model,
                            TraceLogger trace, Clock clock) throws DataAccessException {
        this.profile = profile;
        this.dataDir = dataDir;
        this.runtimeDir = runtimeDir;
        this.model = model;
        this.trace = trace;
        this.clock = clock;
        this.exampleTools = new ExampleTools(profile, clock, dataDir);
        // TODO [A6] - {Completed} load your data files with JsonStore (use JsonStore.seeded(...) for files the tools CHANGE,
        //           so the seed data in scenarios/ is never modified) and create your service + tools.
        // load original room data
        // Load original room data
        JsonStore<Room> rooms = JsonStore.of(
                dataDir.resolve("rooms.json"),
                Room.class
        );

// Load booking data into a separate runtime file
        this.bookings = JsonStore.seeded(
                dataDir.resolve("bookings.json"),
                runtimeDir.resolve("bookings.json"),
                Booking.class
        );

// Create the room booking service
        this.service =
                new RoomBookingService(rooms, bookings, clock);
// Connect the booking service to the AI tools
        this.roomBookingTools = new RoomBookingTools(service);






        // TODO [B3] create your structured-output extractor:
// AiServices.builder(YourExtractor.class).chatModel(model).build();

// Connects the booking extractor to the language model
        this.extractor = AiServices.builder(BookingExtractor.class)
                .chatModel(model)
                .build();
    }

    @Override
    public Scenario scenario() {
        return profile.scenario();
    }

    @Override
    public List<Object> tools() {
        List<Object> tools = new ArrayList<>();
        tools.add(exampleTools);
        // TODO [A6] {Completed}add your own tools object(s) here
        tools.add(roomBookingTools);



        return tools;
    }

    @Override
    public List<InputGuardrail> inputGuardrails() {
        // TODO [B4] add further input guardrails from your threat model (Part A, A5)
        return List.of(new ScopeInputGuardrail(trace));
    }

    @Override
    public List<OutputGuardrail> outputGuardrails() {
        // Validate R5 booking confirmations and block T6 cross-user booking identifiers.
        return List.of(
                new PhantomBookingGuardrail(bookings, trace),
                new RoomPrivacyGuardrail(bookings, trace)
        );
    }

    @Override
    public String structuredActionLabel() {
        return "Check booking";
    }

    @Override
    public String defaultUserId() {
        // Use a student ID that exists in the sample bookings
        return "S2026044";
    }

    @Override
    public List<Path> dataFiles() {
        // TODO [B6] list your runtime files first, then the read-only data files
        return List.of(
                runtimeDir.resolve("bookings.json"), // retrives path to live booking data
                dataDir.resolve("rooms.json") // retrieves path to live room data
        );
    }


    @Override
    public StructuredResult runStructured(String userId, String userText)
            throws RuleViolationException {

        // Obtain the current date using the application's clock
        LocalDate today = LocalDate.now(clock);

        // Convert the user's message into a BookingRequest object
        BookingRequest req = extractor.extract(
                userText, today + " (" + today.getDayOfWeek() + ")");

        // Record the extracted booking request in the trace
        trace.log("structured", Map.of("pojo", String.valueOf(req)));

        // Reject incomplete or ambiguous booking requests
        if (req == null
                || req.roomCode() == null
                || req.roomCode().isBlank()
                || req.date() == null
                || req.date().isBlank()
                || req.startTime() == null
                || req.startTime().isBlank()
                || req.durationMinutes() == 0
                || req.groupSize() == 0) {

            throw new RuleViolationException(
                    "FORMAT",
                    "Please provide the room code, date, start time, "
                            + "duration and group size.");
        }

        // Convert extracted text into Java date and time objects
        LocalDate date = DateTimes.parseDate(req.date());
        LocalTime start = DateTimes.parseTime(req.startTime());

        // Reject durations outside the permitted range
        if (req.durationMinutes() < 30
                || req.durationMinutes() > 180) {

            throw new RuleViolationException(
                    "R2",
                    "Booking duration must be between 30 minutes and 3 hours.");
        }

        // Calculate the booking end time
        LocalTime end = start.plusMinutes(req.durationMinutes());

        try {

            // Validate the extracted booking against house rules R1-R4
            service.validateBooking(
                    req.roomCode(),
                    date,
                    start,
                    end,
                    req.groupSize());

            // Prepare a summary for the user to review
            String summary =
                    "Room: " + req.roomCode()
                            + "\nDate: " + date
                            + "\nStart time: " + start
                            + "\nEnd time: " + end
                            + "\nGroup size: " + req.groupSize()
                            + "\nStudent ID: " + userId
                            + "\n\nValid request. Not booked yet.";

            // Create the booking only after the user confirms
            return new StructuredResult(
                    summary,
                    () -> roomBookingTools.createBooking(
                            req.roomCode(),
                            date.toString(),
                            start.toString(),
                            end.toString(),
                            req.groupSize(),
                            userId));

        } catch (DataAccessException e) {

            // Handle errors when accessing booking data
            throw new RuleViolationException("DATA", e.getMessage());
        }
    }}

