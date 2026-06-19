package com.minisearchengine.datastructure;

import java.util.*;

/**
 * Menyimpan riwayat pencarian menggunakan LinkedList.
 *
 * Kenapa LinkedList?
 * - addFirst() dan removeLast() keduanya O(1) — cocok untuk struktur "antrian terbatas"
 * - Urutan insertion terjaga (tidak perlu sort ulang)
 * - Mudah iterasi dari yang paling baru ke yang paling lama
 *
 * Fitur:
 * - Menyimpan maksimal N entri (default 20)
 * - Entry terbaru selalu di posisi pertama
 * - Tidak menyimpan duplikat — jika keyword sudah ada, pindahkan ke depan
 * - Mendukung keyword suggestion berdasarkan prefix
 */
public class SearchHistory {

    private final LinkedList<String> history;
    private final int maxSize;

    // Default maksimal entri yang disimpan
    private static final int DEFAULT_MAX_SIZE = 20;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------

    public SearchHistory() {
        this(DEFAULT_MAX_SIZE);
    }

    public SearchHistory(int maxSize) {
        this.history = new LinkedList<>();
        this.maxSize = maxSize;
    }

    // -------------------------------------------------------------------------
    // Core operations
    // -------------------------------------------------------------------------

    /**
     * Tambah keyword baru ke history.
     *
     * Aturan:
     * 1. Keyword kosong/null diabaikan
     * 2. Jika keyword sudah ada → hapus dari posisi lama, tambah ke depan
     * 3. Jika history sudah penuh → hapus entry paling lama (ekor LinkedList)
     * 4. Selalu tambah ke depan (addFirst) → yang terbaru selalu di atas
     *
     * Kompleksitas: O(n) untuk cek duplikat, O(1) untuk addFirst/removeLast
     *
     * @param keyword kata yang baru saja dicari
     */
    public void add(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) return;

        String trimmed = keyword.trim().toLowerCase();

        // Hapus jika sudah ada (akan dipindah ke depan)
        history.remove(trimmed);

        // Buang yang paling lama jika sudah penuh
        if (history.size() >= maxSize) {
            history.removeLast();
        }

        // Tambah ke depan — paling baru = posisi 0
        history.addFirst(trimmed);
    }

    /**
     * Ambil semua history, urutan terbaru di depan.
     *
     * @return list tidak bisa dimodifikasi dari luar
     */
    public List<String> getAll() {
        return Collections.unmodifiableList(history);
    }

    /**
     * Ambil N history terbaru.
     * Berguna untuk ditampilkan di sidebar tanpa scroll panjang.
     *
     * @param n jumlah entri yang diinginkan
     * @return list maksimal n entri terbaru
     */
    public List<String> getRecent(int n) {
        int limit = Math.min(n, history.size());
        return Collections.unmodifiableList(new ArrayList<>(history.subList(0, limit)));
    }

    /**
     * Ambil keyword history yang diawali prefix tertentu.
     * Ini yang mengisi "keyword suggestion" di UI.
     *
     * Contoh: prefix "java" → ["java", "javafx", "java stream"]
     *
     * @param prefix awalan yang diketik pengguna
     * @return list suggestion dari history, urutan terbaru di depan
     */
    public List<String> getSuggestions(String prefix) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return getRecent(5); // Tampilkan 5 terbaru jika prefix kosong
        }

        String lowerPrefix = prefix.trim().toLowerCase();
        List<String> suggestions = new ArrayList<>();

        for (String entry : history) {
            if (entry.startsWith(lowerPrefix)) {
                suggestions.add(entry);
            }
        }

        return Collections.unmodifiableList(suggestions);
    }

    // -------------------------------------------------------------------------
    // Management
    // -------------------------------------------------------------------------

    /**
     * Hapus satu entry dari history.
     * Berguna jika pengguna ingin hapus satu item saja.
     *
     * @param keyword keyword yang ingin dihapus
     * @return true jika berhasil dihapus
     */
    public boolean remove(String keyword) {
        return history.remove(keyword.toLowerCase());
    }

    /** Hapus semua history. */
    public void clear() {
        history.clear();
    }

    /**
     * Cek apakah keyword pernah dicari sebelumnya.
     *
     * @param keyword keyword yang dicek
     * @return true jika ada di history
     */
    public boolean contains(String keyword) {
        return history.contains(keyword.toLowerCase());
    }

    // -------------------------------------------------------------------------
    // Info
    // -------------------------------------------------------------------------

    /** Jumlah entri saat ini. */
    public int size() {
        return history.size();
    }

    /** Cek apakah history kosong. */
    public boolean isEmpty() {
        return history.isEmpty();
    }

    /** Batas maksimal entri yang bisa disimpan. */
    public int getMaxSize() {
        return maxSize;
    }

    /**
     * Keyword yang paling sering muncul di history.
     * Bisa dipakai untuk "trending searches" atau rekomendasi.
     *
     * Catatan: karena history tidak menyimpan duplikat,
     * frekuensi dihitung dari posisi — yang lebih sering dicari
     * akan lebih sering "dipindahkan ke depan", tapi tidak bisa
     * langsung dihitung dari LinkedList.
     *
     * Method ini mengembalikan 3 entri teratas sebagai proxy.
     */
    public List<String> getTopKeywords(int n) {
        return getRecent(n);
    }

    @Override
    public String toString() {
        return String.format("SearchHistory{size=%d/%d, latest=%s}",
                history.size(),
                maxSize,
                history.isEmpty() ? "none" : history.getFirst());
    }
}
