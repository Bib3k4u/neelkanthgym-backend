import type { MetadataRoute } from "next";

/**
 * Makes "Add to Home Screen" install this as an app: it opens full screen and every page under "/"
 * stays inside it (without a scope iOS and Android drop back to browser bars on other pages).
 */
export default function manifest(): MetadataRoute.Manifest {
  return {
    id: "/",
    name: "Neelkanth Gym Admin",
    short_name: "Neelkanth",
    description: "Staff and admin console for Neelkanth Gym.",
    start_url: "/dashboard",
    scope: "/",
    display: "standalone",
    orientation: "portrait",
    background_color: "#0a0a0a",
    theme_color: "#0a0a0a",
    icons: [
      { src: "/icons/icon-192.png", sizes: "192x192", type: "image/png", purpose: "any" },
      { src: "/icons/icon-512.png", sizes: "512x512", type: "image/png", purpose: "any" },
    ],
  };
}
