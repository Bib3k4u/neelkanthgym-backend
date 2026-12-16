import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // Lets a second dev server (for example an isolated test run) live beside the normal one.
  distDir: process.env.NEXT_DIST_DIR ?? ".next",
  reactStrictMode: true,
  poweredByHeader: false,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
