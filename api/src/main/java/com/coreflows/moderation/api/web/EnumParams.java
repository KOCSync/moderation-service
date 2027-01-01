package com.coreflows.moderation.api.web;

import com.coreflows.moderation.core.domain.exception.BadRequestException;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Parse enum nhận dạng chuỗi (query/path/body) không phân biệt hoa thường.
 * Giá trị không thuộc enum (kể cả rỗng, có khoảng trắng thừa) → BadRequestException (400) thay vì 500.
 */
public final class EnumParams {

    private EnumParams() {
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
