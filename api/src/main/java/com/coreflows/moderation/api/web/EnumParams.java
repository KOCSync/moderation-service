package com.coreflows.moderation.api.web;

import com.coreflows.moderation.core.domain.exception.BadRequestException;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Parse enum nhận dạng chuỗi (query/path/body) không phân biệt hoa thường.
 * Giá trị không thuộc enum (kể cả rỗng, có khoảng trắng thừa) → BadRequestException (400) thay vì 500.
 * Filter query dùng {@link #parseFilter}: rỗng / chỉ khoảng trắng coi như không truyền.
 */
public final class EnumParams {

    private EnumParams() {
    }

    /**
     * Filter tuỳ chọn trên query ({@code ?action=}): null, rỗng hoặc chỉ khoảng trắng → null (không lọc);
     * còn lại parse như {@link #parse} (sai tên enum vẫn 400).
     */
    public static <E extends Enum<E>> E parseFilter(Class<E> type, String raw, String field) {
        return raw == null || raw.isBlank() ? null : parse(type, raw, field);
    }

    public static <E extends Enum<E>> E parse(Class<E> type, String raw, String field) {
        if (raw == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            String allowed = Arrays.stream(type.getEnumConstants()).map(Enum::name)
                    .collect(Collectors.joining(", "));
            throw new BadRequestException(field + " không hợp lệ: '" + raw + "' — chỉ nhận " + allowed);
        }
    }
}
