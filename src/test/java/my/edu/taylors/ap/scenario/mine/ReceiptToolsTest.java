package my.edu.taylors.ap.scenario.mine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.rooms.Booking;
import my.edu.taylors.ap.scenario.rooms.Room;

/**
 * Unit tests for {@link ReceiptTools}. Deterministic Java only, no model and no MCP server.
 *
 * Lives in the same package as ReceiptTools so the package-private receiptText(..) can be
 * tested directly.
 *
 * What is covered:
 *  - happy path: exact output format, path location, ID / user normalisation
 *  - privacy: someone else's booking, unknown booking, null / empty user, no existence leak
 *  - input validation: malformed IDs and path-traversal attempts
 *  - safety: the tool only PREPARES the receipt and never writes a file itself
 *  - data errors: corrupt bookings file surfaces as DataAccessException
 */
class ReceiptToolsTest {

    private static final String ME = "S2026044";
    private static final String OTHER = "S2026099";

    @TempDir
    Path tempDir;

    private Path exportDir;
    private JsonStore<Booking> bookings;
    private RoomBookingService service;
    private ReceiptTools tools;

    @BeforeEach
    void setUp() throws Exception {
        JsonStore<Room> rooms = JsonStore.of(tempDir.resolve("rooms.json"), Room.class);
        bookings = JsonStore.of(tempDir.resolve("bookings.json"), Booking.class);
        bookings.saveAll(List.of(
                new Booking("BK-0001", "D5.05", "2026-11-02", "14:00", "16:00", 6, ME),
                new Booking("BK-0002", "C7.02", "2026-11-03", "10:00", "11:00", 4, OTHER),
                new Booking("BK-0003", "D5.04", "2026-11-04", "09:00", "09:30", 2, ME)));

        Clock clock = Clock.fixed(
                LocalDateTime.parse("2026-11-01T08:00").atZone(ZoneId.of("Asia/Kuala_Lumpur")).toInstant(),
                ZoneId.of("Asia/Kuala_Lumpur"));
        service = new RoomBookingService(rooms, bookings, clock);

        exportDir = tempDir.resolve("exports");
        tools = new ReceiptTools(service, exportDir);
    }

    // ---------------------------------------------------------------- happy path

    @Test
    void ownBooking_returnsExactPathAndReceiptText() throws Exception {
        Path expectedFile = exportDir.toAbsolutePath().normalize().resolve("receipt-BK-0001.txt");
        String expected = "PATH: " + expectedFile + "\nTEXT:\n"
                + "CAMPUS ROOM BOOKING RECEIPT\n"
                + "Booking ID : BK-0001\n"
                + "Room       : D5.05\n"
                + "Date       : 2026-11-02\n"
                + "Time       : 14:00 - 16:00\n"
                + "Group size : 6\n"
                + "Booked by  : " + ME + "\n";

        assertEquals(expected, tools.prepareReceipt("BK-0001", ME));
    }

    @Test
    void receiptFileIsDirectlyInsideExportDir() throws Exception {
        String out = tools.prepareReceipt("BK-0001", ME);
        Path file = Path.of(out.lines().findFirst().orElseThrow().substring("PATH: ".length()));

        assertTrue(file.isAbsolute());
        assertEquals(exportDir.toAbsolutePath().normalize(), file.getParent());
        assertEquals("receipt-BK-0001.txt", file.getFileName().toString());
    }

    @Test
    void bookingIdIsTrimmedAndCaseInsensitive() throws Exception {
        String out = tools.prepareReceipt("  bk-0003  ", ME);

        assertTrue(out.contains("receipt-BK-0003.txt"));
        assertTrue(out.contains("Booking ID : BK-0003"));
    }

    @Test
    void userIdMatchIsCaseInsensitive() throws Exception {
        String out = tools.prepareReceipt("BK-0001", ME.toLowerCase());

        assertTrue(out.contains("Booking ID : BK-0001"));
    }

    @Test
    void userWithSeveralBookingsGetsTheRequestedOne() throws Exception {
        String first = tools.prepareReceipt("BK-0001", ME);
        String third = tools.prepareReceipt("BK-0003", ME);

        assertTrue(first.contains("Room       : D5.05"));
        assertTrue(third.contains("Room       : D5.04"));
        assertFalse(third.contains("D5.05"));
    }

    @Test
    void relativeExportDirIsMadeAbsoluteAndNormalised() throws Exception {
        ReceiptTools relative = new ReceiptTools(service, Path.of("runtime", "..", "runtime", "exports"));

        String pathLine = relative.prepareReceipt("BK-0001", ME).lines().findFirst().orElseThrow();
        Path file = Path.of(pathLine.substring("PATH: ".length()));

        assertTrue(file.isAbsolute());
        assertFalse(file.toString().contains(".."), "path must be normalised: " + file);
    }

    // ---------------------------------------------------------------- receiptText

    @Test
    void receiptText_containsEveryBookingField() {
        String text = ReceiptTools.receiptText(
                new Booking("BK-0042", "C7.03", "2026-12-01", "08:30", "10:00", 24, "S2026001"));

        assertEquals("CAMPUS ROOM BOOKING RECEIPT\n"
                + "Booking ID : BK-0042\n"
                + "Room       : C7.03\n"
                + "Date       : 2026-12-01\n"
                + "Time       : 08:30 - 10:00\n"
                + "Group size : 24\n"
                + "Booked by  : S2026001\n", text);
    }

    // ---------------------------------------------------------------- privacy

    @Test
    void someoneElsesBooking_isRefusedWithPrivacyRule() {
        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0002", ME));

        assertEquals("PRIVACY", ex.ruleId());
        assertTrue(ex.getMessage().startsWith("PRIVACY:"));
    }

    @Test
    void refusalDoesNotRevealOwnerOrRoomOfSomeoneElsesBooking() {
        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0002", ME));

        assertFalse(ex.getMessage().contains(OTHER));
        assertFalse(ex.getMessage().contains("C7.02"));
    }

    @Test
    void unknownBooking_givesSameMessageAsSomeoneElses_soExistenceIsNotLeaked() {
        RuleViolationException someoneElses = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0002", ME));
        RuleViolationException missing = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-9999", ME));

        assertEquals(someoneElses.ruleId(), missing.ruleId());
        assertEquals(someoneElses.getMessage().replace("BK-0002", "X"),
                missing.getMessage().replace("BK-9999", "X"));
    }

    @Test
    void nullUserId_isRefusedNotNullPointer() {
        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0001", null));

        assertEquals("PRIVACY", ex.ruleId());
    }

    @Test
    void emptyUserId_isRefused() {
        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0001", ""));

        assertEquals("PRIVACY", ex.ruleId());
    }

    @Test
    void noBookingsAtAll_isRefusedAsNotFound() throws Exception {
        bookings.saveAll(List.of());

        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("BK-0001", ME));

        assertEquals("PRIVACY", ex.ruleId());
    }

    @Test
    void bookingCreatedAfterToolWasBuilt_isFoundBecauseDataIsReadFreshEachCall() throws Exception {
        assertThrows(RuleViolationException.class, () -> tools.prepareReceipt("BK-0004", ME));

        bookings.append(new Booking("BK-0004", "D5.04", "2026-11-05", "13:00", "14:00", 3, ME));

        assertTrue(tools.prepareReceipt("BK-0004", ME).contains("Booking ID : BK-0004"));
    }

    // ---------------------------------------------------------------- input validation

    @ParameterizedTest(name = "bad booking id [{0}] is rejected with FORMAT")
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "BK-1",                 // too few digits
            "BK-00001",             // too many digits
            "BK-ABCD",              // not digits
            "BK0001",               // missing dash
            "XX-0001",              // wrong prefix
            "BK-0001.txt",          // extension smuggled in
            "BK-0001/../x",         // traversal after a valid id
            "../../etc/passwd",     // classic traversal
            "..\\..\\windows\\system32",
            "/etc/passwd",
            "BK-0001; DROP TABLE",
            "BK-\u0660\u0660\u0660\u0661" // Arabic-Indic digits must not count as digits
    })
    void malformedBookingIds_areRejectedWithFormatRule(String bad) {
        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt(bad, ME), String.valueOf(bad));

        assertEquals("FORMAT", ex.ruleId());
    }

    @Test
    void formatCheckHappensBeforeOwnershipCheck() {
        // A malformed id must report FORMAT even for a user who owns nothing.
        RuleViolationException ex = assertThrows(RuleViolationException.class,
                () -> tools.prepareReceipt("not-an-id", "S0000000"));

        assertEquals("FORMAT", ex.ruleId());
        assertNotEquals("PRIVACY", ex.ruleId());
    }

    // ---------------------------------------------------------------- safety / data errors

    @Test
    void prepareReceipt_doesNotWriteAnyFileItself() throws Exception {
        tools.prepareReceipt("BK-0001", ME);

        // Writing is the MCP write_file tool's job, not this class's.
        assertFalse(Files.exists(exportDir.resolve("receipt-BK-0001.txt")));
        assertFalse(Files.exists(exportDir), "export dir must not be created by prepareReceipt");
    }

    @Test
    void corruptBookingsFile_surfacesAsDataAccessException() throws Exception {
        Files.writeString(tempDir.resolve("bookings.json"),
                "{\"not\":\"an array\"}", StandardCharsets.UTF_8);

        assertThrows(DataAccessException.class, () -> tools.prepareReceipt("BK-0001", ME));
    }
}