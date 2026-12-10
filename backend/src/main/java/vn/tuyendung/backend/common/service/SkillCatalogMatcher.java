package vn.tuyendung.backend.common.service;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import vn.tuyendung.backend.common.dto.SkillCatalogEntry;

/**
 * Chuẩn hóa và tra cứu {@code category_id} + tên chuẩn từ danh mục kỹ năng ({@code danh_muc}
 * + {@code aliases}), dùng chung giữa màn hình xác nhận hồ sơ và các luồng gợi ý.
 */
public final class SkillCatalogMatcher {

    private final Map<String, Long> aliasToId;
    private final Map<Long, String> idToName;

    private SkillCatalogMatcher(Map<String, Long> aliasToId, Map<Long, String> idToName) {
        this.aliasToId = Map.copyOf(aliasToId);
        this.idToName = Map.copyOf(idToName);
    }

    public static SkillCatalogMatcher from(List<SkillCatalogEntry> catalog) {
        if (catalog == null || catalog.isEmpty()) {
            return new SkillCatalogMatcher(Map.of(), Map.of());
        }
        Map<String, Long> aliasToId = new HashMap<>();
        Map<Long, String> idToName = new HashMap<>();
        for (SkillCatalogEntry entry : catalog) {
            if (entry == null || entry.categoryId() == null) {
                continue;
            }
            if (entry.name() != null && !entry.name().isBlank()) {
                idToName.put(entry.categoryId(), entry.name());
                addAlias(aliasToId, entry.name(), entry.categoryId());
            }
            if (entry.aliases() != null) {
                for (String alias : entry.aliases()) {
                    addAlias(aliasToId, alias, entry.categoryId());
                }
            }
        }
        return new SkillCatalogMatcher(aliasToId, idToName);
    }

    public Long resolveCategoryId(String skillName) {
        String key = normalize(skillName);
        if (key.isEmpty()) {
            return null;
        }
        return aliasToId.get(key);
    }

    public String canonicalName(Long categoryId, String fallbackName) {
        if (categoryId == null) {
            return fallbackName;
        }
        return idToName.getOrDefault(categoryId, fallbackName);
    }

    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD);
        String withoutMarks = decomposed.replaceAll("\\p{M}+", "");
        return withoutMarks
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static void addAlias(Map<String, Long> aliasToId, String needle, Long categoryId) {
        String key = normalize(needle);
        if (!key.isBlank()) {
            aliasToId.putIfAbsent(key, categoryId);
        }
    }
}

