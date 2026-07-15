package com.kat.system.mapper;

import com.kat.system.entity.DocumentEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.UUID;

public interface DocumentMapper {

    @Insert("""
            INSERT INTO db_kat_search_library.documents(document_id, title)
            VALUES (#{documentId}, #{title})
            """)
    int insertInitial(@Param("documentId") UUID documentId, @Param("title") String title);

    @Select("""
            SELECT document_id, current_version_id, title, deleted_at, created_at, updated_at
            FROM db_kat_search_library.documents
            WHERE document_id = #{documentId}
            """)
    DocumentEntity selectDocument(@Param("documentId") UUID documentId);

    @Update("""
            UPDATE db_kat_search_library.documents d
            SET current_version_id = #{versionId}, updated_at = now()
            WHERE d.document_id = #{documentId}
              AND d.deleted_at IS NULL
              AND EXISTS (
                SELECT 1 FROM db_kat_search_library.document_versions v
                WHERE v.document_version_id = #{versionId}
                  AND v.document_id = d.document_id
                  AND v.status = 'READY'
              )
            """)
    int markCurrentVersion(@Param("documentId") UUID documentId, @Param("versionId") UUID versionId);

    @Update("""
            UPDATE db_kat_search_library.documents
            SET current_version_id = NULL, updated_at = now()
            WHERE document_id = #{documentId} AND current_version_id = #{versionId}
            """)
    int clearCurrentVersion(@Param("documentId") UUID documentId, @Param("versionId") UUID versionId);
}
