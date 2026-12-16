
package my.edu.taylors.ap.ui;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import my.edu.taylors.ap.scenario.rooms.Booking;

import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class MyBookingsViewController {

    private static final Gson GSON = new Gson();

    private static final Type BOOKING_LIST_TYPE =
            new TypeToken<List<Booking>>() {}.getType();

    @FXML private TextField bookingSearchField;

    @FXML private TableView<Booking> bookingsTableView;

    @FXML private TableColumn<Booking, String> bookingIdColumn;
    @FXML private TableColumn<Booking, String> bookingRoomColumn;
    @FXML private TableColumn<Booking, String> bookingDateColumn;
    @FXML private TableColumn<Booking, String> bookingStartColumn;
    @FXML private TableColumn<Booking, String> bookingEndColumn;
    @FXML private TableColumn<Booking, Number> bookingGroupSizeColumn;

    @FXML private Label bookingCountLabel;
    @FXML private Label emptyStateLabel;

    private final ObservableList<Booking> allBookings =
            FXCollections.observableArrayList();

    private FilteredList<Booking> filteredBookings;

    private Path bookingsFile;
    private StringProperty currentUserId;

    @FXML
    private void initialize() {

        // Connect existing Booking record fields to the table columns.
        bookingIdColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().bookingId()));

        bookingRoomColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().roomCode()));

        bookingDateColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().date()));

        bookingStartColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().start()));

        bookingEndColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().end()));

        bookingGroupSizeColumn.setCellValueFactory(cell ->
                new ReadOnlyIntegerWrapper(
                        cell.getValue().groupSize()));

        // Start with no visible bookings until a user is provided.
        filteredBookings =
                new FilteredList<>(allBookings, booking -> false);

        SortedList<Booking> sortedBookings =
                new SortedList<>(filteredBookings);

        sortedBookings.comparatorProperty()
                .bind(bookingsTableView.comparatorProperty());

        bookingsTableView.setItems(sortedBookings);

        // Update search results when the search text changes.
        bookingSearchField.textProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters());
    }

    // Receive the runtime booking file and current user ID.
    public void configure(
            Path bookingsFile,
            StringProperty currentUserId) {

        this.bookingsFile = bookingsFile;
        this.currentUserId = currentUserId;

        this.currentUserId.addListener(
                (obs, oldValue, newValue) -> applyFilters());

        loadBookings();
    }

    private void loadBookings() {

        allBookings.clear();

        if (bookingsFile == null || !Files.exists(bookingsFile)) {
            applyFilters();
            return;
        }

        try (Reader reader = Files.newBufferedReader(bookingsFile)) {

            List<Booking> bookings =
                    GSON.fromJson(reader, BOOKING_LIST_TYPE);

            if (bookings != null) {
                allBookings.setAll(bookings);
            }

            applyFilters();

        } catch (Exception e) {

            bookingCountLabel.setText(
                    "Unable to load bookings: " + e.getMessage());

            emptyStateLabel.setText(
                    "The booking file could not be read.");

            emptyStateLabel.setVisible(true);
            emptyStateLabel.setManaged(true);
        }
    }

    private void applyFilters() {

        if (filteredBookings == null) {
            return;
        }

        String userId = currentUserId == null
                || currentUserId.get() == null
                ? "" : currentUserId.get().trim();

        String search = bookingSearchField.getText() == null
                ? "" : bookingSearchField.getText()
                .trim().toLowerCase(Locale.ROOT);

        filteredBookings.setPredicate(booking -> {

            // Never display another user's bookings.
            if (userId.isEmpty()
                    || booking.bookedBy() == null
                    || !booking.bookedBy().equalsIgnoreCase(userId)) {
                return false;
            }

            if (search.isEmpty()) {
                return true;
            }

            return contains(booking.bookingId(), search)
                    || contains(booking.roomCode(), search)
                    || contains(booking.date(), search)
                    || contains(booking.start(), search)
                    || contains(booking.end(), search);
        });

        bookingCountLabel.setText(
                filteredBookings.size() + " booking(s) for "
                        + (userId.isEmpty()
                        ? "no user selected" : userId));

        boolean empty = filteredBookings.isEmpty();

        emptyStateLabel.setVisible(empty);
        emptyStateLabel.setManaged(empty);
        emptyStateLabel.setText("No bookings found for this user.");
    }

    private boolean contains(String value, String search) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(search);
    }

    // Reload bookings after a new booking has been committed.
    public void refresh() {
        loadBookings();
    }

    @FXML
    private void handleRefreshBookings() {
        refresh();
    }
}
