-- Search Library business data cleanup.
-- Deletes uploaded documents, versions, assets, chunks, and jobs while preserving tables and indexes.

SET search_path TO db_kat_search_library;

DELETE FROM document_jobs;
DELETE FROM content_chunks;
DELETE FROM source_assets;

UPDATE documents
SET current_version_id = NULL
WHERE current_version_id IS NOT NULL;

DELETE FROM document_versions;
DELETE FROM documents;
