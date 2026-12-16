
package my.edu.taylors.ap.ui;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import my.edu.taylors.ap.scenario.rooms.Room;

import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class RoomsViewController {

    private static final Gson GSON = new Gson();

    private static final Type ROOM_LIST_TYPE =
            new TypeToken<List<Room>>() {}.getType();

    @FXML private ComboBox<String> roomTypeFilter;
    @FXML private TextField minCapacityField;
    @FXML private CheckBox projectorOnlyCheckBox;

    @FXML private TableView<Room> roomTableView;

    @FXML private TableColumn<Room, String> roomCodeColumn;
    @FXML private TableColumn<Room, String> roomTypeColumn;
    @FXML private TableColumn<Room, Number> capacityColumn;
    @FXML private TableColumn<Room, String> projectorColumn;

    @FXML private Label roomCountLabel;
    @FXML private Label roomDetailsLabel;

    private final ObservableList<Room> allRooms =
            FXCollections.observableArrayList();

    private FilteredList<Room> filteredRooms;
    private Path roomsFile;

    @FXML
    private void initialize() {

        // Connect Room record fields to the TableView columns.
        roomCodeColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().code()));

        roomTypeColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().type()));

        capacityColumn.setCellValueFactory(cell ->
                new ReadOnlyIntegerWrapper(cell.getValue().capacity()));

        projectorColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        cell.getValue().projector() ? "Yes" : "No"));

        // Create a filtered view without modifying the original room list.
        filteredRooms = new FilteredList<>(allRooms, room -> true);

        SortedList<Room> sortedRooms = new SortedList<>(filteredRooms);

        sortedRooms.comparatorProperty()
                .bind(roomTableView.comparatorProperty());

        roomTableView.setItems(sortedRooms);

        // Automatically apply filters when the user changes a control.
        roomTypeFilter.valueProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters());

        minCapacityField.textProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters());

        projectorOnlyCheckBox.selectedProperty().addListener(
                (obs, oldValue, newValue) -> applyFilters());

        // Display details when a room is selected.
        roomTableView.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, oldRoom, selectedRoom) ->
                        showRoomDetails(selectedRoom));
    }

    // Receive the existing rooms.json path from the main controller.
    public void configure(Path roomsFile) {
        this.roomsFile = roomsFile;
        loadRooms();
    }

    private void loadRooms() {

        allRooms.clear();

        if (roomsFile == null || !Files.exists(roomsFile)) {
            roomCountLabel.setText("Room data file is unavailable.");
            return;
        }

        try (Reader reader = Files.newBufferedReader(roomsFile)) {

            List<Room> rooms = GSON.fromJson(
                    reader, ROOM_LIST_TYPE);

            if (rooms != null) {
                allRooms.setAll(rooms);
            }

            roomTypeFilter.getItems().clear();
            roomTypeFilter.getItems().add("All types");

            allRooms.stream()
                    .map(Room::type)
                    .distinct()
                    .sorted()
                    .forEach(type ->
                            roomTypeFilter.getItems().add(type));

            roomTypeFilter.setValue("All types");

            applyFilters();

        } catch (Exception e) {

            roomCountLabel.setText(
                    "Unable to load rooms: " + e.getMessage());
        }
    }

    private void applyFilters() {

        if (filteredRooms == null) {
            return;
        }

        String selectedType = roomTypeFilter.getValue();

        String capacityText = minCapacityField.getText() == null
                ? "" : minCapacityField.getText().trim();

        int minimumCapacity = 0;

        if (!capacityText.isEmpty()) {

            try {
                minimumCapacity = Integer.parseInt(capacityText);

                if (minimumCapacity < 0) {
                    roomCountLabel.setText(
                            "Minimum capacity cannot be negative.");
                    filteredRooms.setPredicate(room -> false);
                    return;
                }

            } catch (NumberFormatException e) {

                roomCountLabel.setText(
                        "Enter a valid whole number for capacity.");

                filteredRooms.setPredicate(room -> false);
                return;
            }
        }

        final int requiredCapacity = minimumCapacity;
        boolean projectorRequired =
                projectorOnlyCheckBox.isSelected();

        filteredRooms.setPredicate(room ->

                (selectedType == null
                        || selectedType.equals("All types")
                        || room.type().equalsIgnoreCase(selectedType))

                        && room.capacity() >= requiredCapacity

                        && (!projectorRequired || room.projector())
        );

        roomCountLabel.setText(
                "Showing " + filteredRooms.size()
                        + " of " + allRooms.size() + " rooms");
    }

    private void showRoomDetails(Room room) {

        if (room == null) {
            roomDetailsLabel.setText(
                    "Select a room to view its details.");
            return;
        }

        roomDetailsLabel.setText(
                room.code() + " | " + room.type()
                        + " | Capacity: " + room.capacity()
                        + " | Projector: "
                        + (room.projector() ? "Available" : "Not available"));
    }

    @FXML
    private void handleClearFilters() {

        roomTypeFilter.setValue("All types");
        minCapacityField.clear();
        projectorOnlyCheckBox.setSelected(false);

        applyFilters();
    }

    @FXML
    private void handleRefreshRooms() {
        loadRooms();
    }
}
