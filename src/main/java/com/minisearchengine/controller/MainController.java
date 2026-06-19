package com.minisearchengine.controller;

import com.minisearchengine.core.SearchEngine;
import com.minisearchengine.model.SearchResult;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.io.IOException;
import java.net.URL;
import java.util.ResourceBundle;

/**
 * Controller untuk MainView.fxml.
 *
 * Tanggung jawab:
 * 1. Menyimpan satu instance SearchEngine yang dibagi ke semua child controller
 * 2. Mengelola navigasi antar view (Search, Document, History)
 * 3. Update stats panel di sidebar (jumlah dokumen, keyword, history)
 * 4. Memuat child view ke contentArea via FXMLLoader
 */
public class MainController implements Initializable {

    // -------------------------------------------------------------------------
    // FXML Injections
    // -------------------------------------------------------------------------

    @FXML private StackPane contentArea;

    // Tombol navigasi sidebar
    @FXML private Button btnSearch;
    @FXML private Button btnDocument;
    @FXML private Button btnHistory;

    // Stats panel
    @FXML private Label lblDocCount;
    @FXML private Label lblKeywordCount;
    @FXML private Label lblHistoryCount;

    // -------------------------------------------------------------------------
    // State
    // -------------------------------------------------------------------------

    // Satu instance SearchEngine dibagi ke semua child controller
    private final SearchEngine searchEngine = new SearchEngine();

    // Referensi ke child controller aktif (untuk refresh stats)
    private SearchController  searchController;
    private DocumentController documentController;
    private HistoryController  historyController;

    // Tombol yang sedang aktif
    private Button activeNavBtn;

    // -------------------------------------------------------------------------
    // Initializable
    // -------------------------------------------------------------------------

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        // Load sample data agar app tidak kosong saat pertama dibuka
        searchEngine.loadSampleData();

        // Tampilkan SearchView sebagai view default
        showSearchView();

        // Update stats awal
        refreshStats();
    }

    // -------------------------------------------------------------------------
    // Navigasi
    // -------------------------------------------------------------------------

    /**
     * Tampilkan SearchView di contentArea.
     * Dipanggil saat tombol "Pencarian" diklik atau saat app pertama dibuka.
     */
    @FXML
    public void showSearchView() {
        try {
            FXMLLoader loader = makeFXMLLoader("SearchView.fxml");
            Node view = loader.load();

            searchController = loader.getController();
            searchController.setMainController(this);
            searchController.setSearchEngine(searchEngine);

            setContent(view);
            setActiveNav(btnSearch);
        } catch (IOException e) {
            showLoadError("SearchView.fxml", e);
        }
    }

    /**
     * Tampilkan DocumentView di contentArea.
     */
    @FXML
    public void showDocumentView() {
        try {
            FXMLLoader loader = makeFXMLLoader("DocumentView.fxml");
            Node view = loader.load();

            documentController = loader.getController();
            documentController.setMainController(this);
            documentController.setSearchEngine(searchEngine);

            setContent(view);
            setActiveNav(btnDocument);
        } catch (IOException e) {
            showLoadError("DocumentView.fxml", e);
        }
    }

    /**
     * Tampilkan HistoryView di contentArea.
     */
    @FXML
    public void showHistoryView() {
        try {
            FXMLLoader loader = makeFXMLLoader("HistoryView.fxml");
            Node view = loader.load();

            historyController = loader.getController();
            historyController.setMainController(this);
            historyController.setSearchEngine(searchEngine);

            setContent(view);
            setActiveNav(btnHistory);
        } catch (IOException e) {
            showLoadError("HistoryView.fxml", e);
        }
    }

    // -------------------------------------------------------------------------
    // Stats — dipanggil child controller setelah ada perubahan data
    // -------------------------------------------------------------------------

    /**
     * Update semua angka di stats panel sidebar.
     * Dipanggil oleh DocumentController setelah dokumen ditambah,
     * dan oleh SearchController setelah pencarian dilakukan.
     */
    public void refreshStats() {
        lblDocCount.setText(String.valueOf(searchEngine.getDocumentCount()));
        lblKeywordCount.setText(String.valueOf(searchEngine.getKeywordCount()));
        lblHistoryCount.setText(String.valueOf(searchEngine.getSearchHistory().size()));
    }


    /**
     * Tampilkan halaman detail dokumen.
     * Dipanggil oleh SearchController saat baris diklik.
     */
    public void showDocumentDetail(SearchResult result, String query) {
        try {
            FXMLLoader loader = makeFXMLLoader("DocumentDetailView.fxml");
            Node view = loader.load();

            DocumentDetailController ctrl = loader.getController();
            ctrl.setMainController(this);
            ctrl.setSearchEngine(searchEngine);
            ctrl.setData(result, query);

            setContent(view);
            // Tidak ubah active nav — tetap di Pencarian
        } catch (IOException e) {
            showLoadError("DocumentDetailView.fxml", e);
        }
    }

    /**
     * Navigasi ke SearchView lalu jalankan pencarian dengan keyword tertentu.
     * Dipanggil oleh HistoryController saat pengguna klik "Cari Ulang".
     *
     * @param keyword keyword yang akan dicari
     */
    public void navigateToSearchWithKeyword(String keyword) {
        showSearchView();
        if (searchController != null && keyword != null) {
            searchController.triggerSearch(keyword);
        }
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /** Ganti konten di StackPane tengah. */
    private void setContent(Node view) {
        contentArea.getChildren().setAll(view);
    }

    /**
     * Set tombol nav yang aktif: tambah styleClass "nav-btn-active",
     * hapus dari tombol sebelumnya.
     */
    private void setActiveNav(Button btn) {
        if (activeNavBtn != null) {
            activeNavBtn.getStyleClass().remove("nav-btn-active");
        }
        btn.getStyleClass().add("nav-btn-active");
        activeNavBtn = btn;
    }

    /** Buat FXMLLoader untuk file FXML di classpath resources. */
    private FXMLLoader makeFXMLLoader(String fxmlFile) {
        return new FXMLLoader(
                getClass().getResource("/com/minisearchengine/" + fxmlFile)
        );
    }

    /** Tampilkan error sederhana di contentArea jika FXML gagal dimuat. */
    private void showLoadError(String file, Exception e) {
        e.printStackTrace();
        Label err = new Label("Gagal memuat " + file + ": " + e.getMessage());
        err.setStyle("-fx-text-fill: #ff6b6b; -fx-font-size: 13px;");
        contentArea.getChildren().setAll(err);
    }
}