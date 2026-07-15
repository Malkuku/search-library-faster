package com.kat.system.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface DocumentVersionMapper {

    @Insert("""
            INSERT INTO db_kat_search_library.document_versions(
              document_version_id, document_id, status, processing_config,
              processing_config_hash, version_fingerprint)
            VALUES (CAST(#{versionId} AS uuid), CAST(#{documentId} AS uuid),
                    'PENDING', CAST(#{processingConfig} AS jsonb),
                    #{processingConfigHash}, #{versionFingerprint})
            """)
    int insertInitial(@Param("versionId") String versionId,
                      @Param("documentId") String documentId,
                      @Param("processingConfig") String processingConfig,
                      @Param("processingConfigHash") String processingConfigHash,
                      @Param("versionFingerprint") String versionFingerprint);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'PROCESSING', updated_at = now()
            WHERE document_version_id = CAST(#{versionId} AS uuid)
            """)
    int markProcessing(@Param("versionId") String versionId);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'READY', updated_at = now()
            WHERE document_version_id = CAST(#{versionId} AS uuid) AND status = 'PROCESSING'
            """)
    int markReady(@Param("versionId") String versionId);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'FAILED', updated_at = now()
            WHERE document_version_id = CAST(#{versionId} AS uuid) AND status <> 'READY'
            """)
    int markFailed(@Param("versionId") String versionId);

    @Update("""
            UPDATE db_kat_search_library.document_versions
            SET status = 'FAILED', updated_at = now()
            WHERE document_version_id = CAST(#{versionId} AS uuid)
            """)
    int forceFailed(@Param("versionId") String versionId);
}
