package com.minisearchengine.datastructure;

import com.minisearchengine.model.SearchResult;

import java.util.*;

/**
 * Menyimpan dan mengurutkan hasil pencarian berdasarkan skor TF-IDF.
 *
 * Menggunakan TreeMap<Double, List<SearchResult>> dengan Comparator descending
 * sehingga dokumen paling relevan (skor tertinggi) selalu berada di urutan pertama.
 *
 * Kenapa List<SearchResult> sebagai value, bukan SearchResult langsung?
 * Karena dua dokumen bisa saja memiliki skor yang persis sama.
 * Kalau pakai TreeMap<Double, SearchResult>, salah satu akan tertimpa.
 */
public class RankingTree {

    // Comparator.reverseOrder() → TreeMap otomatis sort descending by key (score)
    private final TreeMap<Double, List<SearchResult>> tree;

    // Cache hasil akhir yang sudah di-flatten dan diberi nomor rank
    private List<SearchResult> rankedResults;

    // Apakah cache masih valid atau perlu di-rebuild
    private boolean isDirty;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public RankingTree() {
        this.tree          = new TreeMap<>(Comparator.reverseOrder());
        this.rankedResults = new ArrayList<>();
        this.isDirty       = false;
    }

    // -------------------------------------------------------------------------
    // Core operations
    // -------------------------------------------------------------------------

    /**
     * Masukkan satu hasil pencarian ke dalam tree.
     *
     * TreeMap otomatis menempatkannya di posisi yang benar berdasarkan score.
     * Kompleksitas: O(log n)
     *
     * @param result hasil pencarian dengan score TF-IDF yang sudah dihitung
     */
    public void insert(SearchResult result) {
        tree.computeIfAbsent(result.getScore(), k -> new ArrayList<>())
                .add(result);
        isDirty = true;
    }

    /**
     * Masukkan banyak hasil sekaligus.
     * Lebih efisien daripada insert satu per satu dari luar.
     *
     * @param results list hasil dari TFIDFCalculator
     */
    public void insertAll(List<SearchResult> results) {
        for (SearchResult r : results) {
            tree.computeIfAbsent(r.getScore(), k -> new ArrayList<>())
                    .add(r);
        }
        isDirty = true;
    }

    /**
     * Ambil semua hasil sudah terurut descending by score, dengan nomor rank.
     *
     * Rank 1 = skor tertinggi = paling relevan.
     * Hasil di-cache — rebuild hanya jika ada perubahan sejak terakhir diambil.
     *
     * @return list SearchResult terurut, rank sudah diisi
     */
    public List<SearchResult> getRankedResults() {
        if (isDirty) rebuildCache();
        return Collections.unmodifiableList(rankedResults);
    }

    /**
     * Ambil N hasil teratas saja.
     * Berguna untuk tampilan awal sebelum pengguna scroll.
     *
     * @param topN jumlah hasil yang diinginkan
     * @return list maks topN hasil teratas
     */
    public List<SearchResult> getTopN(int topN) {
        if (isDirty) rebuildCache();
        int limit = Math.min(topN, rankedResults.size());
        return Collections.unmodifiableList(rankedResults.subList(0, limit));
    }

    /**
     * Ambil hasil terbaik (rank 1).
     *
     * @return SearchResult dengan skor tertinggi, atau null jika kosong
     */
    public SearchResult getBestResult() {
        if (tree.isEmpty()) return null;
        List<SearchResult> top = tree.firstEntry().getValue();
        return top.isEmpty() ? null : top.get(0);
    }

    // -------------------------------------------------------------------------
    // Filter & threshold
    // -------------------------------------------------------------------------

    /**
     * Ambil hasil di atas threshold skor tertentu.
     * Berguna untuk memfilter hasil yang kurang relevan.
     *
     * @param minScore skor minimum (0.0 - 1.0)
     * @return hasil yang scorenya >= minScore, terurut descending
     */
    public List<SearchResult> getResultsAboveThreshold(double minScore) {
        if (isDirty) rebuildCache();

        List<SearchResult> filtered = new ArrayList<>();
        for (SearchResult r : rankedResults) {
            if (r.getScore() >= minScore) filtered.add(r);
            else break; // Sudah sorted descending, sisanya pasti di bawah threshold
        }
        return filtered;
    }

    /**
     * Skor rata-rata seluruh hasil.
     * Bisa dipakai untuk menentukan threshold dinamis.
     */
    public double getAverageScore() {
        if (rankedResults.isEmpty()) {
            if (isDirty) rebuildCache();
        }
        if (rankedResults.isEmpty()) return 0.0;

        double sum = 0;
        for (SearchResult r : rankedResults) sum += r.getScore();
        return sum / rankedResults.size();
    }

    // -------------------------------------------------------------------------
    // Info & stats
    // -------------------------------------------------------------------------

    /** Jumlah total hasil yang tersimpan di tree. */
    public int size() {
        int total = 0;
        for (List<SearchResult> list : tree.values()) total += list.size();
        return total;
    }

    /** Cek apakah tree kosong (tidak ada hasil pencarian). */
    public boolean isEmpty() {
        return tree.isEmpty();
    }

    /** Skor tertinggi yang ada di tree. */
    public double getMaxScore() {
        return tree.isEmpty() ? 0.0 : tree.firstKey();
    }

    /** Skor terendah yang ada di tree. */
    public double getMinScore() {
        return tree.isEmpty() ? 0.0 : tree.lastKey();
    }

    /**
     * Reset tree untuk pencarian baru.
     * Dipanggil oleh SearchEngine sebelum setiap pencarian.
     */
    public void clear() {
        tree.clear();
        rankedResults.clear();
        isDirty = false;
    }

    // -------------------------------------------------------------------------
    // Internal
    // -------------------------------------------------------------------------

    /**
     * Flatten TreeMap menjadi List dan beri nomor rank.
     *
     * TreeMap sudah terurut descending by key (score),
     * jadi kita tinggal iterasi dan assign rank 1, 2, 3, ...
     */
    private void rebuildCache() {
        rankedResults.clear();
        int rank = 1;

        // tree.values() sudah terurut descending karena Comparator.reverseOrder()
        for (List<SearchResult> sameScoreGroup : tree.values()) {
            for (SearchResult result : sameScoreGroup) {
                result.setRank(rank);
                rankedResults.add(result);
                rank++;
            }
        }

        isDirty = false;
    }

    @Override
    public String toString() {
        return String.format("RankingTree{results=%d, maxScore=%.4f, minScore=%.4f}",
                size(), getMaxScore(), getMinScore());
    }
}
