-- Search Library PostgreSQL initialization.
-- Target: PostgreSQL 14+.

CREATE SCHEMA IF NOT EXISTS db_kat_search_library;
SET search_path TO db_kat_search_library;

CREATE TABLE IF NOT EXISTS documents (
    document_id uuid PRIMARY KEY,
    current_version_id uuid,
    title varchar(500) NOT NULL,
    tags text[] NOT NULL DEFAULT ARRAY[]::text[],
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    CONSTRAINT ck_documents_title_not_blank CHECK (btrim(title) <> '')
);

CREATE TABLE IF NOT EXISTS document_versions (
    document_version_id uuid PRIMARY KEY,
    document_id uuid NOT NULL,
    status varchar(32) NOT NULL DEFAULT 'PENDING',
    processing_config jsonb NOT NULL,
    processing_config_hash varchar(64) NOT NULL,
    version_fingerprint varchar(64) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_document_versions_document
        FOREIGN KEY (document_id) REFERENCES documents (document_id),
    CONSTRAINT uq_document_versions_identity
        UNIQUE (document_version_id, document_id),
    CONSTRAINT uq_document_versions_fingerprint
        UNIQUE (document_id, version_fingerprint),
    CONSTRAINT ck_document_versions_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'READY', 'FAILED')),
    CONSTRAINT ck_document_versions_processing_config_object
        CHECK (jsonb_typeof(processing_config) = 'object'),
    CONSTRAINT ck_document_versions_processing_config_hash
        CHECK (processing_config_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_document_versions_fingerprint
        CHECK (version_fingerprint ~ '^[0-9a-f]{64}$')
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'fk_documents_current_version'
          AND conrelid = 'db_kat_search_library.documents'::regclass
    ) THEN
        ALTER TABLE documents
            ADD CONSTRAINT fk_documents_current_version
            FOREIGN KEY (current_version_id, document_id)
            REFERENCES document_versions (document_version_id, document_id);
    END IF;
END
$$;

CREATE TABLE IF NOT EXISTS source_assets (
    source_asset_id uuid PRIMARY KEY,
    document_version_id uuid NOT NULL UNIQUE,
    source_type varchar(32) NOT NULL,
    media_type varchar(255) NOT NULL,
    source_content text,
    storage_key text,
    source_content_hash varchar(64) NOT NULL,
    extracted_text text,
    original_file_name varchar(1000),
    byte_size bigint,
    source_metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_source_assets_version
        FOREIGN KEY (document_version_id)
        REFERENCES document_versions (document_version_id),
    CONSTRAINT ck_source_assets_source_type
        CHECK (source_type IN ('RICH_TEXT', 'PDF', 'DOCX')),
    CONSTRAINT ck_source_assets_media_type_not_blank
        CHECK (btrim(media_type) <> ''),
    CONSTRAINT ck_source_assets_content_hash
        CHECK (source_content_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_source_assets_byte_size
        CHECK (byte_size IS NULL OR byte_size >= 0),
    CONSTRAINT ck_source_assets_metadata_object
        CHECK (jsonb_typeof(source_metadata) = 'object'),
    CONSTRAINT ck_source_assets_payload
        CHECK (
            (
                source_type = 'RICH_TEXT'
                AND source_content IS NOT NULL
                AND btrim(source_content) <> ''
                AND storage_key IS NULL
            )
            OR
            (
                source_type IN ('PDF', 'DOCX')
                AND source_content IS NULL
                AND storage_key IS NOT NULL
                AND btrim(storage_key) <> ''
                AND original_file_name IS NOT NULL
                AND btrim(original_file_name) <> ''
            )
        )
);

CREATE TABLE IF NOT EXISTS content_chunks (
    content_chunk_id uuid PRIMARY KEY,
    document_id uuid NOT NULL,
    document_version_id uuid NOT NULL,
    content text NOT NULL,
    ordinal integer NOT NULL,
    start_offset integer NOT NULL,
    end_offset integer NOT NULL,
    page_number integer,
    anchor_id varchar(500),
    structure_path text[] NOT NULL DEFAULT ARRAY[]::text[],
    location_metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_content_chunks_document
        FOREIGN KEY (document_id) REFERENCES documents (document_id),
    CONSTRAINT fk_content_chunks_version
        FOREIGN KEY (document_version_id, document_id)
        REFERENCES document_versions (document_version_id, document_id),
    CONSTRAINT uq_content_chunks_version_ordinal
        UNIQUE (document_version_id, ordinal),
    CONSTRAINT ck_content_chunks_content_not_blank
        CHECK (btrim(content) <> ''),
    CONSTRAINT ck_content_chunks_ordinal
        CHECK (ordinal >= 0),
    CONSTRAINT ck_content_chunks_offsets
        CHECK (start_offset >= 0 AND end_offset > start_offset),
    CONSTRAINT ck_content_chunks_page_number
        CHECK (page_number IS NULL OR page_number > 0),
    CONSTRAINT ck_content_chunks_location_metadata_object
        CHECK (jsonb_typeof(location_metadata) = 'object')
);

CREATE TABLE IF NOT EXISTS document_jobs (
    document_job_id uuid PRIMARY KEY,
    document_id uuid NOT NULL,
    document_version_id uuid,
    previous_document_job_id uuid,
    job_type varchar(32) NOT NULL,
    status varchar(32) NOT NULL DEFAULT 'PENDING',
    stage varchar(64) NOT NULL DEFAULT 'QUEUED',
    retryable boolean NOT NULL DEFAULT false,
    error_code varchar(100),
    error_message text,
    attempt_number integer NOT NULL DEFAULT 1,
    job_payload jsonb NOT NULL DEFAULT '{}'::jsonb,
    available_at timestamptz NOT NULL DEFAULT now(),
    locked_by varchar(255),
    lease_expires_at timestamptz,
    heartbeat_at timestamptz,
    started_at timestamptz,
    finished_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_document_jobs_document
        FOREIGN KEY (document_id) REFERENCES documents (document_id),
    CONSTRAINT fk_document_jobs_version
        FOREIGN KEY (document_version_id, document_id)
        REFERENCES document_versions (document_version_id, document_id),
    CONSTRAINT fk_document_jobs_previous
        FOREIGN KEY (previous_document_job_id)
        REFERENCES document_jobs (document_job_id),
    CONSTRAINT ck_document_jobs_type
        CHECK (job_type IN ('INGEST', 'METADATA_SYNC', 'INDEX_DELETE', 'RECONCILE')),
    CONSTRAINT ck_document_jobs_status
        CHECK (status IN ('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED', 'CANCELLED')),
    CONSTRAINT ck_document_jobs_stage_not_blank
        CHECK (btrim(stage) <> ''),
    CONSTRAINT ck_document_jobs_attempt_number
        CHECK (attempt_number > 0),
    CONSTRAINT ck_document_jobs_payload_object
        CHECK (jsonb_typeof(job_payload) = 'object')
);

CREATE INDEX IF NOT EXISTS idx_documents_active_updated
    ON documents (updated_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_documents_tags
    ON documents USING gin (tags);

CREATE INDEX IF NOT EXISTS idx_document_versions_document_status
    ON document_versions (document_id, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_source_assets_content_hash
    ON source_assets (source_content_hash);

CREATE INDEX IF NOT EXISTS idx_content_chunks_document_version
    ON content_chunks (document_id, document_version_id, ordinal);

CREATE INDEX IF NOT EXISTS idx_content_chunks_pdf_page
    ON content_chunks (document_id, page_number, ordinal)
    WHERE page_number IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_document_jobs_polling
    ON document_jobs (available_at, created_at)
    WHERE status = 'PENDING';

CREATE INDEX IF NOT EXISTS idx_document_jobs_document_history
    ON document_jobs (document_id, created_at DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_document_jobs_active_ingest
    ON document_jobs (document_id)
    WHERE job_type = 'INGEST' AND status IN ('PENDING', 'RUNNING');

CREATE UNIQUE INDEX IF NOT EXISTS uq_document_jobs_pending_metadata_sync
    ON document_jobs (document_id)
    WHERE job_type = 'METADATA_SYNC' AND status = 'PENDING';

CREATE UNIQUE INDEX IF NOT EXISTS uq_document_jobs_running_projection_change
    ON document_jobs (document_id)
    WHERE status = 'RUNNING'
      AND job_type IN ('INGEST', 'METADATA_SYNC', 'INDEX_DELETE', 'RECONCILE');
