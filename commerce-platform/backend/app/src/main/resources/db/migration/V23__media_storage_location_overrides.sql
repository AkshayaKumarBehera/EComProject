-- ============================================================================
-- V23 — Administrator-editable storage location (local directory, S3 bucket/
-- region/endpoint), on top of V22's URL-only override set.
--
-- Deliberately still excludes any credential: S3 auth stays on the AWS SDK's
-- own default credential chain (environment/IAM role/instance profile),
-- never a value this table — or the Backoffice that edits it — ever sees.
-- ============================================================================

ALTER TABLE media_configuration
    ADD COLUMN local_root_directory VARCHAR(500),
    ADD COLUMN s3_bucket             VARCHAR(63),
    ADD COLUMN s3_region             VARCHAR(50),
    ADD COLUMN s3_endpoint_override  VARCHAR(500);
