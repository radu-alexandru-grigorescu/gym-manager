# Gym Manager — React frontend

React 18 + TypeScript + Vite frontend for the Spring Boot backend in the parent folder.
This is the only UI: the backend is a JSON API under `/api`.

## Run

1. Start the backend on port 8080 (`./mvnw spring-boot:run` from the repo root; it needs MySQL).
2. In this folder:

   ```sh
   npm install
   npm run dev
   ```

3. Open http://localhost:5173 and sign in with a user from the `users` table.

Vite proxies `/api` to `http://localhost:8080` (set `BACKEND_URL` to change it),
so the session and CSRF cookies work without CORS.

## Backend API used

| Method | Path | |
|---|---|---|
| GET | `/api/auth/me` | current user (401 when signed out) |
| POST | `/api/auth/login` | form fields `username`, `password`; 204 or 401 |
| POST | `/api/auth/logout` | 204 |
| GET/POST/PUT/DELETE | `/api/members[/{id}]`, `/api/members/all` | members |
| GET | `/api/members/{id}/history` | a member's subscription history |
| POST | `/api/members/{id}/renew` | records a history entry and sets it as the member's current subscription |
| GET/POST/PUT/DELETE | `/api/subscriptions[/{id}]`, `/api/subscriptions/all` | subscription types |
| GET/PUT/DELETE | `/api/history[/{id}]` | history (paged: `?page=1&size=10`) |

Dates are `yyyy-MM-dd` strings. Errors are `{ "message": "..." }`.

## Translations

The UI is in English, with Romanian available from the EN/RO switch (saved in `localStorage`).
All strings live in [src/i18n.tsx](src/i18n.tsx): add a key to `en`, and TypeScript requires it in `ro` too.
