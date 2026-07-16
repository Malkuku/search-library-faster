package com.kat.system.mapper;

import com.kat.system.entity.ContentChunkEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

public interface ContentChunkMapper {

    @Delete("DELETE FROM db_kat_search_library.content_chunks WHERE document_version_id = CAST(#{versionId} AS uuid)")
    int deleteByVersion(@Param("versionId") String versionId);

    @Insert("""
            <script>
            INSERT INTO db_kat_search_library.content_chunks(
              content_chunk_id, document_id, document_version_id, content, ordinal,
              start_offset, end_offset, page_number, anchor_id, structure_path)
            VALUES (CAST(#{contentChunkId} AS uuid), CAST(#{documentId} AS uuid),
                    CAST(#{documentVersionId} AS uuid), #{content}, #{ordinal},
                    #{startOffset}, #{endOffset}, #{pageNumber}, #{anchorId},
                    ARRAY[
                      <foreach collection="structurePath" item="path" separator=",">
                        #{path}
                      </foreach>
                    ]::text[])
            </script>
            """)
    int insert(ContentChunkEntity chunk);
}
