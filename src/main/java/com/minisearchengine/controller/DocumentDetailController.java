package com.minisearchengine.controller;

import com.minisearchengine.core.SearchEngine;
import com.minisearchengine.core.TFIDFCalculator;
import com.minisearchengine.model.Document;
import com.minisearchengine.model.SearchResult;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.net.URL;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Controller untuk DocumentDetailView.fxml.
 *
 * Menampilkan:
 * 1. Isi lengkap dokumen
 * 2. Metadata: nama, word count, ID, query context
 * 3. Badge skor TF-IDF dan rank
 * 4. Breakdown relevansi per token (TF, IDF, Score) dengan bar visual
 */
public class DocumentDetailController implements Initializable {

    // -------------------------------------------------------------------------
    // FXML Injections
    // -------------------------------------------------------------------------

    // Header
    @FXML private Button btnBack;
    @FXML private Label  lblDocName;
    @FXML private Label  lblWordCount;
    @FXML private Label  lblDocId;
    @FXML private Label  lblQueryContext;
    @FXML private VBox   scoreBadge;
    @FXML private Label  lblScoreValue;
    @FXML private VBox   rankBadge;
    @FXML private Label  lblRank;

    // Konten dokumen
    @FXML private TextArea txtContent;

    // Breakdown panel
    @FXML private Button btnBreakdown;
    @FXML private VBox   breakdownPlaceholder;
    @FXML private VBox   breakdownContent;
    @FXML private Label  lblTotalScore;
    @FXML private Label  lblRelevanceLabel;
    @FXML private VBox   breakdownRows;

    // -------------------------------------------------------------------------
    // State
    // -------------------------------------------------------------------------

    private SearchEngine   searchEngine;
    private MainController mainController;
    private SearchResult   currentResult;
    private Document       currentDocument;
    private String         currentQuery;

    // -------------------------------------------------------------------------
    // Initializable
    // -------------------------------------------------------------------------

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        // Breakdown panel dimulai tersembunyi
        setBreakdownVisible(false);
    }

    // -------------------------------------------------------------------------
    // Dependency injection
    // -------------------------------------------------------------------------

    public void setSearchEngine(SearchEngine engine) {
        this.searchEngine = engine;
    }

    public void setMainController(MainController mc) {
        this.mainController = mc;
    }

    /**
     * Isi view dengan data dari SearchResult yang dipilih.
     * Dipanggil oleh SearchController setelah baris di-klik.
     *
     * @param result  SearchResult yang dipilih
     * @param query   query yang digunakan saat pencarian
     */
    public void setData(SearchResult result, String query) {
        this.currentResult = result;
        this.currentQuery  = query;
        this.currentDocument = searchEngine.getDocumentById(result.getDocId());

        if (currentDocument == null) return;

        // Isi header
        lblDocName.setText(currentDocument.getName());
        lblWordCount.setText(currentDocument.getTotalWords() + " kata");
        lblDocId.setText("ID: " + currentDocument.getId());
        lblQueryContext.setText("Query: \"" + query + "\"");

        // Score badge
        lblScoreValue.setText(result.getFormattedScore());
        updateScoreBadgeColor(result.getScore());

        // Rank badge
        lblRank.setText("#" + result.getRank());

        // Isi konten
        txtContent.setText(currentDocument.getContent());

        // Scroll ke atas
        txtContent.setScrollTop(0);
    }

    // -------------------------------------------------------------------------
    // Event handlers
    // -------------------------------------------------------------------------

    /** Tombol kembali → balik ke SearchView. */
    @FXML
    private void onBack() {
        if (mainController != null) {
            mainController.showSearchView();
            // Trigger pencarian ulang dengan query yang sama
            if (currentQuery != null && !currentQuery.isEmpty()) {
                mainController.navigateToSearchWithKeyword(currentQuery);
            }
        }
    }

    /**
     * Tombol "Hitung" di panel breakdown diklik.
     * Hitung TF-IDF per token dan tampilkan sebagai baris visual.
     */
    @FXML
    private void onShowBreakdown() {
        if (currentDocument == null || currentQuery == null) return;

        // Ambil breakdown dari SearchEngine
        Map<String, TFIDFCalculator.ScoreBreakdown> breakdown =
                searchEngine.getScoreDetail(currentQuery, currentDocument);

        if (breakdown == null || breakdown.isEmpty()) {
            lblTotalScore.setText("0.0000");
            lblRelevanceLabel.setText("Tidak ada data");
            setBreakdownVisible(true);
            return;
        }

        // Hitung total score
        double total = breakdown.values().stream()
                .mapToDouble(bd -> bd.score)
                .sum();
        double avgScore = total / breakdown.size();

        lblTotalScore.setText(String.format("%.4f", avgScore));
        lblRelevanceLabel.setText(getRelevanceLabel(avgScore));
        styleRelevanceLabel(lblRelevanceLabel, avgScore);

        // Cari skor tertinggi untuk normalisasi bar
        double maxScore = breakdown.values().stream()
                .mapToDouble(bd -> bd.score)
                .max()
                .orElse(1.0);

        // Bangun baris breakdown
        breakdownRows.getChildren().clear();

        for (Map.Entry<String, TFIDFCalculator.ScoreBreakdown> entry : breakdown.entrySet()) {
            TFIDFCalculator.ScoreBreakdown bd = entry.getValue();
            breakdownRows.getChildren().add(buildBreakdownRow(bd, maxScore));
        }

        setBreakdownVisible(true);

        // Ubah tombol jadi "Refresh"
        btnBreakdown.setText("Refresh");
    }

    // -------------------------------------------------------------------------
    // Build UI rows dinamis
    // -------------------------------------------------------------------------

    /**
     * Bangun satu baris breakdown untuk satu token.
     * Layout:
     *   [keyword]
     *   TF: 0.0333  IDF: 1.4055  Score: 0.0468
     *   [████░░░░░░] bar visual
     */
    private VBox buildBreakdownRow(TFIDFCalculator.ScoreBreakdown bd, double maxScore) {
        VBox row = new VBox(6);
        row.getStyleClass().add("breakdown-row");
        row.setPadding(new Insets(10, 12, 10, 12));

        // Baris 1: keyword + score
        HBox topRow = new HBox();
        topRow.setAlignment(Pos.CENTER_LEFT);

        Label termLabel = new Label(bd.term);
        termLabel.getStyleClass().add("bd-term");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label scoreLabel = new Label(String.format("%.4f", bd.score));
        scoreLabel.getStyleClass().add("bd-score");

        topRow.getChildren().addAll(termLabel, spacer, scoreLabel);

        // Baris 2: TF, IDF detail
        HBox detailRow = new HBox(16);
        detailRow.setAlignment(Pos.CENTER_LEFT);

        detailRow.getChildren().addAll(
                buildMetaPill("TF", String.format("%.4f", bd.tf)),
                buildMetaPill("IDF", String.format("%.4f", bd.idf)),
                buildMetaPill("freq", String.valueOf(bd.termFreq)),
                buildMetaPill("df", String.valueOf(bd.docFreq))
        );

        // Baris 3: progress bar visual
        double barRatio = maxScore > 0 ? bd.score / maxScore : 0;
        StackPane barContainer = buildScoreBar(barRatio, bd.score);

        row.getChildren().addAll(topRow, detailRow, barContainer);
        return row;
    }

    /** Pill kecil: label + nilai */
    private HBox buildMetaPill(String key, String value) {
        HBox pill = new HBox(4);
        pill.setAlignment(Pos.CENTER_LEFT);

        Label keyLabel = new Label(key + ":");
        keyLabel.getStyleClass().add("pill-key");

        Label valLabel = new Label(value);
        valLabel.getStyleClass().add("pill-val");

        pill.getChildren().addAll(keyLabel, valLabel);
        return pill;
    }

    /** Bar visual proporsi skor */
    private StackPane buildScoreBar(double ratio, double score) {
        StackPane container = new StackPane();
        container.setAlignment(Pos.CENTER_LEFT);
        container.setPrefHeight(6);

        // Background bar
        Pane bgBar = new Pane();
        bgBar.getStyleClass().add("bar-bg");
        bgBar.setPrefHeight(6);
        bgBar.setMaxWidth(Double.MAX_VALUE);

        // Fill bar — lebar sesuai ratio
        Pane fillBar = new Pane();
        fillBar.getStyleClass().add(ratio >= 0.7 ? "bar-fill-high"
                : ratio >= 0.4 ? "bar-fill-mid"
                : "bar-fill-low");
        fillBar.setPrefHeight(6);

        // Bind lebar fill ke lebar container × ratio
        container.widthProperty().addListener((obs, oldW, newW) ->
                fillBar.setPrefWidth(newW.doubleValue() * ratio)
        );

        container.getChildren().addAll(bgBar, fillBar);
        StackPane.setAlignment(fillBar, Pos.CENTER_LEFT);
        return container;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void setBreakdownVisible(boolean show) {
        breakdownPlaceholder.setVisible(!show);
        breakdownPlaceholder.setManaged(!show);
        breakdownContent.setVisible(show);
        breakdownContent.setManaged(show);
    }

    private String getRelevanceLabel(double score) {
        if (score >= 0.5)  return "Sangat relevan";
        if (score >= 0.2)  return "Relevan";
        if (score >= 0.05) return "Cukup relevan";
        return "Kurang relevan";
    }

    private void styleRelevanceLabel(Label lbl, double score) {
        if (score >= 0.5)       lbl.setStyle("-fx-text-fill: #3ecf8e; -fx-font-weight: bold;");
        else if (score >= 0.2)  lbl.setStyle("-fx-text-fill: #f5a623; -fx-font-weight: bold;");
        else if (score >= 0.05) lbl.setStyle("-fx-text-fill: #9394b0;");
        else                    lbl.setStyle("-fx-text-fill: #5c5e80;");
    }

    private void updateScoreBadgeColor(double score) {
        if (score >= 0.5)       scoreBadge.setStyle("-fx-background-color: rgba(62,207,142,0.15); -fx-border-color: rgba(62,207,142,0.4); -fx-border-radius: 10; -fx-background-radius: 10; -fx-border-width: 1;");
        else if (score >= 0.2)  scoreBadge.setStyle("-fx-background-color: rgba(245,166,35,0.15); -fx-border-color: rgba(245,166,35,0.4); -fx-border-radius: 10; -fx-background-radius: 10; -fx-border-width: 1;");
        else                    scoreBadge.setStyle("-fx-background-color: rgba(79,142,247,0.15); -fx-border-color: rgba(79,142,247,0.4); -fx-border-radius: 10; -fx-background-radius: 10; -fx-border-width: 1;");
    }
}