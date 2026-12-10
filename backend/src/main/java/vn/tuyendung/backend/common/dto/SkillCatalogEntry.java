package vn.tuyendung.backend.common.dto;

import java.util.List;

/**
 * Một kỹ năng chuẩn trong {@code danh_muc} ({@code type = 'SKILL'}) kèm aliases,
 * dùng cho phân tích tin (M27) và về sau là chuẩn hoá kỹ năng (M43).
 */
public record SkillCatalogEntry(
        Long categoryId,
        String name,
        List<String> aliases
) {
}
