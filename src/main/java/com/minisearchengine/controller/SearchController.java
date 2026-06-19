package com.minisearchengine.controller;


import com.minisearchengine.core.SearchEngine;
import com.minisearchengine.core.TFIDFCalculator;
import com.minisearchengine.model.Document;
import com.minisearchengine.model.SearchResult;
import org.controlsfx.control.textfield.AutoCompletionBinding;
import org.controlsfx.control.textfield.TextFields;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Controller untuk SearchView.fxml.
 *
 * Tanggung jawab:
 * 1. Terima input keyword dari pengguna
 * 2. Panggil SearchEngine.search() dan tampilkan hasil di TableView
 * 3. Autocomplete via ControlsFX AutoCompletionTextFieldBinding
 * 4. Tampilkan suggestion chips dari history
 * 5. Kelola state tiga tampilan: placeholder, not-found, results
 */
public class SearchController implements Initializable {

    // -------------------------------------------------------------------------
    // FXML Injections
    // -------------------------------------------------------------------------

    // Search bar
    @FXML private HBox      searchInputWrap;
    @FXML private TextField searchField;
    @FXML private Button    btnSearch;
    @FXML private Button    btnClear;

    // Suggestion bar
    @FXML private HBox suggestionBar;
    @FXML private HBox suggestionChips;

    // Status bar
    @FXML private HBox     statusBar;
    @FXML private FontIcon statusIcon;
    @FXML private Label    lblStatus;
    @FXML private Label    lblQueryTime;

    // Tiga state area
    @FXML private VBox placeholderEmpty;
    @FXML private VBox placeholderNotFound;
    @FXML private VBox resultsSection;
    @FXML private Label lblNotFound;

    // Results header
    @FXML private Label    lblResultCount;
    @FXML private ComboBox<String> cmbSortOrder;

    // TableView & kolom
    @FXML private TableView<SearchResult>       tableResults;
    @FXML private TableColumn<SearchResult, Integer> colRank;
    @FXML private TableColumn<SearchResult, String>  colName;
    @FXML private TableColumn<SearchResult, String>  colSnippet;
    @FXML private TableColumn<SearchResult, Double>  colScore;
    @FXML private TableColumn<SearchResult, String>  colRelevance;

    // -------------------------------------------------------------------------
    // State
    // -------------------------------------------------------------------------

    private SearchEngine   searchEngine;
    private MainController mainController;

    // Data tabel
    private final ObservableList<SearchResult> resultData = FXCollections.observableArrayList();

    // Hasil terakhir (untuk re-sort)
    private List<SearchResult> lastResults;

    // -------------------------------------------------------------------------
    // Initializable
    // -------------------------------------------------------------------------

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupTableColumns();
        setupSortComboBox();
        setupClearButton();
        showState(State.EMPTY);
    }

    // -------------------------------------------------------------------------
    // Dependency injection dari MainController
    // -------------------------------------------------------------------------

    public void setSearchEngine(SearchEngine engine) {
        this.searchEngine = engine;
        setupAutocomplete();
    }

    public void setMainController(MainController mc) {
        this.mainController = mc;
    }

    // -------------------------------------------------------------------------
    // Setup
    // -------------------------------------------------------------------------

    /** Bind kolom TableView ke property SearchResult. */
    private void setupTableColumns() {
        // Rank — pakai lambda, bukan PropertyValueFactory
        colRank.setCellValueFactory(
                c -> c.getValue().rankProperty().asObject()
        );

        // Nama dokumen
        colName.setCellValueFactory(
                c -> c.getValue().docNameProperty()
        );

        // Snippet
        colSnippet.setCellValueFactory(
                c -> c.getValue().snippetProperty()
        );

        // Score — format 4 desimal
        colScore.setCellValueFactory(
                c -> c.getValue().scoreProperty().asObject()
        );
        colScore.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double score, boolean empty) {
                super.updateItem(score, empty);
                if (empty || score == null) {
                    setText(null);
                } else {
                    setText(String.format("%.4f", score));
                    setStyle("-fx-text-fill: #7ab3ff; -fx-font-family: monospace;");
                }
            }
        });

        // Relevansi — ambil dari method getRelevanceLabel()
        colRelevance.setCellValueFactory(
                c -> new javafx.beans.property.SimpleStringProperty(
                        c.getValue().getRelevanceLabel()
                )
        );
        colRelevance.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String label, boolean empty) {
                super.updateItem(label, empty);
                if (empty || label == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(label);
                    switch (label) {
                        case "Sangat relevan" -> setStyle("-fx-text-fill: #3ecf8e; -fx-font-weight: bold;");
                        case "Relevan"        -> setStyle("-fx-text-fill: #f5a623; -fx-font-weight: bold;");
                        case "Cukup relevan"  -> setStyle("-fx-text-fill: #9394b0;");
                        default               -> setStyle("-fx-text-fill: #5c5e80;");
                    }
                }
            }
        });

        tableResults.setItems(resultData);
    }

    /** Setup pilihan urutan di ComboBox. */
    private void setupSortComboBox() {
        cmbSortOrder.setItems(FXCollections.observableArrayList(
                "Skor Tertinggi", "Skor Terendah", "Nama A-Z", "Nama Z-A"
        ));
        cmbSortOrder.getSelectionModel().selectFirst();
    }

    /**
     * Ikat ControlsFX AutoCompletionBinding ke searchField.
     * Setiap kali teks berubah, getSuggestionsForControlsFX() dipanggil
     * dan dropdown suggestion muncul otomatis.
     */
    private void setupAutocomplete() {
        if (searchEngine == null) return;

        TextFields.bindAutoCompletion(
                searchField,
                request -> searchEngine.getSuggestionsForControlsFX(request.getUserText())
        );
    }

    /**
     * Tampilkan/sembunyikan tombol clear (X) di search bar
     * tergantung apakah field kosong atau tidak.
     */
    private void setupClearButton() {
        // Show/hide clear button
        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            btnClear.setVisible(newVal != null && !newVal.isEmpty());
        });

        // Toggle border biru saat focused — karena JavaFX HBox
        // tidak support :focused-within, kita atur via Java
        searchField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (searchInputWrap == null) return;
            if (isFocused) {
                searchInputWrap.getStyleClass().add("search-input-wrap-focused");
            } else {
                searchInputWrap.getStyleClass().remove("search-input-wrap-focused");
            }
        });
    }

    // -------------------------------------------------------------------------
    // Event handlers — FXML
    // -------------------------------------------------------------------------

    /** Tombol "Cari" diklik. */
    @FXML
    private void onSearch() {
        String query = searchField.getText();
        if (query == null || query.trim().isEmpty()) {
            searchField.requestFocus();
            return;
        }
        executeSearch(query.trim());
    }

    /** Tombol clear (X) diklik. */
    @FXML
    private void onClearSearch() {
        searchField.clear();
        searchField.requestFocus();
        showState(State.EMPTY);
        setStatusBarVisible(false);
        setSuggestionBarVisible(false);
    }

    /** Enter di search field. */
    @FXML
    private void onSearchKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ENTER) {
            onSearch();
        }
    }

    /** ComboBox sort berubah. */
    @FXML
    private void onSortChanged() {
        if (lastResults == null || lastResults.isEmpty()) return;
        applySortAndDisplay(lastResults);
    }

    /** Klik baris → buka halaman detail dokumen. */
    @FXML
    private void onRowClicked(MouseEvent event) {
        SearchResult selected = tableResults.getSelectionModel().getSelectedItem();
        if (selected != null && mainController != null) {
            mainController.showDocumentDetail(selected, searchField.getText());
        }
    }

    // -------------------------------------------------------------------------
    // Core: eksekusi pencarian
    // -------------------------------------------------------------------------

    /**
     * Jalankan pencarian, ukur waktu, tampilkan hasil.
     * Dipanggil dari onSearch() dan triggerSearch() (dari MainController).
     */
    private void executeSearch(String query) {
        if (searchEngine == null) return;

        long start = System.currentTimeMillis();

        List<SearchResult> results = searchEngine.search(query);

        long elapsed = System.currentTimeMillis() - start;

        // Update stats di sidebar
        if (mainController != null) mainController.refreshStats();

        // Tampilkan hasil
        if (results.isEmpty()) {
            showState(State.NOT_FOUND);
            lblNotFound.setText("Tidak ada hasil untuk \"" + query + "\"");
            setStatusBar(false, "Pencarian selesai — 0 hasil", elapsed + " ms");
        } else {
            lastResults = results;
            applySortAndDisplay(results);
            showState(State.RESULTS);
            lblResultCount.setText(results.size() + " hasil ditemukan untuk \"" + query + "\"");
            setStatusBar(true, results.size() + " dokumen ditemukan", elapsed + " ms");
            showSuggestionChips(query);
        }

        setStatusBarVisible(true);
        searchField.setText(query);
    }

    /**
     * Sort hasil sesuai pilihan ComboBox lalu masukkan ke TableView.
     */
    private void applySortAndDisplay(List<SearchResult> results) {
        String sort = cmbSortOrder.getValue();
        List<SearchResult> sorted = new java.util.ArrayList<>(results);

        switch (sort) {
            case "Skor Terendah" -> sorted.sort(
                    java.util.Comparator.comparingDouble(SearchResult::getScore));
            case "Nama A-Z"      -> sorted.sort(
                    java.util.Comparator.comparing(SearchResult::getDocName));
            case "Nama Z-A"      -> sorted.sort(
                    java.util.Comparator.comparing(SearchResult::getDocName).reversed());
            default              -> sorted.sort(
                    java.util.Comparator.comparingDouble(SearchResult::getScore).reversed());
        }

        // Re-assign rank setelah sort
        for (int i = 0; i < sorted.size(); i++) {
            sorted.get(i).setRank(i + 1);
        }

        resultData.setAll(sorted);
    }

    // -------------------------------------------------------------------------
    // Suggestion chips
    // -------------------------------------------------------------------------

    /**
     * Tampilkan chip keyword terkait di bawah search bar.
     * Klik chip → langsung cari keyword tersebut.
     */
    private void showSuggestionChips(String query) {
        List<String> related = searchEngine.getRelatedKeywords(query, 4);
        if (related.isEmpty()) {
            setSuggestionBarVisible(false);
            return;
        }

        suggestionChips.getChildren().clear();
        for (String kw : related) {
            Button chip = new Button(kw);
            chip.getStyleClass().add("suggestion-chip");
            chip.setOnAction(e -> {
                searchField.setText(kw);
                executeSearch(kw);
            });
            suggestionChips.getChildren().add(chip);
        }

        setSuggestionBarVisible(true);
    }

    // -------------------------------------------------------------------------
    // API publik — dipanggil MainController
    // -------------------------------------------------------------------------

    /**
     * Jalankan pencarian dari luar (misal: dari HistoryController).
     * Langsung set teks dan eksekusi tanpa klik tombol.
     */
    public void triggerSearch(String keyword) {
        Platform.runLater(() -> {
            searchField.setText(keyword);
            executeSearch(keyword);
        });
    }

    // -------------------------------------------------------------------------
    // UI state helpers
    // -------------------------------------------------------------------------

    private enum State { EMPTY, NOT_FOUND, RESULTS }

    private void showState(State state) {
        placeholderEmpty.setVisible(state == State.EMPTY);
        placeholderEmpty.setManaged(state == State.EMPTY);

        placeholderNotFound.setVisible(state == State.NOT_FOUND);
        placeholderNotFound.setManaged(state == State.NOT_FOUND);

        resultsSection.setVisible(state == State.RESULTS);
        resultsSection.setManaged(state == State.RESULTS);
    }

    private void setStatusBarVisible(boolean visible) {
        statusBar.setVisible(visible);
        statusBar.setManaged(visible);
    }

    private void setSuggestionBarVisible(boolean visible) {
        suggestionBar.setVisible(visible);
        suggestionBar.setManaged(visible);
    }

    private void setStatusBar(boolean success, String message, String time) {
        lblStatus.setText(message);
        lblQueryTime.setText(time);
        statusIcon.setIconLiteral(success ? "fas-check-circle" : "fas-exclamation-circle");
        statusIcon.getStyleClass().setAll(success ? "status-icon-ok" : "status-icon-err");
    }
}