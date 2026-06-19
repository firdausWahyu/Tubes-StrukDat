package com.minisearchengine.controller;

import com.minisearchengine.core.SearchEngine;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;

import java.net.URL;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Controller untuk HistoryView.fxml.
 *
 * Tanggung jawab:
 * 1. Tampilkan semua riwayat pencarian di ListView kiri
 * 2. Klik history → tampilkan keyword suggestion terkait di ListView kanan
 * 3. Klik "Cari Keyword Terpilih" → navigasi ke SearchView dan jalankan pencarian
 * 4. Hapus semua history
 */
public class HistoryController implements Initializable {

    // -------------------------------------------------------------------------
    // FXML Injections
    // -------------------------------------------------------------------------

    @FXML private ListView<String> listHistory;
    @FXML private Button           btnClearHistory;

    @FXML private HBox  selectedKeywordBar;
    @FXML private Label lblSelectedKeyword;

    @FXML private ListView<String> listSuggestions;
    @FXML private Button           btnSearchAgain;

    // -------------------------------------------------------------------------
    // State
    // -------------------------------------------------------------------------

    private SearchEngine   searchEngine;
    private MainController mainController;

    private final ObservableList<String> historyData    = FXCollections.observableArrayList();
    private final ObservableList<String> suggestionData = FXCollections.observableArrayList();

    // Keyword yang sedang dipilih di listHistory
    private String selectedKeyword;

    // -------------------------------------------------------------------------
    // Initializable
    // -------------------------------------------------------------------------

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        listHistory.setItems(historyData);
        listSuggestions.setItems(suggestionData);

        // Nonaktifkan tombol cari ulang sampai ada yang dipilih
        btnSearchAgain.setDisable(true);
    }

    // -------------------------------------------------------------------------
    // Dependency injection
    // -------------------------------------------------------------------------

    public void setSearchEngine(SearchEngine engine) {
        this.searchEngine = engine;
        refreshHistory();
    }

    public void setMainController(MainController mc) {
        this.mainController = mc;
    }

    // -------------------------------------------------------------------------
    // Event handlers — FXML
    // -------------------------------------------------------------------------

    /**
     * Klik item di listHistory.
     * Single click → tampilkan suggestion terkait keyword tersebut.
     * Double click → langsung cari ulang.
     */
    @FXML
    private void onHistoryClicked(MouseEvent event) {
        String selected = listHistory.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        selectedKeyword = selected;
        showSuggestionsFor(selected);
        btnSearchAgain.setDisable(false);

        // Double click → langsung cari
        if (event.getClickCount() == 2) {
            onSearchAgain();
        }
    }

    /**
     * Klik item di listSuggestions.
     * Single click → set sebagai keyword yang akan dicari.
     * Double click → langsung cari.
     */
    @FXML
    private void onSuggestionClicked(MouseEvent event) {
        String selected = listSuggestions.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        selectedKeyword = selected;
        lblSelectedKeyword.setText(selected);
        btnSearchAgain.setDisable(false);

        // Double click → langsung cari
        if (event.getClickCount() == 2) {
            onSearchAgain();
        }
    }

    /**
     * Tombol "Cari Keyword Terpilih" diklik.
     * Navigasi ke SearchView lalu jalankan pencarian.
     */
    @FXML
    private void onSearchAgain() {
        if (selectedKeyword == null || mainController == null) return;
        mainController.navigateToSearchWithKeyword(selectedKeyword);
    }

    /**
     * Tombol "Hapus Semua" diklik.
     * Konfirmasi dulu sebelum hapus.
     */
    @FXML
    private void onClearHistory() {
        if (historyData.isEmpty()) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Hapus History");
        confirm.setHeaderText("Hapus semua riwayat pencarian?");
        confirm.setContentText("Tindakan ini tidak bisa dibatalkan.");
        confirm.getDialogPane().setStyle("-fx-background-color: #1e1f2e;");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                searchEngine.clearHistory();
                refreshHistory();
                clearSuggestions();
                if (mainController != null) mainController.refreshStats();
            }
        });
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** Muat ulang data history dari SearchEngine ke ListView. */
    private void refreshHistory() {
        if (searchEngine == null) return;
        historyData.setAll(searchEngine.getSearchHistory());
    }

    /**
     * Tampilkan keyword suggestion terkait di panel kanan.
     * Menggabungkan:
     * - Related keywords dari InvertedIndex (kata yang sering muncul bersama)
     * - Autocomplete suggestions dari history (keyword serupa yang pernah dicari)
     */
    private void showSuggestionsFor(String keyword) {
        suggestionData.clear();

        // Related keywords dari dokumen
        List<String> related = searchEngine.getRelatedKeywords(keyword, 6);

        // Autocomplete dari history (prefix match)
        List<String> fromHistory = searchEngine.getAutocompleteSuggestions(keyword);

        // Gabungkan, hindari duplikat
        for (String kw : fromHistory) {
            if (!kw.equals(keyword) && !suggestionData.contains(kw)) {
                suggestionData.add(kw);
            }
        }
        for (String kw : related) {
            if (!kw.equals(keyword) && !suggestionData.contains(kw)) {
                suggestionData.add(kw);
            }
        }

        // Update label "Terkait dengan: ..."
        lblSelectedKeyword.setText(keyword);
        selectedKeywordBar.setVisible(true);
        selectedKeywordBar.setManaged(true);
    }

    private void clearSuggestions() {
        suggestionData.clear();
        selectedKeyword = null;
        selectedKeywordBar.setVisible(false);
        selectedKeywordBar.setManaged(false);
        btnSearchAgain.setDisable(true);
    }
}
