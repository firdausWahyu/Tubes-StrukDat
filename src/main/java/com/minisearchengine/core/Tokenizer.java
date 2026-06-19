package com.minisearchengine.core;

import com.minisearchengine.model.Document;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Tokenizer — preprocessing teks sebelum dimasukkan ke InvertedIndex.
 *
 * Pipeline:
 *   raw text
 *     → lowercase
 *     → hapus karakter non-alfanumerik
 *     → split by whitespace
 *     → hapus stopword (ID + EN)
 *     → hapus token terlalu pendek (< 2 karakter)
 *     → hasil: List<String> token bersih
 *
 * Setelah tokenisasi, method processDocument() langsung mengisi
 * termFrequency di dalam object Document (via doc.addTerm()).
 */
public class Tokenizer {

    // Regex untuk hapus semua karakter selain huruf, angka, dan spasi
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9\\s]");

    // Panjang minimum token yang diterima
    private static final int MIN_TOKEN_LENGTH = 2;

    // -------------------------------------------------------------------------
    // Stopwords
    // -------------------------------------------------------------------------

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(

            // === Bahasa Indonesia ===
            // Kata ganti
            "aku", "saya", "kamu", "anda", "dia", "mereka", "kami", "kita",
            "ini", "itu", "sini", "situ", "sana",
            // Kata depan & sambung
            "di", "ke", "dari", "pada", "untuk", "dengan", "dan", "atau",
            "tapi", "tetapi", "namun", "karena", "sebab", "jika", "kalau",
            "maka", "sehingga", "agar", "supaya", "bahwa", "yang", "adalah",
            "ialah", "yaitu", "yakni", "serta", "juga", "pun", "lagi",
            // Kata keterangan
            "sudah", "telah", "akan", "sedang", "belum", "tidak", "tak",
            "bukan", "jangan", "sangat", "sekali", "lebih", "paling",
            "hanya", "saja", "juga", "masih", "sudah", "lalu", "kemudian",
            "sebelum", "sesudah", "ketika", "saat", "selama", "setelah",
            // Kata tanya
            "apa", "siapa", "kapan", "dimana", "bagaimana", "mengapa", "kenapa",
            "berapa", "mana",
            // Artikel & partikel
            "si", "sang", "para", "kaum", "sebuah", "sebuah", "suatu",
            "semua", "seluruh", "setiap", "tiap", "masing",
            // Lainnya
            "ada", "adanya", "adalah", "adapun", "agak", "agaknya", "agar",
            "antara", "antar", "demi", "dengan", "didalam", "didepan",
            "diatas", "dibawah", "dibelakang", "hal", "hampir", "hingga",
            "ia", "jadi", "justru", "karena", "kecuali", "kepada", "mau",
            "meski", "meskipun", "milik", "oleh", "pula", "sambil",
            "sampai", "sejak", "sekarang", "semacam", "seperti", "tentang",
            "terhadap", "atau", "walaupun", "walau", "yaitu",

            // === Bahasa Inggris ===
            // Articles
            "a", "an", "the",
            // Pronouns
            "i", "me", "my", "myself", "we", "our", "ours", "ourselves",
            "you", "your", "yours", "yourself", "yourselves",
            "he", "him", "his", "himself", "she", "her", "hers", "herself",
            "it", "its", "itself", "they", "them", "their", "theirs", "themselves",
            "what", "which", "who", "whom", "this", "that", "these", "those",
            // Verbs (to be, to have, to do)
            "am", "is", "are", "was", "were", "be", "been", "being",
            "have", "has", "had", "having", "do", "does", "did", "doing",
            "will", "would", "could", "should", "may", "might", "must",
            "can", "shall", "ought",
            // Prepositions & conjunctions
            "at", "by", "for", "in", "of", "on", "to", "up", "as",
            "and", "but", "or", "nor", "not", "so", "yet",
            "both", "either", "neither", "whether",
            "about", "above", "after", "against", "along", "among",
            "around", "before", "behind", "below", "beneath", "beside",
            "between", "beyond", "during", "except", "from", "front",
            "inside", "into", "near", "off", "onto", "out", "outside",
            "over", "past", "since", "through", "throughout", "under",
            "until", "upon", "with", "within", "without",
            // Adverbs & others
            "also", "just", "very", "then", "than", "when", "where",
            "while", "here", "there", "how", "all", "any", "each",
            "few", "more", "most", "other", "some", "such", "no",
            "only", "same", "too", "however", "although", "because",
            "if", "though", "even", "still", "well", "back", "now",
            "much", "many", "again", "once", "new", "old", "own"
    ));

    // -------------------------------------------------------------------------
    // Main methods
    // -------------------------------------------------------------------------

    /**
     * Tokenisasi string teks menjadi list token bersih.
     *
     * @param text teks mentah
     * @return list token yang sudah bersih dan bebas stopword
     */
    public List<String> tokenize(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptyList();
        }

        // 1. Lowercase
        String lower = text.toLowerCase();

        // 2. Hapus karakter non-alfanumerik (titik, koma, tanda kutip, dll)
        String cleaned = NON_ALPHANUMERIC.matcher(lower).replaceAll(" ");

        // 3. Split by whitespace (satu atau lebih spasi)
        String[] parts = cleaned.trim().split("\\s+");

        // 4. Filter: hapus stopword dan token terlalu pendek
        List<String> tokens = new ArrayList<>();
        for (String token : parts) {
            if (isValidToken(token)) {
                tokens.add(token);
            }
        }

        return tokens;
    }

    /**
     * Proses dokumen: tokenisasi kontennya lalu isi termFrequency di Document.
     *
     * Dipanggil oleh SearchEngine.addDocument() setelah Document dibuat.
     * Setelah method ini selesai, doc.getTermFrequency() sudah terisi
     * dan siap dimasukkan ke InvertedIndex.
     *
     * @param document dokumen yang akan diproses (dimodifikasi in-place)
     */
    public void processDocument(Document document) {
        if (document == null) return;

        // Reset jika dokumen pernah diproses sebelumnya
        document.clearTerms();

        // Gabungkan nama + konten agar nama dokumen juga bisa dicari
        // Nama dokumen diberi bobot lebih (diulang 3x) karena biasanya
        // lebih representatif daripada isi
        String combinedText = document.getName() + " "
                + document.getName() + " "
                + document.getName() + " "
                + document.getContent();

        List<String> tokens = tokenize(combinedText);
        for (String token : tokens) {
            document.addTerm(token);
        }
    }

    /**
     * Tokenisasi query pencarian.
     * Sama seperti tokenize(), tapi dipisah agar mudah dikembangkan
     * (misal: query expansion, spell check, dll).
     *
     * @param query input pencarian dari pengguna
     * @return list token query
     */
    public List<String> tokenizeQuery(String query) {
        return tokenize(query);
    }

    // -------------------------------------------------------------------------
    // Validation
    // -------------------------------------------------------------------------

    /**
     * Cek apakah sebuah token valid untuk diindeks.
     *
     * Token tidak valid jika:
     * - Kosong atau null
     * - Terlalu pendek (< MIN_TOKEN_LENGTH karakter)
     * - Termasuk stopword
     * - Hanya angka (opsional, bisa dinonaktifkan)
     */
    private boolean isValidToken(String token) {
        if (token == null || token.isEmpty()) return false;
        if (token.length() < MIN_TOKEN_LENGTH)  return false;
        if (STOPWORDS.contains(token))           return false;
        return true;
    }

    // -------------------------------------------------------------------------
    // Utility
    // -------------------------------------------------------------------------

    /**
     * Cek apakah sebuah kata adalah stopword.
     * Bisa dipakai dari luar untuk keperluan highlight atau debug.
     */
    public boolean isStopword(String word) {
        return word != null && STOPWORDS.contains(word.toLowerCase());
    }

    /**
     * Ambil semua stopword yang terdaftar.
     * Berguna untuk ditampilkan di UI (info panel).
     */
    public Set<String> getStopwords() {
        return Collections.unmodifiableSet(STOPWORDS);
    }

    /**
     * Hitung berapa token valid yang dihasilkan dari sebuah teks.
     * Berguna untuk preview sebelum dokumen benar-benar diindeks.
     */
    public int countTokens(String text) {
        return tokenize(text).size();
    }

    /**
     * Ambil unique token dari teks (tanpa duplikat).
     * Berguna untuk menampilkan "kata kunci terdeteksi" saat input dokumen.
     */
    public Set<String> getUniqueTokens(String text) {
        return new LinkedHashSet<>(tokenize(text));
    }
}
