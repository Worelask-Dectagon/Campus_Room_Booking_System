package my.edu.taylors.ap.scenario.mine;

import java.nio.file.Path;
import java.util.regex.Pattern;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.rooms.Booking;
// Java checks that the booking is the user's own and builds the file path and receipt text. The model only forwards that text to MCP
public class ReceiptTools {

    private static final Pattern BOOKING_ID = Pattern.compile("BK-\\d{4}");

    private final RoomBookingService service;
    private final Path exportDir;

    public ReceiptTools(RoomBookingService service, Path exportDir) {
        this.service = service;
        this.exportDir = exportDir.toAbsolutePath().normalize();
    }

    @Tool("Prepare the official receipt for ONE booking that belongs to the current user. "
            + "Returns the exact file path and exact receipt text. After this tool returns, call "
            + "write_file with that path and that text unchanged. Never invent or edit receipt text.")
    public String prepareReceipt(@P("Booking ID such as BK-0006") String bookingId,
                                 @ToolMemoryId String userId)
            throws DataAccessException, RuleViolationException {

        // Strict format check blocks path tricks like "../x"
        if (bookingId == null || !BOOKING_ID.matcher(bookingId.trim().toUpperCase()).matches()) {
            throw new RuleViolationException("FORMAT", "Booking ID must look like BK-0001.");
        }
        String id = bookingId.trim().toUpperCase();

        Booking found = null;
        for (Booking b : service.getBookings()) {
            if (b.bookingId().equalsIgnoreCase(id) && b.bookedBy().equalsIgnoreCase(userId)) {
                found = b;
                break;
            }
        }
        // Same message for "doesn't exist" and "someone else's" (no existence leak)
        if (found == null) {
            throw new RuleViolationException("PRIVACY",
                    "No booking " + id + " was found for the current user.");
        }

        Path file = exportDir.resolve("receipt-" + id + ".txt").normalize();
        return "PATH: " + file + "\nTEXT:\n" + receiptText(found);
    }

    static String receiptText(Booking b) {
        return "CAMPUS ROOM BOOKING RECEIPT\n"
                + "Booking ID : " + b.bookingId() + "\n"
                + "Room       : " + b.roomCode() + "\n"
                + "Date       : " + b.date() + "\n"
                + "Time       : " + b.start() + " - " + b.end() + "\n"
                + "Group size : " + b.groupSize() + "\n"
                + "Booked by  : " + b.bookedBy() + "\n";
    }
}