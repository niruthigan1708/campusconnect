import { defineConfig } from "vitest/config";
import path from "path";

export default defineConfig({
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "./src"),
    },
  },
  test: {
    environment: "jsdom",
    include: ["src/**/*.test.ts"],
    // `npm run test:coverage` writes coverage/ and fails below these floors.
    // Only src/lib is measured: it holds the logic the unit tests target.
    // Pages and components have no tests yet, so counting them would only
    // add a near-zero number that no floor could usefully guard.
    coverage: {
      provider: "v8",
      include: ["src/lib/**/*.ts"],
      exclude: ["src/**/*.test.ts"],
      reporter: ["text-summary", "html"],
      thresholds: {
        lines: 40,
        branches: 35,
      },
    },
  },
});
