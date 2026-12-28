import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// The page and the API share one address (localhost:5173), so the session cookie works without CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": "http://localhost:8084",
    },
  },
});
