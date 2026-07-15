-- Search Library PostgreSQL cleanup.
-- Drops only objects created by init.sql and preserves the schema itself.

SET search_path TO db_kat_search_library;

ALTER TABLE IF EXISTS documents
    DROP CONSTRAINT IF EXISTS fk_documents_current_version;

DROP TABLE IF EXISTS document_jobs;
DROP TABLE IF EXISTS content_chunks;
DROP TABLE IF EXISTS source_assets;
DROP TABLE IF EXISTS document_versions;
DROP TABLE IF EXISTS documents;
