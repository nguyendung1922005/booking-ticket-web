package com.ticketbooking.util;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Chuẩn hóa và so khớp văn bản tìm kiếm tiếng Việt: bỏ dấu, không phân biệt hoa thường,
 * hiểu tên viết tắt / tên gọi khác / mã sân bay của các tỉnh thành phổ biến.
 */
public final class SearchTextUtil {

    /** Tên chuẩn (đã bỏ dấu) -> các cách gọi khác (đã bỏ dấu, viết thường). */
    private static final Map<String, List<String>> CITY_ALIASES = Map.ofEntries(
            Map.entry("ha noi", List.of("hn", "hanoi", "han", "thu do")),
            Map.entry("ho chi minh", List.of("hcm", "tphcm", "tp hcm", "hcmc", "sai gon", "saigon", "sg", "sgn")),
            Map.entry("da nang", List.of("dn", "danang", "dad")),
            Map.entry("da lat", List.of("dalat", "dli", "lam dong")),
            Map.entry("hai phong", List.of("hp", "haiphong", "hph")),
            Map.entry("nha trang", List.of("nhatrang", "cxr", "cam ranh", "khanh hoa")),
            Map.entry("hue", List.of("hui", "thua thien hue")),
            Map.entry("phu quoc", List.of("phuquoc", "pqc")),
            Map.entry("can tho", List.of("cantho", "vca")),
            Map.entry("sa pa", List.of("sapa", "lao cai")),
            Map.entry("vinh", List.of("vii", "nghe an")),
            Map.entry("quy nhon", List.of("quynhon", "uih", "binh dinh")),
            Map.entry("vung tau", List.of("vungtau", "ba ria vung tau")),
            Map.entry("ha long", List.of("halong", "quang ninh", "van don", "vdo")),
            Map.entry("buon ma thuot", List.of("bmt", "bmv", "dak lak")),
            Map.entry("thanh hoa", List.of("thd")),
            Map.entry("phan thiet", List.of("mui ne", "binh thuan"))
    );

    private static final Map<String, String> ALIAS_TO_CANONICAL = buildAliasIndex();

    private SearchTextUtil() {
    }

    private static Map<String, String> buildAliasIndex() {
        Map<String, String> index = new HashMap<>();
        CITY_ALIASES.forEach((canonical, aliases) -> {
            index.put(canonical, canonical);
            index.put(compact(canonical), canonical);
            aliases.forEach(alias -> index.put(alias, canonical));
        });
        return Map.copyOf(index);
    }

    /** Bỏ dấu, chuyển thường, thay ký tự đặc biệt bằng khoảng trắng và gộp khoảng trắng. */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String trimmed = input.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return "";
        }
        String decomposed = Normalizer.normalize(trimmed.replace('đ', 'd'), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "")
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * Kiểm tra một địa danh (ví dụ "TP. Hồ Chí Minh") có khớp truy vấn đã chuẩn hóa hay không.
     * Hỗ trợ: chứa chuỗi con, viết liền không dấu cách ("hanoi"), tiền tố "tp"/"thanh pho",
     * tên viết tắt và mã sân bay ("hcm", "sgn", "dn", "dad"...).
     */
    public static boolean matchesLocation(String candidate, String normalizedQuery) {
        if (normalizedQuery == null || normalizedQuery.isEmpty()) {
            return true;
        }
        String normCandidate = normalize(candidate);
        if (normCandidate.contains(normalizedQuery)) {
            return true;
        }
        String query = stripCityPrefix(normalizedQuery);
        if (query.isEmpty()) {
            return false;
        }
        if (compact(normCandidate).contains(compact(query))) {
            return true;
        }
        String canonicalQuery = ALIAS_TO_CANONICAL.get(query);
        if (canonicalQuery == null) {
            canonicalQuery = ALIAS_TO_CANONICAL.get(compact(query));
        }
        return canonicalQuery != null && normCandidate.contains(canonicalQuery);
    }

    /**
     * Mọi từ trong từ khóa phải xuất hiện (không cần đúng thứ tự) trong văn bản đã cho.
     * Một từ cũng được tính là khớp nếu là tên viết tắt / mã của một địa danh có trong văn bản.
     */
    public static boolean matchesAllTokens(String haystack, String normalizedKeyword) {
        if (normalizedKeyword == null || normalizedKeyword.isEmpty()) {
            return true;
        }
        String normHaystack = normalize(haystack);
        if (normHaystack.contains(normalizedKeyword)
                || compact(normHaystack).contains(compact(normalizedKeyword))) {
            return true;
        }
        List<String> haystackWords = Arrays.asList(normHaystack.split(" "));
        for (String token : normalizedKeyword.split(" ")) {
            boolean tokenMatches = haystackWords.stream().anyMatch(word -> word.startsWith(token))
                    || isAliasPresent(normHaystack, token);
            if (!tokenMatches) {
                return false;
            }
        }
        return true;
    }

    private static boolean isAliasPresent(String normHaystack, String token) {
        String canonical = ALIAS_TO_CANONICAL.get(token);
        return canonical != null && normHaystack.contains(canonical);
    }

    private static String stripCityPrefix(String normalized) {
        if (normalized.startsWith("thanh pho ")) {
            return normalized.substring("thanh pho ".length());
        }
        if (normalized.startsWith("tp ") && !ALIAS_TO_CANONICAL.containsKey(normalized)) {
            return normalized.substring("tp ".length());
        }
        return normalized;
    }

    private static String compact(String normalized) {
        return normalized.replace(" ", "");
    }
}
