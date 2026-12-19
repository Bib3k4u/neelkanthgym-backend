import type { Metadata, Viewport } from "next";
import { Barlow_Condensed, Manrope } from "next/font/google";
import { THEME_STORAGE_KEY } from "@/lib/config";
import { Providers } from "./providers";
import "./globals.css";

const sans = Manrope({ variable: "--font-manrope", subsets: ["latin"], display: "swap" });
const display = Barlow_Condensed({
  variable: "--font-barlow",
  subsets: ["latin"],
  weight: ["500", "600", "700", "800"],
  display: "swap",
});

export const metadata: Metadata = {
  title: { default: "Neelkanth Gym Admin", template: "%s | Neelkanth Gym Admin" },
  description: "Staff and admin console for Neelkanth Gym.",
  applicationName: "Neelkanth Gym Admin",
  // Opens full screen, like an app, when added to the home screen on a phone.
  appleWebApp: { capable: true, title: "Neelkanth", statusBarStyle: "black" },
  formatDetection: { telephone: false },
  // This is a private staff tool: keep it out of search engines.
  robots: { index: false, follow: false },
};

export const viewport: Viewport = {
  viewportFit: "cover",
  // App-like: no pinch or double-tap zoom, and the page never zooms when a field is focused.
  width: "device-width",
  initialScale: 1,
  maximumScale: 1,
  userScalable: false,
  themeColor: [
    { media: "(prefers-color-scheme: dark)", color: "#0a0a0a" },
    { media: "(prefers-color-scheme: light)", color: "#fafaf5" },
  ],
};

/** Runs before first paint so the saved theme never flashes the wrong colours. */
const themeScript = `(function(){try{var t=localStorage.getItem(${JSON.stringify(THEME_STORAGE_KEY)});document.documentElement.dataset.theme=t==='light'?'light':'dark'}catch(e){document.documentElement.dataset.theme='dark'}})()`;

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" data-theme="dark" suppressHydrationWarning className={`${sans.variable} ${display.variable} max-lg:[scrollbar-width:none] max-lg:[&::-webkit-scrollbar]:hidden`}>
      <head>
        <script dangerouslySetInnerHTML={{ __html: themeScript }} />
      </head>
      <body>
        <div className="ambient" aria-hidden />
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
