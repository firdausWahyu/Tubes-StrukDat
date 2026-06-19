package com.minisearchengine.model;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;

import java.util.HashMap;
import java.util.Map;

/**
 * Merepresentasikan satu dokumen dalam search engine.
 *
 * Menggunakan JavaFX Property agar bisa di-bind langsung ke TableView/ListView
 * tanpa perlu update manual.
 */
public class Document {

    private final SimpleIntegerProperty id;
    private final SimpleStringProperty name;
    private final SimpleStringProperty content;

    // Menyimpan frekuensi tiap kata di dokumen ini
    // Key: kata, Value: jumlah kemunculan
    private final Map<String, Integer> termFrequency;

    // Total jumlah kata setelah tokenisasi (untuk hitung TF)
    private int totalWords;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public Document(int id, String name, String content) {
        this.id            = new SimpleIntegerProperty(id);
        this.name          = new SimpleStringProperty(name);
        this.content       = new SimpleStringProperty(content);
        this.termFrequency = new HashMap<>();
        this.totalWords    = 0;
    }

    // -------------------------------------------------------------------------
    // JavaFX Property accessors (dibutuhkan oleh TableView)
    // -------------------------------------------------------------------------

    public SimpleIntegerProperty idProperty()      { return id; }
    public SimpleStringProperty  nameProperty()    { return name; }
    public SimpleStringProperty  contentProperty() { return content; }

    // -------------------------------------------------------------------------
    // Getter / Setter biasa
    // -------------------------------------------------------------------------

    public int    getId()      { return id.get(); }
    public String getName()    { return name.get(); }
    public String getContent() { return content.get(); }

    public void setName(String name)       { this.name.set(name); }
    public void setContent(String content) { this.content.set(content); }

    // -------------------------------------------------------------------------
    // Term Frequency helpers (diisi oleh Tokenizer)
    // -------------------------------------------------------------------------

    /**
     * Tambah atau update frekuensi sebuah kata.
     * Dipanggil oleh Tokenizer saat memproses dokumen ini.
     */
    public void addTerm(String term) {
        termFrequency.merge(term, 1, Integer::sum);
        totalWords++;
    }

    /**
     * Hitung TF (Term Frequency) untuk satu kata.
     * TF = jumlah kemunculan kata / total kata dalam dokumen
     *
     * @param term kata yang dicari
     * @return nilai TF antara 0.0 - 1.0
     */
    public double getTF(String term) {
        if (totalWords == 0) return 0.0;
        return (double) termFrequency.getOrDefault(term, 0) / totalWords;
    }

    /** Cek apakah kata ini ada di dokumen. */
    public boolean containsTerm(String term) {
        return termFrequency.containsKey(term);
    }

    /** Frekuensi mentah (berapa kali muncul). */
    public int getTermCount(String term) {
        return termFrequency.getOrDefault(term, 0);
    }

    public Map<String, Integer> getTermFrequency() { return termFrequency; }
    public int getTotalWords()                      { return totalWords; }

    /** Reset data TF — dipakai jika konten dokumen diupdate. */
    public void clearTerms() {
        termFrequency.clear();
        totalWords = 0;
    }

    // -------------------------------------------------------------------------
    // Utility
    // -------------------------------------------------------------------------

    /** Snippet isi dokumen untuk ditampilkan di hasil pencarian (maks 100 karakter). */
    public String getSnippet() {
        String c = getContent();
        if (c == null || c.isEmpty()) return "";
        return c.length() > 100 ? c.substring(0, 100) + "..." : c;
    }

    /**
     * Snippet yang menyoroti posisi keyword.
     * Mengembalikan teks di sekitar kata kunci (±50 karakter).
     *
     * @param keyword kata yang dicari
     * @return snippet kontekstual
     */
    public String getContextSnippet(String keyword) {
        String c = getContent().toLowerCase();
        String k = keyword.toLowerCase();
        int idx   = c.indexOf(k);

        if (idx == -1) return getSnippet();

        int start = Math.max(0, idx - 50);
        int end   = Math.min(getContent().length(), idx + keyword.length() + 50);

        String snippet = getContent().substring(start, end);
        if (start > 0)                     snippet = "..." + snippet;
        if (end < getContent().length())   snippet = snippet + "...";

        return snippet;
    }

    @Override
    public String toString() {
        return "Document{id=" + getId() + ", name='" + getName() + "', words=" + totalWords + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Document)) return false;
        return getId() == ((Document) o).getId();
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(getId());
    }
}
