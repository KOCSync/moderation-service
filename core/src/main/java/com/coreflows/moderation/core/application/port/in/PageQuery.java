package com.coreflows.moderation.core.application.port.in;

public record PageQuery(int page, int size) {
    public PageQuery {
        if (page < 0) page = 0;
        if (size < 1) size = 20;
        if (size > 100) size = 100;
    }

    /** Offset tính bằng long rồi kẹp về Integer.MAX_VALUE — page rất lớn không tràn int thành số âm. */
    public int offset() {
        return (int) Math.min((long) page * size, Integer.MAX_VALUE);
    }
}
