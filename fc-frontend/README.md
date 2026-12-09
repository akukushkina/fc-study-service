# fc-frontend (study)

React + TypeScript + Vite client for study sessions. Deck and card management is in the deck-card-service frontend.

## Run locally

1. Start MongoDB, deck-card-service (port 8080) and study-service (port 8082).
2. In this folder:

```bash
npm install
npm run dev
```

Open http://localhost:5174 and enter the same user id you use in the deck app.
Vite proxies `/api/v1/sessions` to study-service and `/api/v1/decks` to deck-card-service (see `vite.config.ts`),
so no CORS setup is needed in development. Port 5174 lets it run next to the deck app on 5173.

## Scripts

| Command | What it does |
|---|---|
| `npm run dev` | Dev server with hot reload |
| `npm run typecheck` | TypeScript check without building |
| `npm run build` | Type check, then production build into `dist/` |
| `npm run preview` | Serve the production build locally |

## What it does

- **Decks page:** lists your decks (from deck-card-service). **Study** starts a session of up to 50 due cards.
  If nothing is due, the deck shows a message and no session is created.
- **Study page:** one card at a time. Space or Enter shows the answer, keys 0 to 5 (or the buttons) rate it.
  After each rating it shows when the card comes back. Ratings 0 to 2 bring the card back tomorrow.
- **Summary page:** status, cards reviewed, average rating, cards to repeat tomorrow, and every review with its next date.
  While the session is active it offers **Continue studying**.
- **Recent sessions:** the last 10 sessions started in this browser, on the decks page.

## Known limits

- **Sign-in is a dev placeholder**, as in the deck app. It stores a user id in `localStorage` and sends it as `X-User-Id`.
  In production the api-gateway validates the JWT and injects that header.
- **The card list lives in the browser.** study-service returns the cards only when the session starts, so the app
  keeps them in `localStorage`. A reload continues the session, but another browser cannot. It can still open the summary,
  without card fronts.
- A session that is never finished stays `ACTIVE`. Starting a new session on the same deck creates a new one.

## Structure

```
src/
  api/          fetch wrapper (same as the deck app), DTO types, deck and session calls
  auth/         AuthContext (user id state)
  components/   Layout, Pagination, ErrorBanner
  pages/        LoginPage, DecksPage, StudyPage, SummaryPage
  session/      sessionStore: card lists of started sessions, per user
  format.ts     date and interval formatting
```

## Environment

| Variable | Purpose | Default |
|---|---|---|
| `VITE_API_BASE_URL` | Backend base URL when not using the dev proxy (the api-gateway) | empty (same origin) |
