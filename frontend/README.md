# FoodBridge web page

React 18 + Vite. Needs Node.js 18 or newer (`node -v`).

1. Start the backend (IntelliJ: run `FoodBridgeApplication`, port 8084) and the database (`docker compose up -d`).
2. In this folder: `npm install`, then `npm run dev`.
3. Open http://localhost:5173

`npm run build` checks that the page compiles (output goes to `dist/`, which is not committed).
The dev server forwards every `/api` call to http://localhost:8084.
