package com.minisearchengine.core;

import com.minisearchengine.datastructure.InvertedIndex;
import com.minisearchengine.datastructure.SearchHistory;

import java.util.*;

/**
 * Menyediakan fitur autocomplete dan keyword suggestion.
 *
 * Dua sumber data:
 * 1. InvertedIndex  — semua kata yang pernah diindeks dari dokumen
 * 2. SearchHistory  — kata yang pernah dicari pengguna
 *
 * Prioritas hasil:
 *   [1] Cocok dari history (lebih personal, lebih relevan)
 *   [2] Cocok dari index   (coverage lebih luas)
 *   Duplikat dihapus, hasil dari history tidak muncul lagi di bagian index.
 */
public class Autocomplete {

    private final InvertedIndex index;
    private final SearchHistory history;

    // Jumlah maksimal suggestion yang dikembalikan ke UI
    private static final int MAX_SUGGESTIONS = 8;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public Autocomplete(InvertedIndex index, SearchHistory history) {
        this.index   = index;
        this.history = history;
    }

    // -------------------------------------------------------------------------
    // Core
    // -------------------------------------------------------------------------

    /**
     * Ambil suggestion berdasarkan prefix yang diketik pengguna.
     *
     * Alur:
     * 1. Cari di history yang berawalan prefix
     * 2. Cari di InvertedIndex yang berawalan prefix
     * 3. Gabungkan, buang duplikat, batasi MAX_SUGGESTIONS
     *
     * @param prefix teks yang sudah diketik pengguna (boleh lebih dari satu kata)
     * @return list suggestion terurut (history dulu, lalu index)
     */
    public List<String> getSuggestions(String prefix) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return getDefaultSuggestions();
        }

        String trimmed = prefix.trim().toLowerCase();

        // Untuk query multi-kata, autocomplete hanya pada kata terakhir
        // Contoh: "struktur da" → prefix efektif = "da", context = "struktur "
        String effectivePrefix;
        String context;

        int lastSpace = trimmed.lastIndexOf(' ');
        if (lastSpace >= 0) {
            context         = trimmed.substring(0, lastSpace + 1);
            effectivePrefix = trimmed.substring(lastSpace + 1);
        } else {
            context         = "";
            effectivePrefix = trimmed;
        }

        if (effectivePrefix.isEmpty()) {
            return getDefaultSuggestions();
        }

        // Kumpulkan hasil dari dua sumber
        Set<String> seen       = new LinkedHashSet<>();
        List<String> results   = new ArrayList<>();

        // Prioritas 1: dari search history
        List<String> fromHistory = history.getSuggestions(effectivePrefix);
        for (String h : fromHistory) {
            String suggestion = context + h;
            if (seen.add(suggestion)) {
                results.add(suggestion);
            }
            if (results.size() >= MAX_SUGGESTIONS) return results;
        }

        // Prioritas 2: dari InvertedIndex (kata yang ada di dokumen)
        List<String> fromIndex = index.getKeywordsWithPrefix(effectivePrefix);
        for (String kw : fromIndex) {
            String suggestion = context + kw;
            if (seen.add(suggestion)) {
                results.add(suggestion);
            }
            if (results.size() >= MAX_SUGGESTIONS) return results;
        }

        return results;
    }

    /**
     * Suggestion saat input masih kosong — tampilkan history terbaru.
     * Dipanggil saat search bar baru difokus tapi belum ada teks.
     */
    public List<String> getDefaultSuggestions() {
        return history.getRecent(MAX_SUGGESTIONS);
    }

    /**
     * Suggestion untuk ControlsFX AutoCompletionBinding.
     *
     * ControlsFX memanggil ini setiap kali teks berubah.
     * Method ini mengembalikan Collection<String> sesuai interface-nya.
     *
     * Cara pakai di controller:
     *   TextFields.bindAutoCompletion(searchField, request ->
     *       autocomplete.getSuggestionsForControlsFX(request.getUserText())
     *   );
     *
     * @param userText teks yang sedang diketik
     * @return collection suggestion
     */
    public Collection<String> getSuggestionsForControlsFX(String userText) {
        return getSuggestions(userText);
    }

    // -------------------------------------------------------------------------
    // Keyword suggestion (berbeda dari autocomplete)
    // -------------------------------------------------------------------------

    /**
     * Saran keyword terkait berdasarkan kata yang sudah dicari.
     *
     * Logika: cari kata-kata di index yang sering muncul bersama
     * dengan keyword di dokumen yang sama.
     *
     * Contoh: user cari "java" → saran: "hashmap", "arraylist", "stream"
     * (karena kata-kata itu sering muncul di dokumen yang juga mengandung "java")
     *
     * @param keyword  kata yang baru saja dicari
     * @param maxCount jumlah saran yang diinginkan
     * @return list keyword yang berkaitan
     */
    public List<String> getRelatedKeywords(String keyword, int maxCount) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return Collections.emptyList();
        }

        String lower = keyword.trim().toLowerCase();

        // Ambil dokumen yang mengandung keyword ini
        List<com.minisearchengine.model.Document> relatedDocs = index.search(lower);
        if (relatedDocs.isEmpty()) return Collections.emptyList();

        // Kumpulkan semua kata dari dokumen tersebut, hitung frekuensinya
        Map<String, Integer> wordCount = new HashMap<>();
        for (com.minisearchengine.model.Document doc : relatedDocs) {
            for (Map.Entry<String, Integer> entry : doc.getTermFrequency().entrySet()) {
                String term = entry.getKey();
                // Skip keyword itu sendiri dan kata yang sudah ada di history
                if (!term.equals(lower)) {
                    wordCount.merge(term, entry.getValue(), Integer::sum);
                }
            }
        }

        // Sort descending by frekuensi, ambil maxCount teratas
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(wordCount.entrySet());
        sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<String> related = new ArrayList<>();
        for (int i = 0; i < Math.min(maxCount, sorted.size()); i++) {
            related.add(sorted.get(i).getKey());
        }

        return related;
    }

    /**
     * Saran dari history yang mirip dengan query saat ini.
     * Dipakai untuk panel "mungkin maksud kamu..." di UI.
     *
     * @param query  query lengkap pengguna
     * @param maxCount jumlah saran
     * @return list keyword dari history yang relevan
     */
    public List<String> getHistorySuggestions(String query, int maxCount) {
        return history.getSuggestions(query).subList(
                0, Math.min(maxCount, history.getSuggestions(query).size())
        );
    }
}
