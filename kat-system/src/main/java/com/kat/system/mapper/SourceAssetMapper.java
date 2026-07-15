package com.kat.system.mapper;

import com.kat.system.persistence.IngestContext;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface SourceAssetMapper {

    @Insert("""
            INSERT INTO db_kat_search_library.source_assets(
              source_asset_id, document_version_id, source_type, media_type, storage_key,
              source_content_hash, original_file_name, byte_size)
            VALUES (CAST(#{sourceAssetId} AS uuid), CAST(#{versionId} AS uuid),
                    'PDF', 'application/pdf', #{storageKey},
                    #{sourceContentHash}, #{originalFileName}, #{byteSize})
            """)
    int insertPdf(@Param("sourceAssetId") String sourceAssetId,
                  @Param("versionId") String versionId,
                  @Param("storageKey") String storageKey,
                  @Param("sourceContentHash") String sourceContentHash,
                  @Param("originalFileName") String originalFileName,
                  @Param("byteSize") long byteSize);

    @Select("""
            SELECT d.document_id, v.document_version_id, d.title, d.deleted_at,
                   s.storage_key, s.source_type
            FROM db_kat_search_library.document_versions v
            JOIN db_kat_search_library.documents d ON d.document_id = v.document_id
            JOIN db_kat_search_library.source_assets s ON s.document_version_id = v.document_version_id
            WHERE v.document_version_id = CAST(#{versionId} AS uuid)
            """)
    IngestContext selectIngestContext(@Param("versionId") String versionId);

    @Update("""
            UPDATE db_kat_search_library.source_assets
            SET extracted_text = #{extractedText}, updated_at = now()
            WHERE document_version_id = CAST(#{versionId} AS uuid)
            """)
    int updateExtractedText(@Param("versionId") String versionId,
                            @Param("extractedText") String extractedText);
}
