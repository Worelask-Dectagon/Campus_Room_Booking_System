package my.edu.taylors.ap.scenario;

import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.ReceiptTools;
import my.edu.taylors.ap.scenario.mine.RoomBookingService;
import my.edu.taylors.ap.scenario.rooms.Booking;
import my.edu.taylors.ap.scenario.rooms.Room;

class ReceiptToolsTest {

    @TempDir
    Path tempDir;

    private ReceiptTools tools;

    @BeforeEach
    void setUp() throws Exception {
        JsonStore<Room> rooms = JsonStore.of(tempDir.resolve("rooms.json"), Room.class);
        JsonStore<Booking> bookings = JsonStore.of(tempDir.resolve("bookings.json"), Booking.class);
        bookings.saveAll(List.of(
                new Booking("BK-0001", "D5.05", "2026-11-02", "14:00", "16:00", 6, "S2026044"),
                new Booking("BK-0002", "C7.02", "2026-11-03", "10:00", "11:00", 4, "S2026099")));
        RoomBookingService service = new RoomBookingService(rooms, bookings, Clock.systemDefaultZone());
        tools = new ReceiptTools(service, tempDir.resolve("exports"));
    }

    @Test
    void ownBookingGivesPathInsideExportsAndVerifiedText() throws Exception {
        String out = tools.prepareReceipt("bk-0001", "S2026044");
        assertTrue(out.contains("receipt-BK-0001.txt"));
        assertTrue(out.contains(tempDir.resolve("exports").toAbsolutePath().normalize().toString()));
        assertTrue(out.contains("Room       : D5.05"));
    }

    @Test
    void someoneElsesBookingIsRefused() {
        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0002", "S2026044"));
        assertEquals("PRIVACY", ex.ruleId());
    }

    @Test
    void unknownBookingGivesSameMessageAsSomeoneElses() {
        RuleViolationException other = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0002", "S2026044"));
        RuleViolationException missing = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-9999", "S2026044"));
        assertEquals(other.getMessage().replace("BK-0002", "X"),
                missing.getMessage().replace("BK-9999", "X"));
    }

    @Test
    void pathTraversalAndBadIdsAreRejected() {
        for (String bad : new String[]{"../../etc/passwd", "BK-1", "BK-0001/../x", "", null}) {
            RuleViolationException ex = assertThrows(RuleViolationException.class,
                    () -> tools.prepareReceipt(bad, "S2026044"), String.valueOf(bad));
            assertEquals("FORMAT", ex.ruleId());
        }
    }
}