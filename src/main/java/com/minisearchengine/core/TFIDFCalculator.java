package com.minisearchengine.core;


import com.minisearchengine.datastructure.InvertedIndex;
import com.minisearchengine.datastructure.RankingTree;
import com.minisearchengine.model.Document;
import com.minisearchengine.model.SearchResult;

import java.util.*;

/**
 * Menghitung skor TF-IDF untuk menentukan relevansi dokumen terhadap query.
 *
 * ============================================================
 * KONSEP TF-IDF
 * ============================================================
 *
 * TF (Term Frequency)
 *   Seberapa sering kata muncul dalam satu dokumen.
 *   TF(t, d) = jumlah kemunculan t di d / total kata di d
 *   Contoh: "java" muncul 3x dari 30 kata → TF = 0.10
 *
 * IDF (Inverse Document Frequency)
 *   Seberapa "langka" kata tersebut di seluruh koleksi dokumen.
 *   Kata yang muncul di banyak dokumen (seperti "program") kurang informatif.
 *   Kata yang jarang muncul (seperti "dijkstra") lebih informatif.
 *   IDF(t) = log( (N + 1) / (df + 1) ) + 1   ← smoothing agar tidak nol
 *   N  = total dokumen, df = jumlah dokumen yang mengandung t
 *
 * TF-IDF Score
 *   Score(t, d) = TF(t, d) × IDF(t)
 *   Untuk query multi-kata: jumlahkan score tiap kata → skor akhir dokumen
 *
 * ============================================================
 */
public class TFIDFCalculator {

    private final InvertedIndex index;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public TFIDFCalculator(InvertedIndex index) {
        this.index = index;
    }

    // -------------------------------------------------------------------------
    // Perhitungan dasar
    // -------------------------------------------------------------------------

    /**
     * Hitung TF (Term Frequency) satu kata di satu dokumen.
     *
     * TF = frekuensi kata / total kata dalam dokumen
     *
     * @param term     kata yang dicari
     * @param document dokumen yang dievaluasi
     * @return nilai TF antara 0.0 - 1.0
     */
    public double hitungTF(String term, Document document) {
        return document.getTF(term.toLowerCase());
    }

    /**
     * Hitung IDF (Inverse Document Frequency) satu kata di seluruh koleksi.
     *
     * Rumus dengan smoothing:
     *   IDF = log( (N + 1) / (df + 1) ) + 1
     *
     * Smoothing "+1" mencegah pembagian nol dan mencegah IDF bernilai negatif
     * ketika sebuah kata muncul di semua dokumen.
     *
     * @param term kata yang dievaluasi
     * @return nilai IDF (makin tinggi = kata makin langka = makin informatif)
     */
    public double hitungIDF(String term) {
        int N  = index.getDocumentCount();
        int df = index.getDocumentFrequency(term.toLowerCase());

        if (N == 0) return 0.0;

        // Smoothed IDF — aman untuk df=0 maupun df=N
        return Math.log((double)(N + 1) / (df + 1)) + 1.0;
    }

    /**
     * Hitung TF-IDF score satu kata di satu dokumen.
     *
     * Score = TF × IDF
     *
     * @param term     kata yang dicari
     * @param document dokumen yang dievaluasi
     * @return skor TF-IDF
     */
    public double hitungScore(String term, Document document) {
        double tf  = hitungTF(term, document);
        double idf = hitungIDF(term);
        return tf * idf;
    }

    // -------------------------------------------------------------------------
    // Scoring untuk query multi-kata
    // -------------------------------------------------------------------------

    /**
     * Hitung skor total sebuah dokumen terhadap query multi-kata.
     *
     * Untuk setiap token query, hitung TF-IDF lalu jumlahkan.
     * Dokumen yang mengandung lebih banyak kata query dengan frekuensi
     * tinggi akan mendapat skor lebih tinggi.
     *
     * @param queryTokens list token query (sudah di-tokenize)
     * @param document    dokumen yang dievaluasi
     * @return skor total dokumen terhadap query
     */
    public double hitungScoreMultiKata(List<String> queryTokens, Document document) {
        if (queryTokens == null || queryTokens.isEmpty()) return 0.0;

        double totalScore = 0.0;
        for (String token : queryTokens) {
            totalScore += hitungScore(token, document);
        }

        // Normalisasi: bagi jumlah token agar query panjang tidak
        // otomatis menang hanya karena lebih banyak kata
        return totalScore / queryTokens.size();
    }

    // -------------------------------------------------------------------------
    // Ranking lengkap — method utama yang dipanggil SearchEngine
    // -------------------------------------------------------------------------

    /**
     * Proses pencarian lengkap: scoring semua kandidat dokumen lalu ranking.
     *
     * Alur:
     * 1. Ambil kandidat dokumen dari InvertedIndex (OR search)
     * 2. Hitung skor TF-IDF tiap dokumen terhadap query
     * 3. Masukkan ke RankingTree (otomatis terurut descending)
     * 4. Kembalikan hasil terurut dengan nomor rank
     *
     * @param queryTokens token query yang sudah diproses Tokenizer
     * @param keyword     query asli (untuk snippet kontekstual)
     * @return RankingTree berisi hasil terurut
     */
    public RankingTree rankDokumen(List<String> queryTokens, String keyword) {
        RankingTree rankingTree = new RankingTree();

        if (queryTokens == null || queryTokens.isEmpty()) {
            return rankingTree;
        }

        // Ambil semua dokumen kandidat (minimal mengandung satu token query)
        List<Document> kandidat = index.searchAny(queryTokens);

        if (kandidat.isEmpty()) {
            return rankingTree;
        }

        // Hitung skor tiap kandidat dan masukkan ke RankingTree
        List<SearchResult> results = new ArrayList<>();
        for (Document doc : kandidat) {
            double score = hitungScoreMultiKata(queryTokens, doc);

            // Hanya masukkan dokumen dengan skor > 0
            if (score > 0.0) {
                // Rank 0 sementara — akan diisi RankingTree.rebuildCache()
                SearchResult result = new SearchResult(0, doc, score, keyword);
                results.add(result);
            }
        }

        // Insert semua ke RankingTree sekaligus
        rankingTree.insertAll(results);

        return rankingTree;
    }

    // -------------------------------------------------------------------------
    // Analisis detail — untuk debug / tampilan info di UI
    // -------------------------------------------------------------------------

    /**
     * Breakdown skor per-kata untuk satu dokumen.
     * Berguna untuk fitur "mengapa dokumen ini muncul?" di UI.
     *
     * Contoh output:
     *   "java"     → TF=0.10, IDF=1.405, Score=0.140
     *   "hashmap"  → TF=0.03, IDF=2.099, Score=0.063
     *
     * @param queryTokens token query
     * @param document    dokumen yang dianalisis
     * @return Map token → breakdown score-nya
     */
    public Map<String, ScoreBreakdown> getScoreBreakdown(
            List<String> queryTokens, Document document) {

        Map<String, ScoreBreakdown> breakdown = new LinkedHashMap<>();

        for (String token : queryTokens) {
            double tf    = hitungTF(token, document);
            double idf   = hitungIDF(token);
            double score = tf * idf;
            int    freq  = document.getTermCount(token);
            int    df    = index.getDocumentFrequency(token);

            breakdown.put(token, new ScoreBreakdown(token, tf, idf, score, freq, df));
        }

        return breakdown;
    }

    /**
     * Hitung skor semua dokumen dalam koleksi terhadap satu kata.
     * Berguna untuk visualisasi distribusi skor.
     *
     * @param term kata yang dievaluasi
     * @return Map docName → score, terurut descending
     */
    public Map<String, Double> skorSemuaDokumen(String term) {
        Map<String, Double> scores = new LinkedHashMap<>();

        List<Document> docs = new ArrayList<>(index.getAllDocuments());

        // Sort descending by score
        docs.sort((a, b) -> Double.compare(
                hitungScore(term, b),
                hitungScore(term, a)
        ));

        for (Document doc : docs) {
            double score = hitungScore(term, doc);
            if (score > 0) {
                scores.put(doc.getName(), score);
            }
        }

        return scores;
    }

    // -------------------------------------------------------------------------
    // Inner class: ScoreBreakdown
    // -------------------------------------------------------------------------

    /**
     * Menyimpan detail perhitungan TF-IDF untuk satu kata di satu dokumen.
     * Dipakai untuk tampilan debug / "explain score" di UI.
     */
    public static class ScoreBreakdown {
        public final String term;
        public final double tf;
        public final double idf;
        public final double score;
        public final int    termFreq;     // berapa kali muncul di dokumen ini
        public final int    docFreq;      // di berapa dokumen kata ini muncul

        public ScoreBreakdown(String term, double tf, double idf,
                              double score, int termFreq, int docFreq) {
            this.term      = term;
            this.tf        = tf;
            this.idf       = idf;
            this.score     = score;
            this.termFreq  = termFreq;
            this.docFreq   = docFreq;
        }

        @Override
        public String toString() {
            return String.format(
                    "%-15s | TF=%.4f | IDF=%.4f | Score=%.4f | freq=%d | df=%d",
                    term, tf, idf, score, termFreq, docFreq
            );
        }
    }
}
