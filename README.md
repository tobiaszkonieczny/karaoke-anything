# karaoke-anything

Turns any song (an audio file or a YouTube link) into an instrumental you can sing along to.

## Architecture

```
frontend (React + Vite)  --/api-->  backend (Spring Boot)  --HTTP-->  separator (FastAPI + Spleeter)
                                         |
                                     PostgreSQL
```

- **backend/** - Java 21, Spring Boot. User accounts (JWT), the processing queue, and the track cache.
  Each song is processed once: tracks are keyed by YouTube video ID or by the SHA-256 of the uploaded file,
  and the finished MP3 is stored in Postgres (`bytea`). A background worker sends queued tracks to the
  separator one at a time and retries temporary failures.
- **separator/** - stateless Python service that downloads YouTube audio (yt-dlp) and removes vocals (Spleeter).
- **frontend/** - React app: login, adding songs, the track list with live queue status, and the player.

## Running

```sh
cp .env.example .env        # then set POSTGRES_PASSWORD and JWT_SECRET
docker compose up --build   # postgres, backend on :8080, separator

cd frontend
npm install
npm run dev                 # http://localhost:5173, /api is proxied to the backend
```

The first separation downloads the Spleeter model, so it takes longer than later ones.

## Backend development

```sh
docker compose up -d postgres separator
cd backend
JWT_SECRET=dev-secret-at-least-32-characters-long DB_PASSWORD=<POSTGRES_PASSWORD> ./gradlew bootRun
./gradlew test              # needs Docker: integration tests start Postgres with Testcontainers
```

## API

All endpoints except register/login need `Authorization: Bearer <token>`.

| Method | Path | |
|---|---|---|
| POST | `/api/auth/register` | `{username, password}` -> `{token, user}` |
| POST | `/api/auth/login` | `{username, password}` -> `{token, user}` |
| GET | `/api/auth/me` | current user |
| POST | `/api/tracks/youtube` | `{url}` -> track (an existing one if the video was already submitted) |
| POST | `/api/tracks/upload` | multipart `file` -> track (deduplicated by content) |
| GET | `/api/tracks?q=` | newest tracks with status and queue position |
| GET | `/api/tracks/{id}` | one track |
| GET | `/api/tracks/{id}/audio` | instrumental MP3 (supports Range) |

Track status: `QUEUED` -> `PROCESSING` -> `READY` or `FAILED`. Submitting a failed track again re-queues it.
