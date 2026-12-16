
package my.edu.taylors;
import my.edu.taylors.ap.guardrail.MyOutputGuardrail;

import dev.langchain4j.data.message.AiMessage;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.*;

class MyOutputGuardrailTest {

    // Simulate a booking system with bk -1001 because it fits the format for bookings
    // then we check responses and outputs to ensure its valid
    private final MyOutputGuardrail guardrail =
            new MyOutputGuardrail(
                    id -> id.equals("BK-1001")
            );

    @Test
    void shouldAllowConfirmationWithValidBookingId() {

        var result = guardrail.validate(
                AiMessage.from(
                    "Your booking is confirmed. Booking ID: BK-1001"
                )
        );

        assertTrue(result.isSuccess());
    }

    @Test
    void shouldRejectConfirmationWithoutBookingId() {

        var result = guardrail.validate(
                AiMessage.from(
                    "Your booking is confirmed."
                )
        );

        assertTrue(result.isReprompt());
    }

    @Test
    void shouldRejectNonexistentBookingId() {

        var result = guardrail.validate(
                AiMessage.from(
                    "Your booking is confirmed. Booking ID: BK-9999"
                )
        );

        assertTrue(result.isReprompt());
    }

    @Test
    void shouldAllowFailedBookingMessage() {

        var result = guardrail.validate(
                AiMessage.from(
                    "Sorry, your booking could not be completed."
                )
        );

        assertTrue(result.isSuccess());
    }

    @Test
    void shouldAllowNormalRoomInformation() {

        var result = guardrail.validate(
                AiMessage.from(
                    "Room A is available for your requested time."
                )
        );

        assertTrue(result.isSuccess());
    }
}
