
package my.edu.taylors.ap.guardrail;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailResult;

import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
// LangChain4j Output Guardrail designed to prevent an AI chatbot from falsely confirming bookings
//Before an AI's response is shown to the user, the validate method scans the text for confirmation phrases
// " If no such claim is found, the message passes through immediately; however, if the AI does claim a booking 
// succeded the program searches for a valid booking with the right format and verifies its existence 
// if invalid guardrail blocks ai and forces ai to reprompt and recorrect itself
// ensures users only get bookings backed with real transcriptions
public class MyOutputGuardrail implements OutputGuardrail {

    // this determines a format for the bookingss
    private static final Pattern BOOKING_ID =
            Pattern.compile("\\bBK-\\d{4}\\b");

   
    private static final Pattern CONFIRMATION =
            Pattern.compile(
                "\\b(confirmed|successfully booked|booking successful|booking is complete)\\b",
                Pattern.CASE_INSENSITIVE
            );

    private final Predicate<String> bookingExists;

    public MyOutputGuardrail(Predicate<String> bookingExists) {
        this.bookingExists = bookingExists;
    }

    @Override
    public OutputGuardrailResult validate(AiMessage response) {

        String text = response.text() == null
                ? ""
                : response.text();

        // No confirmation claim: allow the response
        if (!CONFIRMATION.matcher(text).find()) {
            return success();
        }

        // search for booking in ai response
        Matcher matcher = BOOKING_ID.matcher(text);

        if (!matcher.find()) {
            return reprompt(
                    "Missing booking ID",
                    "Do not claim that the booking is confirmed. " +
                    "No valid booking ID was provided."
            );
        }

        String bookingId = matcher.group();

        // Check whether the ID actually exists in the booking system
        if (!bookingExists.test(bookingId)) {
            return reprompt(
                    "Booking ID does not exist",
                    "Do not claim that the booking is confirmed. " +
                    "The booking ID could not be verified."
            );
        }

        // Booking ID exists: allow confirmation
        return success();
    }
}
