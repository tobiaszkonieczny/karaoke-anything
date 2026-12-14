CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- One row per unique song. source_key makes the cache work:
-- the same YouTube video or the same uploaded file is processed only once.
CREATE TABLE tracks (
    id                UUID PRIMARY KEY,
    source_type       VARCHAR(16)  NOT NULL,
    source_key        VARCHAR(100) NOT NULL UNIQUE,
    youtube_id        VARCHAR(11),
    original_filename VARCHAR(255),
    title             VARCHAR(500),
    artist            VARCHAR(500),
    duration_seconds  INTEGER,
    status            VARCHAR(16)  NOT NULL,
    error             TEXT,
    attempts          INTEGER      NOT NULL DEFAULT 0,
    -- Processing order; a retry pushes it into the future to back off
    queued_at         TIMESTAMPTZ  NOT NULL,
    created_by        BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL
);

CREATE INDEX tracks_queue_idx ON tracks (queued_at) WHERE status = 'QUEUED';

-- Uploaded file waiting for processing, deleted once the track is ready
CREATE TABLE track_source (
    track_id UUID PRIMARY KEY REFERENCES tracks (id) ON DELETE CASCADE,
    filename VARCHAR(255) NOT NULL,
    data     BYTEA        NOT NULL
);

-- Finished instrumental. Kept apart from tracks so listing tracks never loads the blobs.
CREATE TABLE track_audio (
    track_id     UUID PRIMARY KEY REFERENCES tracks (id) ON DELETE CASCADE,
    content_type VARCHAR(100) NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    data         BYTEA        NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
