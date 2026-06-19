package com.minisearchengine.model;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;

/**
 * Merepresentasikan satu baris hasil pencarian.
 *
 * Class ini dibuat terpisah dari Document agar:
 * 1. TableView bisa di-bind langsung ke property-nya
 * 2. Score TF-IDF tidak mencemari model Document
 * 3. Snippet bisa disesuaikan per keyword yang dicari
 */
public class SearchResult implements Comparable<SearchResult> {

    private final SimpleIntegerProperty rank;
    private final SimpleStringProperty  docName;
    private final SimpleDoubleProperty  score;
    private final SimpleStringProperty  snippet;
    private final SimpleIntegerProperty docId;

    // Referensi ke dokumen asli (untuk buka detail jika diperlukan)
    private final Document sourceDocument;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public SearchResult(int rank, Document doc, double score, String keyword) {
        this.rank           = new SimpleIntegerProperty(rank);
        this.docId          = new SimpleIntegerProperty(doc.getId());
        this.docName        = new SimpleStringProperty(doc.getName());
        this.score          = new SimpleDoubleProperty(score);
        this.snippet        = new SimpleStringProperty(doc.getContextSnippet(keyword));
        this.sourceDocument = doc;
    }

    // -------------------------------------------------------------------------
    // JavaFX Property accessors (WAJIB ada untuk TableView column binding)
    //
    // Di FXML / Controller nanti:
    //   colRank.setCellValueFactory(c -> c.getValue().rankProperty().asObject());
    //   colName.setCellValueFactory(c -> c.getValue().docNameProperty());
    //   colScore.setCellValueFactory(c -> c.getValue().scoreProperty().asObject());
    // -------------------------------------------------------------------------

    public SimpleIntegerProperty rankProperty()    { return rank; }
    public SimpleStringProperty  docNameProperty() { return docName; }
    public SimpleDoubleProperty  scoreProperty()   { return score; }
    public SimpleStringProperty  snippetProperty() { return snippet; }
    public SimpleIntegerProperty docIdProperty()   { return docId; }

    // -------------------------------------------------------------------------
    // Getter biasa
    // -------------------------------------------------------------------------

    public int    getRank()    { return rank.get(); }
    public int    getDocId()   { return docId.get(); }
    public String getDocName() { return docName.get(); }
    public double getScore()   { return score.get(); }
    public String getSnippet() { return snippet.get(); }

    public Document getSourceDocument() { return sourceDocument; }

    // -------------------------------------------------------------------------
    // Setter
    // -------------------------------------------------------------------------

    public void setRank(int rank)       { this.rank.set(rank); }
    public void setScore(double score)  { this.score.set(score); }
    public void setSnippet(String text) { this.snippet.set(text); }

    // -------------------------------------------------------------------------
    // Score formatting — untuk tampilan di UI
    // -------------------------------------------------------------------------

    /**
     * Score dalam format string 4 desimal, contoh: "0.3542"
     * Bisa langsung dipakai di label atau kolom tabel.
     */
    public String getFormattedScore() {
        return String.format("%.4f", getScore());
    }

    /**
     * Label relevansi berdasarkan rentang score.
     * Memudahkan pengguna memahami hasil tanpa harus tahu soal TF-IDF.
     */
    public String getRelevanceLabel() {
        double s = getScore();
        if (s >= 0.5)  return "Sangat relevan";
        if (s >= 0.2)  return "Relevan";
        if (s >= 0.05) return "Cukup relevan";
        return "Kurang relevan";
    }

    // -------------------------------------------------------------------------
    // Comparable — untuk sorting manual jika tidak pakai TreeMap
    // -------------------------------------------------------------------------

    /**
     * Descending: score lebih tinggi = urutan lebih awal.
     */
    @Override
    public int compareTo(SearchResult other) {
        return Double.compare(other.getScore(), this.getScore());
    }

    @Override
    public String toString() {
        return String.format("SearchResult{rank=%d, doc='%s', score=%.4f}",
                getRank(), getDocName(), getScore());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SearchResult)) return false;
        SearchResult other = (SearchResult) o;
        return getDocId() == other.getDocId();
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(getDocId());
    }
}
