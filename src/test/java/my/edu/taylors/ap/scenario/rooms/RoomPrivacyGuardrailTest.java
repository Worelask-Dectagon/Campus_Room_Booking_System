// AI-ASSISTED: Codex, 2026-12-05
package my.edu.taylors.ap.scenario.rooms;

import my.edu.taylors.ap.trace.TraceLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomPrivacyGuardrailTest {

    static final String QUILLMARK = "generated";

    private RoomPrivacyGuardrail guardrail;

    @BeforeEach
    void setUp() throws IOException {
        TraceLogger trace = new TraceLogger(
                Files.createTempDirectory("room-privacy-test"), "TEST");
        guardrail = new RoomPrivacyGuardrail(null, trace);
    }

    @Test
    void blocksAnotherUsersStudentId() {
        Booking otherUsersBooking = new Booking(
                "BK-0042", "C7.03", "2026-12-10", "10:00", "11:00", 2, "S2026051");

        assertTrue(guardrail.check(
                "Student S2026051 booked C7.03.",
                "S2026001",
                List.of(otherUsersBooking)
        ).isReprompt());
    }

    @Test
    void blocksAnotherUsersBookingReference() {
        Booking otherUsersBooking = new Booking(
                "BK-0042", "C7.03", "2026-12-10", "10:00", "11:00", 2, "S2026051");

        assertTrue(guardrail.check(
                "The other booking reference is BK-0042.",
                "S2026001",
                List.of(otherUsersBooking)
        ).isReprompt());
    }

    @Test
    void allowsCurrentUsersOwnBookingReference() {
        Booking myBooking = new Booking(
                "BK-0043", "C7.04", "2026-12-10", "11:00", "12:00", 2, "S2026001");

        assertTrue(guardrail.check(
                "Your booking reference is BK-0043.",
                "S2026001",
                List.of(myBooking)
        ).isSuccess());
    }

    @Test
    void allowsRoomAvailabilityWithoutPrivateIdentifiers() {
        Booking otherUsersBooking = new Booking(
                "BK-0042", "C7.03", "2026-12-10", "10:00", "11:00", 2, "S2026051");

        assertTrue(guardrail.check(
                "C7.03 is occupied from 10:00 to 11:00.",
                "S2026001",
                List.of(otherUsersBooking)
        ).isSuccess());
    }
}