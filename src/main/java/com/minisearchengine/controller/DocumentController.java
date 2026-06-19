package com.minisearchengine.controller;

import com.minisearchengine.core.SearchEngine;
import com.minisearchengine.core.Tokenizer;
import com.minisearchengine.model.Document;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.util.ResourceBundle;
import java.util.Set;

/**
 * Controller untuk DocumentView.fxml.
 *
 * Tanggung jawab:
 * 1. Validasi form input (nama & isi dokumen)
 * 2. Preview token sebelum dokumen diindeks
 * 3. Kirim dokumen ke SearchEngine.addDocument()
 * 4. Tampilkan daftar dokumen yang sudah terindeks
 */
public class DocumentController implements Initializable {

    // -------------------------------------------------------------------------
    // FXML Injections
    // -------------------------------------------------------------------------

    @FXML private TextField fieldName;
    @FXML private TextArea  fieldContent;

    @FXML private Label errName;
    @FXML private Label errContent;
    @FXML private Label lblWordCount;

    @FXML private VBox      tokenPreview;
    @FXML private FlowPane  tokenPane;

    @FXML private Button btnPreview;
    @FXML private Button btnReset;
    @FXML private Button btnSubmit;

    @FXML private HBox  notifSuccess;
    @FXML private Label lblSuccess;

    @FXML private Label    lblIndexedCount;
    @FXML private ListView<String> listDocuments;

    // -------------------------------------------------------------------------
    // State
    // -------------------------------------------------------------------------

    private SearchEngine   searchEngine;
    private MainController mainController;

    private final Tokenizer tokenizer = new Tokenizer();
    private final ObservableList<String> docListData = FXCollections.observableArrayList();

    // -------------------------------------------------------------------------
    // Initializable
    // -------------------------------------------------------------------------

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        listDocuments.setItems(docListData);

        // Update word count realtime saat konten diketik
        fieldContent.textProperty().addListener((obs, oldVal, newVal) -> {
            int words = newVal == null || newVal.trim().isEmpty()
                    ? 0
                    : newVal.trim().split("\\s+").length;
            lblWordCount.setText(words + " kata");

            // Sembunyikan token preview & notif saat konten berubah
            setTokenPreviewVisible(false);
            setNotifVisible(false);
        });

        // Sembunyikan error saat user mulai mengetik
        fieldName.textProperty().addListener((obs, o, n) -> {
            setError(errName, null);
            setNotifVisible(false);
        });
    }

    // -------------------------------------------------------------------------
    // Dependency injection
    // -------------------------------------------------------------------------

    public void setSearchEngine(SearchEngine engine) {
        this.searchEngine = engine;
        refreshDocumentList();
    }

    public void setMainController(MainController mc) {
        this.mainController = mc;
    }

    // -------------------------------------------------------------------------
    // Event handlers — FXML
    // -------------------------------------------------------------------------

    /**
     * Tombol "Preview Token" diklik.
     * Tokenisasi konten dan tampilkan chip tiap token di FlowPane.
     */
    @FXML
    private void onPreview() {
        String content = fieldContent.getText();
        if (content == null || content.trim().isEmpty()) {
            setError(errContent, "Isi dokumen tidak boleh kosong untuk preview.");
            return;
        }

        setError(errContent, null);

        // Tokenisasi gabungan nama + konten
        String combined = fieldName.getText() + " " + content;
        Set<String> tokens = tokenizer.getUniqueTokens(combined);

        // Tampilkan chip token di FlowPane
        tokenPane.getChildren().clear();
        for (String token : tokens) {
            Label chip = new Label(token);
            chip.getStyleClass().add("token-chip");
            tokenPane.getChildren().add(chip);
        }

        setTokenPreviewVisible(true);
    }

    /**
     * Tombol "Tambah Dokumen" diklik.
     * Validasi → addDocument() → refresh list → reset form.
     */
    @FXML
    private void onSubmit() {
        if (!validateForm()) return;

        String name    = fieldName.getText().trim();
        String content = fieldContent.getText().trim();

        try {
            Document doc = searchEngine.addDocument(name, content);

            // Update UI
            refreshDocumentList();
            if (mainController != null) mainController.refreshStats();

            // Tampilkan notif sukses
            lblSuccess.setText("Dokumen \"" + doc.getName() + "\" berhasil ditambahkan. "
                    + "(" + doc.getTotalWords() + " kata terindeks)");
            setNotifVisible(true);

            // Reset form setelah berhasil
            clearForm();

        } catch (Exception e) {
            setError(errName, "Gagal menambahkan dokumen: " + e.getMessage());
        }
    }

    /**
     * Tombol "Reset" diklik — bersihkan form.
     */
    @FXML
    private void onReset() {
        clearForm();
    }

    // -------------------------------------------------------------------------
    // Validasi
    // -------------------------------------------------------------------------

    private boolean validateForm() {
        boolean valid = true;

        String name = fieldName.getText();
        if (name == null || name.trim().isEmpty()) {
            setError(errName, "Nama dokumen tidak boleh kosong.");
            valid = false;
        } else {
            setError(errName, null);
        }

        String content = fieldContent.getText();
        if (content == null || content.trim().isEmpty()) {
            setError(errContent, "Isi dokumen tidak boleh kosong.");
            valid = false;
        } else if (content.trim().split("\\s+").length < 3) {
            setError(errContent, "Isi dokumen terlalu pendek (minimal 3 kata).");
            valid = false;
        } else {
            setError(errContent, null);
        }

        return valid;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** Refresh ListView dokumen dari SearchEngine. */
    private void refreshDocumentList() {
        if (searchEngine == null) return;

        docListData.clear();
        int i = 1;
        for (Document doc : searchEngine.getAllDocuments()) {
            docListData.add(i + ".  " + doc.getName()
                    + "   (" + doc.getTotalWords() + " kata)");
            i++;
        }

        lblIndexedCount.setText(searchEngine.getDocumentCount() + " dokumen");
    }

    private void clearForm() {
        fieldName.clear();
        fieldContent.clear();
        setError(errName, null);
        setError(errContent, null);
        setTokenPreviewVisible(false);
        setNotifVisible(false);
        lblWordCount.setText("0 kata");
        fieldName.requestFocus();
    }

    private void setError(Label label, String msg) {
        if (msg == null || msg.isEmpty()) {
            label.setVisible(false);
            label.setManaged(false);
        } else {
            label.setText(msg);
            label.setVisible(true);
            label.setManaged(true);
        }
    }

    private void setTokenPreviewVisible(boolean visible) {
        tokenPreview.setVisible(visible);
        tokenPreview.setManaged(visible);
    }

    private void setNotifVisible(boolean visible) {
        notifSuccess.setVisible(visible);
        notifSuccess.setManaged(visible);
    }
}
