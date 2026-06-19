package com.minisearchengine.core;

import com.minisearchengine.datastructure.InvertedIndex;
import com.minisearchengine.datastructure.RankingTree;
import com.minisearchengine.datastructure.SearchHistory;
import com.minisearchengine.model.Document;
import com.minisearchengine.model.SearchResult;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Facade utama Mini Search Engine.
 *
 * Controller JavaFX HANYA berinteraksi dengan class ini.
 * SearchEngine menyembunyikan semua kompleksitas internal:
 *   - InvertedIndex (HashMap)
 *   - RankingTree   (TreeMap)
 *   - SearchHistory (LinkedList)
 *   - Tokenizer
 *   - TFIDFCalculator
 *   - Autocomplete
 *
 * Pola Facade memudahkan testing dan pengembangan UI karena
 * controller tidak perlu tahu implementasi data structure apapun.
 *
 *  Controller  →  SearchEngine  →  { semua komponen internal }
 */
public class SearchEngine {

    // -------------------------------------------------------------------------
    // Komponen internal
    // -------------------------------------------------------------------------

    private final InvertedIndex    index;
    private final SearchHistory    history;
    private final Tokenizer        tokenizer;
    private final TFIDFCalculator  calculator;
    private final Autocomplete     autocomplete;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public SearchEngine() {
        this.index        = new InvertedIndex();
        this.history      = new SearchHistory(20);
        this.tokenizer    = new Tokenizer();
        this.calculator   = new TFIDFCalculator(index);
        this.autocomplete = new Autocomplete(index, history);
    }

    // =========================================================================
    // DOKUMEN
    // =========================================================================

    /**
     * Tambah dokumen baru ke search engine.
     *
     * Alur internal:
     * 1. Buat Document dengan ID auto-increment
     * 2. Tokenizer memproses konten → isi termFrequency di Document
     * 3. InvertedIndex mendaftarkan dokumen ke setiap term-nya
     *
     * @param name    nama dokumen (judul)
     * @param content isi teks dokumen
     * @return Document yang berhasil diindeks
     * @throws IllegalArgumentException jika name atau content kosong
     */
    public Document addDocument(String name, String content) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Nama dokumen tidak boleh kosong.");
        }
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Isi dokumen tidak boleh kosong.");
        }

        int      id  = index.generateId();
        Document doc = new Document(id, name.trim(), content.trim());

        // Tokenisasi dan isi termFrequency
        tokenizer.processDocument(doc);

        // Daftarkan ke InvertedIndex
        index.addDocument(doc);

        return doc;
    }

    /**
     * Hapus dokumen dari search engine berdasarkan ID.
     *
     * @param docId ID dokumen yang akan dihapus
     */
    public void removeDocument(int docId) {
        index.removeDocument(docId);
    }

    /**
     * Ambil semua dokumen yang sudah diindeks.
     *
     * @return collection semua dokumen (tidak bisa dimodifikasi)
     */
    public Collection<Document> getAllDocuments() {
        return index.getAllDocuments();
    }

    /**
     * Ambil dokumen berdasarkan ID.
     *
     * @param docId ID dokumen
     * @return Document atau null jika tidak ditemukan
     */
    public Document getDocumentById(int docId) {
        return index.getDocumentById(docId);
    }

    /**
     * Jumlah dokumen yang sudah diindeks.
     */
    public int getDocumentCount() {
        return index.getDocumentCount();
    }

    // =========================================================================
    // PENCARIAN
    // =========================================================================

    /**
     * Cari dokumen berdasarkan query dan kembalikan hasil terranking.
     *
     * Alur internal:
     * 1. Tokenize query
     * 2. TFIDFCalculator scoring + ranking via RankingTree
     * 3. Simpan query ke SearchHistory
     * 4. Kembalikan list SearchResult terurut
     *
     * @param query teks pencarian dari pengguna
     * @return list SearchResult terurut descending by TF-IDF score,
     *         atau list kosong jika tidak ditemukan
     */
    public List<SearchResult> search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return Collections.emptyList();
        }

        String trimmedQuery = query.trim();

        // Tokenisasi query
        List<String> tokens = tokenizer.tokenizeQuery(trimmedQuery);
        if (tokens.isEmpty()) {
            return Collections.emptyList();
        }

        // Scoring dan ranking
        RankingTree rankingTree = calculator.rankDokumen(tokens, trimmedQuery);

        // Simpan ke history (meskipun tidak ada hasil)
        history.add(trimmedQuery);

        if (rankingTree.isEmpty()) {
            return Collections.emptyList();
        }

        return rankingTree.getRankedResults();
    }

    /**
     * Cari dan ambil hanya N hasil teratas.
     * Berguna untuk tampilan awal — pengguna bisa load more belakangan.
     *
     * @param query  teks pencarian
     * @param topN   jumlah hasil maksimal
     * @return list maks topN SearchResult
     */
    public List<SearchResult> searchTopN(String query, int topN) {
        List<SearchResult> all = search(query);
        int limit = Math.min(topN, all.size());
        return all.subList(0, limit);
    }

    /**
     * Ambil breakdown skor untuk satu hasil pencarian.
     * Dipakai fitur "detail relevansi" di UI.
     *
     * @param query    query yang dicari
     * @param document dokumen yang ingin dilihat detailnya
     * @return Map token → ScoreBreakdown
     */
    public Map<String, TFIDFCalculator.ScoreBreakdown> getScoreDetail(
            String query, Document document) {
        List<String> tokens = tokenizer.tokenizeQuery(query);
        return calculator.getScoreBreakdown(tokens, document);
    }

    // =========================================================================
    // AUTOCOMPLETE & SUGGESTION
    // =========================================================================

    /**
     * Autocomplete berdasarkan teks yang sedang diketik.
     * Dipanggil setiap kali teks di search bar berubah.
     *
     * @param prefix teks yang sedang diketik
     * @return list suggestion (history dulu, lalu index)
     */
    public List<String> getAutocompleteSuggestions(String prefix) {
        return autocomplete.getSuggestions(prefix);
    }

    /**
     * Untuk ControlsFX AutoCompletionBinding.
     *
     * Contoh di controller:
     *   TextFields.bindAutoCompletion(searchField,
     *       req -> searchEngine.getSuggestionsForControlsFX(req.getUserText()));
     *
     * @param userText teks yang diketik
     * @return collection suggestion
     */
    public Collection<String> getSuggestionsForControlsFX(String userText) {
        return autocomplete.getSuggestionsForControlsFX(userText);
    }

    /**
     * Keyword terkait berdasarkan kata yang baru dicari.
     * Dipakai untuk panel "coba juga..." di UI.
     *
     * @param keyword  kata yang baru dicari
     * @param maxCount jumlah saran maksimal
     * @return list keyword yang berkaitan
     */
    public List<String> getRelatedKeywords(String keyword, int maxCount) {
        return autocomplete.getRelatedKeywords(keyword, maxCount);
    }

    // =========================================================================
    // HISTORY
    // =========================================================================

    /**
     * Ambil semua search history, terbaru di depan.
     *
     * @return list history
     */
    public List<String> getSearchHistory() {
        return history.getAll();
    }

    /**
     * Ambil N history terbaru.
     *
     * @param n jumlah entri
     * @return list maks n history terbaru
     */
    public List<String> getRecentHistory(int n) {
        return history.getRecent(n);
    }

    /**
     * Hapus seluruh search history.
     */
    public void clearHistory() {
        history.clear();
    }

    /**
     * Hapus satu entri dari history.
     *
     * @param keyword entri yang dihapus
     */
    public void removeFromHistory(String keyword) {
        history.remove(keyword);
    }

    // =========================================================================
    // STATS & INFO
    // =========================================================================

    /**
     * Ringkasan statistik search engine.
     * Bisa ditampilkan di status bar atau info panel.
     *
     * @return string ringkasan
     */
    public String getStats() {
        return String.format(
                "Dokumen: %d | Keyword terindeks: %d | History: %d",
                index.getDocumentCount(),
                index.getKeywordCount(),
                history.size()
        );
    }

    /**
     * Jumlah unique keyword yang terindeks.
     */
    public int getKeywordCount() {
        return index.getKeywordCount();
    }

    /**
     * Reset seluruh search engine — hapus semua dokumen dan history.
     * Untuk fitur "mulai ulang" di UI.
     */
    public void reset() {
        index.clear();
        history.clear();
    }

    // =========================================================================
    // SAMPLE DATA — untuk demo / testing awal
    // =========================================================================

    /**
     * Muat beberapa dokumen contoh agar aplikasi tidak kosong saat pertama dibuka.
     * Hapus atau nonaktifkan method ini setelah selesai testing.
     */
    public void loadSampleData() {
        addDocument(
                "Pengantar Struktur Data",
                "Struktur data adalah cara mengorganisasi dan menyimpan data dalam " +
                        "komputer agar dapat diakses dan dimodifikasi secara efisien. " +
                        "Contoh struktur data antara lain array, linked list, stack, queue, " +
                        "tree, graph, dan hash table."
        );

        addDocument(
                "HashMap di Java",
                "HashMap adalah implementasi Map di Java yang menggunakan hash table. " +
                        "HashMap menyimpan pasangan key-value dan memungkinkan akses O(1). " +
                        "HashMap tidak menjamin urutan elemen. Cocok untuk pencarian cepat " +
                        "berdasarkan key seperti pada inverted index search engine."
        );

        addDocument(
                "TreeMap dan Sorting",
                "TreeMap adalah implementasi Map di Java berbasis Red-Black Tree. " +
                        "Berbeda dengan HashMap, TreeMap menjaga elemen selalu terurut " +
                        "berdasarkan key. Operasi get, put, remove berjalan dalam O(log n). " +
                        "TreeMap cocok digunakan untuk ranking dan sorting hasil pencarian."
        );

        addDocument(
                "Algoritma TF-IDF",
                "TF-IDF adalah algoritma pembobotan kata dalam information retrieval. " +
                        "TF atau Term Frequency mengukur seberapa sering kata muncul dalam dokumen. " +
                        "IDF atau Inverse Document Frequency mengukur kelangkaan kata di seluruh koleksi. " +
                        "Skor TF-IDF tinggi berarti kata tersebut penting di dokumen itu tapi jarang di dokumen lain."
        );

        addDocument(
                "JavaFX untuk Aplikasi Desktop",
                "JavaFX adalah platform untuk membuat aplikasi desktop modern di Java. " +
                        "JavaFX mendukung FXML untuk pemisahan layout dan logic, CSS untuk styling, " +
                        "dan property binding untuk update UI otomatis. " +
                        "ControlsFX menyediakan komponen tambahan seperti AutoComplete dan Notification."
        );
    }
}