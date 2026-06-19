package com.minisearchengine.datastructure;

import com.minisearchengine.model.Document;

import java.util.*;

/**
 * Inverted Index menggunakan HashMap.
 *
 * Struktur:
 *   HashMap<String, List<Document>>
 *   keyword  ->  [Doc1, Doc3, Doc7, ...]
 *
 * Kenapa "inverted"? Karena kebalikan dari index biasa (doc -> kata).
 * Di sini kita index dari kata -> dokumen mana yang mengandung kata itu.
 * Inilah yang membuat pencarian jadi O(1) alih-alih O(n*m).
 */
public class InvertedIndex {

    // Struktur data inti: keyword -> list dokumen yang mengandung keyword tsb
    private final HashMap<String, List<Document>> index;

    // Menyimpan semua dokumen berdasarkan ID (untuk lookup cepat)
    private final HashMap<Integer, Document> documentMap;

    // Counter untuk auto-increment ID dokumen
    private int nextDocId;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public InvertedIndex() {
        this.index       = new HashMap<>();
        this.documentMap = new HashMap<>();
        this.nextDocId   = 1;
    }

    // -------------------------------------------------------------------------
    // Core operations
    // -------------------------------------------------------------------------

    /**
     * Tambahkan dokumen ke index.
     *
     * Proses:
     * 1. Simpan dokumen di documentMap
     * 2. Untuk setiap term di dokumen, daftarkan dokumen ke index[term]
     *
     * Kompleksitas: O(t) — t = jumlah unique term di dokumen
     *
     * @param document dokumen yang sudah diproses oleh Tokenizer
     *                 (termFrequency-nya sudah terisi)
     */
    public void addDocument(Document document) {
        // Assign ID jika belum ada
        if (!documentMap.containsKey(document.getId())) {
            documentMap.put(document.getId(), document);
        }

        // Daftarkan dokumen ke setiap term yang dikandungnya
        for (String term : document.getTermFrequency().keySet()) {
            // computeIfAbsent: buat ArrayList baru kalau term belum ada di index
            index.computeIfAbsent(term, k -> new ArrayList<>())
                    .add(document);
        }
    }

    /**
     * Cari semua dokumen yang mengandung keyword.
     *
     * Kompleksitas: O(1) — HashMap lookup
     *
     * @param keyword kata yang dicari (sudah lowercase)
     * @return list dokumen, atau list kosong jika tidak ditemukan
     */
    public List<Document> search(String keyword) {
        return index.getOrDefault(keyword.toLowerCase(), Collections.emptyList());
    }

    /**
     * Cari dokumen yang mengandung SEMUA keyword (AND search).
     * Berguna untuk pencarian multi-kata.
     *
     * Strategi: mulai dari keyword dengan hasil paling sedikit,
     * lalu intersect satu per satu (pruning awal).
     *
     * @param keywords list kata yang semuanya harus ada
     * @return dokumen yang mengandung semua keyword
     */
    public List<Document> searchAll(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) return Collections.emptyList();

        // Ambil hasil tiap keyword, sort ascending by size (pruning)
        List<List<Document>> results = new ArrayList<>();
        for (String kw : keywords) {
            List<Document> docs = search(kw);
            if (docs.isEmpty()) return Collections.emptyList(); // AND: salah satu kosong = kosong semua
            results.add(docs);
        }
        results.sort(Comparator.comparingInt(List::size));

        // Intersect: mulai dari list terkecil
        Set<Integer> commonIds = new HashSet<>();
        for (Document d : results.get(0)) commonIds.add(d.getId());

        for (int i = 1; i < results.size(); i++) {
            Set<Integer> currentIds = new HashSet<>();
            for (Document d : results.get(i)) currentIds.add(d.getId());
            commonIds.retainAll(currentIds);
            if (commonIds.isEmpty()) return Collections.emptyList();
        }

        // Kembalikan Document object dari ID yang tersisa
        List<Document> finalResult = new ArrayList<>();
        for (int id : commonIds) {
            Document doc = documentMap.get(id);
            if (doc != null) finalResult.add(doc);
        }
        return finalResult;
    }

    /**
     * Cari dokumen yang mengandung SALAH SATU keyword (OR search).
     * Berguna untuk skor TF-IDF multi-kata.
     *
     * @param keywords list kata (minimal satu harus ada)
     * @return gabungan dokumen dari semua keyword (tanpa duplikat)
     */
    public List<Document> searchAny(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) return Collections.emptyList();

        Map<Integer, Document> combined = new LinkedHashMap<>();
        for (String kw : keywords) {
            for (Document doc : search(kw)) {
                combined.putIfAbsent(doc.getId(), doc);
            }
        }
        return new ArrayList<>(combined.values());
    }

    // -------------------------------------------------------------------------
    // Autocomplete support
    // -------------------------------------------------------------------------

    /**
     * Ambil semua keyword yang diawali prefix tertentu.
     * Dipakai oleh Autocomplete.java.
     *
     * Kompleksitas: O(k) — k = total unique keyword di index
     *
     * @param prefix awalan yang diketik pengguna
     * @return list keyword yang cocok, terurut alfabet
     */
    public List<String> getKeywordsWithPrefix(String prefix) {
        String lowerPrefix = prefix.toLowerCase();
        List<String> matches = new ArrayList<>();

        for (String key : index.keySet()) {
            if (key.startsWith(lowerPrefix)) {
                matches.add(key);
            }
        }

        Collections.sort(matches);
        return matches;
    }

    /**
     * Ambil semua keyword yang ada di index.
     * Dipakai untuk inisialisasi autocomplete saat app pertama kali jalan.
     *
     * @return set semua keyword (tidak terurut)
     */
    public Set<String> getAllKeywords() {
        return Collections.unmodifiableSet(index.keySet());
    }

    // -------------------------------------------------------------------------
    // Document management
    // -------------------------------------------------------------------------

    /**
     * Hapus dokumen dari index.
     * Berguna jika pengguna ingin menghapus dokumen yang sudah diinput.
     *
     * @param docId ID dokumen yang dihapus
     */
    public void removeDocument(int docId) {
        Document doc = documentMap.remove(docId);
        if (doc == null) return;

        // Hapus dokumen dari setiap entry index yang mereferensikannya
        for (String term : doc.getTermFrequency().keySet()) {
            List<Document> docs = index.get(term);
            if (docs != null) {
                docs.removeIf(d -> d.getId() == docId);
                // Bersihkan entry yang sudah kosong
                if (docs.isEmpty()) index.remove(term);
            }
        }
    }

    /** Ambil dokumen berdasarkan ID. */
    public Document getDocumentById(int id) {
        return documentMap.get(id);
    }

    /** Semua dokumen yang ada di index. */
    public Collection<Document> getAllDocuments() {
        return Collections.unmodifiableCollection(documentMap.values());
    }

    /** Generate ID unik untuk dokumen baru. */
    public int generateId() {
        return nextDocId++;
    }

    // -------------------------------------------------------------------------
    // Info & stats
    // -------------------------------------------------------------------------

    /** Jumlah dokumen yang terindex. */
    public int getDocumentCount() {
        return documentMap.size();
    }

    /** Jumlah unique keyword di seluruh index. */
    public int getKeywordCount() {
        return index.size();
    }

    /** Cek apakah keyword ada di index. */
    public boolean containsKeyword(String keyword) {
        return index.containsKey(keyword.toLowerCase());
    }

    /** Berapa banyak dokumen yang mengandung keyword ini (document frequency). */
    public int getDocumentFrequency(String keyword) {
        List<Document> docs = index.get(keyword.toLowerCase());
        return docs == null ? 0 : docs.size();
    }

    /** Reset seluruh index (untuk fitur "clear all"). */
    public void clear() {
        index.clear();
        documentMap.clear();
        nextDocId = 1;
    }

    @Override
    public String toString() {
        return String.format("InvertedIndex{docs=%d, keywords=%d}",
                getDocumentCount(), getKeywordCount());
    }
}
