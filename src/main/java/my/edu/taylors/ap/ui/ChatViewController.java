package my.edu.taylors.ap.ui;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.geometry.Insets;
import javafx.util.StringConverter;

import my.edu.taylors.ap.config.GroupProfile;
import my.edu.taylors.ap.config.HouseRules;
import my.edu.taylors.ap.ui.ConversationModel.Entry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class ChatViewController {

    // Existing application components
    private ConversationModel model;
    private ChatController controller;
    private GroupProfile profile;

    // Main layout
    @FXML private BorderPane rootPane;
    @FXML private HBox headerBar;
    @FXML private VBox chatPanel;

    // Header components
    @FXML private Label applicationTitleLabel;
    @FXML private Label groupCodeLabel;
    @FXML private Label userIdLabel;
    @FXML private TextField userIdField;
    @FXML private Button houseRulesButton;
    @FXML private Button clearMemoryButton;

    // Chat components
    @FXML private Label chatTitleLabel;
    @FXML private ListView<Entry> chatListView;
    @FXML private HBox inputBar;
    @FXML private TextField messageInputField;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Button cancelButton;
    @FXML private Button sendButton;
    @FXML private Button structuredButton;

    // Workspace components
    @FXML private TabPane workspaceTabPane;
    @FXML private BorderPane roomsTabHost;
    @FXML private BorderPane myBookingsTabHost;
    @FXML private ListView<String> traceListView;

    // Data tab components
    @FXML private ComboBox<Path> dataFilesComboBox;
    @FXML private Button refreshDataButton;
    @FXML private TextArea dataFileView;
    private RoomsViewController roomsViewController;
    private MyBookingsViewController myBookingsViewController;

    // Connect the existing model and controller to the FXML interface
    public void configure(
            ConversationModel model,
            ChatController controller,
            GroupProfile profile,
            String structuredLabel,
            List<Path> dataFiles) {

        this.model = model;
        this.controller = controller;
        this.profile = profile;

        // Connect the existing structured confirmation workflow
        controller.setConfirmer(this::confirm);

        // Refresh the Data tab after an AI operation
        controller.setAfterEachCall(this::refreshAfterEachCall);

        // Display the current application information
        applicationTitleLabel.setText(profile.scenario().title());
        groupCodeLabel.setText(profile.groupCode());
        structuredButton.setText(structuredLabel);

        // Keep the User ID field connected to the existing model
        userIdField.textProperty()
                .bindBidirectional(model.userIdProperty());

        // Display the existing conversation history
        chatListView.setItems(model.entries());
        chatListView.setCellFactory(list -> new EntryCell());

        model.entries().addListener(
                (ListChangeListener<Entry>) change -> {
                    if (!model.entries().isEmpty()) {
                        chatListView.scrollTo(model.entries().size() - 1);
                    }
                });

        // Display the existing live agent trace
        traceListView.setItems(model.traceLines());

        traceListView.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);

                setText(empty || item == null ? null : item);
                setFont(Font.font("Monospaced", 11));
            }
        });

        model.traceLines().addListener(
                (ListChangeListener<String>) change -> {
                    if (!model.traceLines().isEmpty()) {
                        traceListView.scrollTo(model.traceLines().size() - 1);
                    }
                });

        // Reflect the existing background Task status in the interface
        loadingIndicator.visibleProperty()
                .bind(model.busyProperty());

        loadingIndicator.managedProperty()
                .bind(loadingIndicator.visibleProperty());

        cancelButton.visibleProperty()
                .bind(model.busyProperty());

        cancelButton.managedProperty()
                .bind(cancelButton.visibleProperty());

        sendButton.disableProperty()
                .bind(model.busyProperty());

        structuredButton.disableProperty()
                .bind(model.busyProperty());

        // Configure the Data tab
        configureDataFiles(dataFiles);
        configureWorkspaceTabs(dataFiles);


    }

    // Configure the Data tab using the existing data file paths
    private void configureDataFiles(List<Path> dataFiles) {

        dataFilesComboBox.setItems(
                FXCollections.observableArrayList(dataFiles));

        dataFilesComboBox.setConverter(new StringConverter<>() {

            @Override
            public String toString(Path path) {
                return path == null ? "" : path.toString();
            }

            @Override
            public Path fromString(String text) {
                return null;
            }
        });

        if (!dataFiles.isEmpty()) {
            dataFilesComboBox.setValue(dataFiles.get(0));
            refreshDataFile();
        }

        dataFileView.setFont(Font.font("Monospaced", 11));
    }

    // Handle the Send button and Enter key
    @FXML
    private void handleSend() {

        String message = messageInputField.getText();

        if (message != null && !message.isBlank()) {
            controller.onSend(message);
            messageInputField.clear();
        }
    }

    // Handle structured booking requests
    @FXML
    private void handleStructured() {

        String message = messageInputField.getText();

        if (message != null && !message.isBlank()) {
            controller.onStructured(message);
            messageInputField.clear();
        }
    }

    // Cancel the existing background Task
    @FXML
    private void handleCancel() {
        controller.onCancel();
    }

    // Clear the current user's conversation memory
    @FXML
    private void handleClearMemory() {
        controller.onClearMemory();
    }

    // Display the existing house rules
    @FXML
    private void handleHouseRules() {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("House rules - " + profile.groupCode());

        alert.setHeaderText(
                profile.scenario().title()
                        + " (" + profile.watermarkId() + ")");

        TextArea rulesText = new TextArea(
                String.join("\n\n", HouseRules.forProfile(profile)));

        rulesText.setWrapText(true);
        rulesText.setEditable(false);
        rulesText.setPrefSize(560, 320);

        alert.getDialogPane().setContent(rulesText);
        alert.showAndWait();
    }

    // Display the selected data file
    @FXML
    private void handleDataFileChanged() {
        refreshDataFile();
    }

    // Refresh the selected data file
    @FXML
    private void handleRefreshData() {
        refreshDataFile();
    }

    private void refreshDataFile() {

        if (dataFilesComboBox == null || dataFileView == null) {
            return;
        }

        Path selectedFile = dataFilesComboBox.getValue();

        dataFileView.setText(readQuietly(selectedFile));
    }

    // Read a JSON file without crashing the interface
    private static String readQuietly(Path file) {

        if (file == null) {
            return "";
        }

        try {
            return Files.exists(file)
                    ? Files.readString(file)
                    : "(file not created yet: " + file + ")";

        } catch (IOException e) {
            return "Cannot read " + file + ": " + e.getMessage();
        }
    }

    // Preserve the existing human confirmation step
    private boolean confirm(String summary) {

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);

        alert.setTitle("Confirm");
        alert.setHeaderText("Commit this request?");

        TextArea summaryText = new TextArea(summary);

        summaryText.setWrapText(true);
        summaryText.setEditable(false);
        summaryText.setPrefSize(520, 240);

        alert.getDialogPane().setContent(summaryText);

        return alert.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .isPresent();
    }


    // Render conversation entries according to their roles
    private static final class EntryCell extends ListCell<Entry> {

        @Override
        protected void updateItem(Entry entry, boolean empty) {

            super.updateItem(entry, empty);

            if (empty || entry == null) {
                setText(null);
                setBackground(Background.EMPTY);
                return;
            }

            setWrapText(true);
            setPrefWidth(0);
            setPadding(new Insets(8));

            setText("[" + entry.time() + "] "
                    + entry.role() + ":\n"
                    + entry.text());

            Color cellColor = switch (entry.role()) {
                case USER -> Color.web("#EEF4FF");
                case AGENT -> Color.WHITE;
                case SYSTEM -> Color.web("#F4F4F4");
                case ERROR -> Color.web("#FDECEA");
            };

            setTextFill(
                    entry.role() == ConversationModel.Role.ERROR
                            ? Color.web("#8A1C12")
                            : Color.web("#263445"));

            setFont(
                    entry.role() == ConversationModel.Role.SYSTEM
                            ? Font.font("Monospaced", 11)
                            : Font.font("System", 13));

            setBackground(
                    new Background(
                            new BackgroundFill(
                                    cellColor,
                                    new CornerRadii(4),
                                    new Insets(2))));
        }
    }


    private void configureWorkspaceTabs(List<Path> dataFiles) {

        Path roomsFile = findDataFile(dataFiles, "rooms.json");
        Path bookingsFile = findDataFile(dataFiles, "bookings.json");

        // Load the Rooms interface.
        try {

            FXMLLoader roomsLoader = new FXMLLoader(
                    getClass().getResource("rooms-view.fxml"));

            Parent roomsView = roomsLoader.load();

            roomsViewController = roomsLoader.getController();

            roomsViewController.configure(roomsFile);

            roomsTabHost.setCenter(roomsView);

        } catch (IOException e) {

            roomsTabHost.setCenter(
                    new Label("Unable to load Rooms: " + e.getMessage()));
        }

        // Load the My Bookings interface.
        try {

            FXMLLoader bookingsLoader = new FXMLLoader(
                    getClass().getResource("my-bookings-view.fxml"));

            Parent bookingsView = bookingsLoader.load();

            myBookingsViewController =
                    bookingsLoader.getController();

            myBookingsViewController.configure(
                    bookingsFile,
                    model.userIdProperty());

            myBookingsTabHost.setCenter(bookingsView);

        } catch (IOException e) {

            myBookingsTabHost.setCenter(
                    new Label("Unable to load My Bookings: " + e.getMessage()));
        }
    }

    // Find the requested file in the existing data file list.
    private Path findDataFile(List<Path> dataFiles, String fileName) {

        return dataFiles.stream()
                .filter(path -> path.getFileName() != null
                        && path.getFileName().toString()
                        .equalsIgnoreCase(fileName))
                .findFirst()
                .orElse(null);
    }

    // Refresh the data viewer and personal bookings after AI operations.
    private void refreshAfterEachCall() {

        refreshDataFile();

        if (myBookingsViewController != null) {
            myBookingsViewController.refresh();
        }
    }

}
