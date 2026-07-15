package com.kat.system.mapper;

import com.kat.system.entity.DocumentJobEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface DocumentJobMapper {

    @Insert("""
            INSERT INTO db_kat_search_library.document_jobs(
              document_job_id, document_id, document_version_id, job_type, status, stage,
              retryable, attempt_number)
            VALUES (CAST(#{jobId} AS uuid), CAST(#{documentId} AS uuid),
                    CAST(#{versionId} AS uuid), 'INGEST', 'PENDING', 'QUEUED', false, 1)
            """)
    int insertIngest(@Param("jobId") String jobId,
                     @Param("documentId") String documentId,
                     @Param("versionId") String versionId);

    @Select("""
            WITH candidate AS (
              SELECT document_job_id
              FROM db_kat_search_library.document_jobs
              WHERE job_type = 'INGEST'
                AND ((status = 'PENDING' AND available_at <= now())
                  OR (status = 'RUNNING' AND lease_expires_at < now()))
              ORDER BY available_at, created_at
              FOR UPDATE SKIP LOCKED
              LIMIT 1
            )
            UPDATE db_kat_search_library.document_jobs j
            SET status = 'RUNNING', stage = 'CLAIMED', locked_by = #{workerId},
                lease_expires_at = now() + (#{leaseSeconds} * interval '1 second'),
                heartbeat_at = now(), started_at = COALESCE(started_at, now()), updated_at = now()
            FROM candidate
            WHERE j.document_job_id = candidate.document_job_id
            RETURNING j.*
            """)
    DocumentJobEntity claimNext(@Param("workerId") String workerId,
                                @Param("leaseSeconds") long leaseSeconds);

    @Update("""
            UPDATE db_kat_search_library.document_jobs
            SET stage = #{stage}, heartbeat_at = now(),
                lease_expires_at = now() + (#{leaseSeconds} * interval '1 second'), updated_at = now()
            WHERE document_job_id = CAST(#{jobId} AS uuid) AND status = 'RUNNING' AND locked_by = #{workerId}
            """)
    int updateStage(@Param("jobId") String jobId,
                    @Param("workerId") String workerId,
                    @Param("stage") String stage,
                    @Param("leaseSeconds") long leaseSeconds);

    @Update("""
            UPDATE db_kat_search_library.document_jobs
            SET status = 'SUCCEEDED', stage = 'COMPLETED', retryable = false,
                error_code = NULL, error_message = NULL, finished_at = now(),
                locked_by = NULL, lease_expires_at = NULL, heartbeat_at = now(), updated_at = now()
            WHERE document_job_id = CAST(#{jobId} AS uuid) AND status = 'RUNNING' AND locked_by = #{workerId}
            """)
    int markSucceeded(@Param("jobId") String jobId, @Param("workerId") String workerId);

    @Update("""
            UPDATE db_kat_search_library.document_jobs
            SET status = 'FAILED', stage = #{stage}, retryable = #{retryable},
                error_code = #{errorCode}, error_message = #{errorMessage}, finished_at = now(),
                locked_by = NULL, lease_expires_at = NULL, heartbeat_at = now(), updated_at = now()
            WHERE document_job_id = CAST(#{jobId} AS uuid) AND status = 'RUNNING' AND locked_by = #{workerId}
            """)
    int markFailed(@Param("jobId") String jobId,
                   @Param("workerId") String workerId,
                   @Param("stage") String stage,
                   @Param("retryable") boolean retryable,
                   @Param("errorCode") String errorCode,
                   @Param("errorMessage") String errorMessage);

    @Update("""
            UPDATE db_kat_search_library.document_jobs
            SET status = 'CANCELLED', stage = #{stage}, retryable = false,
                error_code = #{errorCode}, error_message = #{errorMessage}, finished_at = now(),
                locked_by = NULL, lease_expires_at = NULL, heartbeat_at = now(), updated_at = now()
            WHERE document_job_id = CAST(#{jobId} AS uuid) AND status = 'RUNNING' AND locked_by = #{workerId}
            """)
    int markCancelled(@Param("jobId") String jobId,
                      @Param("workerId") String workerId,
                      @Param("stage") String stage,
                      @Param("errorCode") String errorCode,
                      @Param("errorMessage") String errorMessage);

    @Select("""
            SELECT document_job_id, document_id, document_version_id, job_type, status, stage,
                   retryable, error_code, error_message, attempt_number, locked_by,
                   lease_expires_at, heartbeat_at, started_at, finished_at, created_at, updated_at
            FROM db_kat_search_library.document_jobs
            WHERE document_job_id = CAST(#{jobId} AS uuid)
            """)
    DocumentJobEntity selectJob(@Param("jobId") String jobId);
}
