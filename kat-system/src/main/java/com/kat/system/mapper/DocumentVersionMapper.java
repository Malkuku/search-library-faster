package com.kat.system.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.UUID;

public interface DocumentVersionMapper {

    @Insert("""
            INSERT INTO db_kat_search_library.document_versions(
              document_version_id, document_id, status, processing_config,
              processing_config_hash, version_fingerprint)
            VALUES (#{versionId}, #{documentId}, 'PENDING', CAST(#{processingConfig} AS jsonb),
                    #{processingConfigHash}, #{versionFingerprint})
            """)
    int insertInitial(@Param("versionId") UUID versionId,
                      @Param("documentId") UUID documentId,
                      @Param("processingConfig") String processingConfig,
                      @Param("processingConfigHash") String processingConfigHash,
                      @Param("versionFingerprint") String versionFingerprint);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'PROCESSING', updated_at = now()
            WHERE document_version_id = #{versionId}
            """)
    int markProcessing(@Param("versionId") UUID versionId);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'READY', updated_at = now()
            WHERE document_version_id = #{versionId} AND status = 'PROCESSING'
            """)
    int markReady(@Param("versionId") UUID versionId);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'FAILED', updated_at = now()
            WHERE document_version_id = #{versionId} AND status <> 'READY'
            """)
    int markFailed(@Param("versionId") UUID versionId);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'FAILED', updated_at = now()
            WHERE document_version_id = #{versionId}
            """)
    int forceFailed(@Param("versionId") UUID versionId);
}
