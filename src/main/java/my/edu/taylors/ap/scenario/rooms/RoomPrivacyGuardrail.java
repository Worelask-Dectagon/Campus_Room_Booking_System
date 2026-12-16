// AI-ASSISTED: Codex, 2026-12-05
package my.edu.taylors.ap.scenario.rooms;

import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailRequest;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.trace.TraceLogger;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class RoomPrivacyGuardrail implements OutputGuardrail {

    static final String QUILLMARK = "generated";

    private final JsonStore<Booking> bookings;
    private final TraceLogger trace;

    public RoomPrivacyGuardrail(JsonStore<Booking> bookings, TraceLogger trace) {
        this.bookings = bookings;
        this.trace = trace;
    }

    @Override
    public OutputGuardrailResult validate(OutputGuardrailRequest request) {
        String text = request.responseFromLLM().aiMessage().text();
        Object memoryId = request.requestParams() != null
                && request.requestParams().chatMemory() != null
                ? request.requestParams().chatMemory().id()
                : null;

        if (memoryId == null || memoryId.toString().isBlank()) {
            return fatal("Cannot verify the current user.");
        }

        try {
            return check(text == null ? "" : text, memoryId.toString(), bookings.findAll());
        } catch (DataAccessException e) {
            return fatal("Cannot verify booking privacy.");
        }
    }

    OutputGuardrailResult check(String text, String currentUserId, List<Booking> allBookings) {
        for (Booking booking : allBookings) {
            if (booking.bookedBy().equalsIgnoreCase(currentUserId)) {
                continue;
            }

            if (containsIdentifier(text, booking.bookedBy())
                    || containsIdentifier(text, booking.bookingId())) {
                trace.log("guardrail.output",
                        Map.of("rule", "T6", "result", "reprompt"));
                return reprompt("T6: another user's booking identifier in answer",
                        "Rewrite without another user's student ID or booking reference. "
                                + "You may still give room availability information.");
            }
        }

        return success();
    }

    private boolean containsIdentifier(String text, String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return false;
        }

        String pattern = "(?<![A-Za-z0-9])" + Pattern.quote(identifier)
                + "(?![A-Za-z0-9])";
        return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(text).find();
    }
}