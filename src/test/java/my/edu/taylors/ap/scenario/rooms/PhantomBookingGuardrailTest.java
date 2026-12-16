// AI-ASSISTED: Codex, 2026-12-09
package my.edu.taylors.ap.scenario.rooms;

import dev.langchain4j.data.message.AiMessage;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.trace.TraceLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PhantomBookingGuardrailTest {

    static final String QUILLMARK = "generated";

    private PhantomBookingGuardrail guardrail;
    private JsonStore<Booking> bookings;

    @BeforeEach
    void setUp() throws Exception {
        Path tempDir = Files.createTempDirectory("phantom-booking-test");
        bookings = JsonStore.of(tempDir.resolve("bookings.json"), Booking.class);
        bookings.append(new Booking(
                "BK-1001", "C7.03", "2026-12-10", "10:00", "11:00", 2, "S2026001"));

        TraceLogger trace = new TraceLogger(tempDir.resolve("traces"), "TEST");
        guardrail = new PhantomBookingGuardrail(bookings, trace);
    }

    @Test
    void allowsConfirmationWithAnExistingBookingId() {
        assertTrue(guardrail.validate(AiMessage.from(
                "Your booking is confirmed. Reference BK-1001."
        )).isSuccess());
    }

    @Test
    void rejectsConfirmationWithoutBookingId() {
        assertTrue(guardrail.validate(AiMessage.from(
                "Your booking is confirmed."
        )).isReprompt());
    }

    @Test
    void rejectsConfirmationWithUnknownBookingId() {
        assertTrue(guardrail.validate(AiMessage.from(
                "Your booking is confirmed. Reference BK-9999."
        )).isReprompt());
    }

    @Test
    void allowsAnAnswerThatDoesNotClaimConfirmation() {
        assertTrue(guardrail.validate(AiMessage.from(
                "C7.03 is available from 10:00 to 11:00."
        )).isSuccess());
    }

    @Test
    void rejectsConfirmationIfAnyCitedBookingIdIsUnknown() {
        assertTrue(guardrail.validate(AiMessage.from(
                "Your booking is confirmed: BK-1001 and BK-9999."
        )).isReprompt());
    }

    @Test
    void rejectsBookingIdWithTooManyDigits() {
        assertTrue(guardrail.validate(AiMessage.from(
                "Your booking is confirmed. Reference BK-10010."
        )).isReprompt());
    }
}