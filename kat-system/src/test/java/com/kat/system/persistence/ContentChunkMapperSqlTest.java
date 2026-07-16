package com.kat.system.persistence;

import com.kat.system.mapper.ContentChunkMapper;
import org.apache.ibatis.annotations.Insert;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

class ContentChunkMapperSqlTest {

    @Test
    void writesStructurePathUsingPostgresTextArrayLiteralInsteadOfGenericArrayTypeHandler() throws Exception {
        Method insert = ContentChunkMapper.class.getMethod("insert", com.kat.system.entity.ContentChunkEntity.class);
        String sql = String.join("\n", insert.getAnnotation(Insert.class).value());

        assertThat(sql).contains("ARRAY[", "]::text[]", "structure_path");
        assertThat(sql).doesNotContain("ArrayTypeHandler");
    }
}
