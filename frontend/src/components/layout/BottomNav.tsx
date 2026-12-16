"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState, type ReactNode } from "react";
import { LuLogOut, LuMoon, LuSun, LuUser } from "react-icons/lu";
import { Avatar } from "@/components/ui";
import { useTheme } from "@/components/ui/ThemeToggle";
import { useAuth, useCurrentUser } from "@/features/auth/AuthProvider";
import { useOnChange } from "@/hooks/useOnChange";
import { cn } from "@/lib/cn";
import { ROLE_LABEL } from "@/lib/permissions";
import { isOnTab, visibleSections } from "./navigation";

const itemClass = "relative flex h-16 w-full flex-col items-center justify-center gap-0.5 text-[11px] font-semibold transition active:scale-95";

/** The icon slot: a soft pill grows behind the icon of the page you are on. */
function Pill({ active, children }: { active: boolean; children: ReactNode }) {
  return (
    <span className="relative grid h-8 w-14 place-items-center">
      <span
        aria-hidden
        className={cn("absolute inset-0 rounded-full bg-accent/20 transition-all duration-300 ease-out", active ? "scale-100 opacity-100" : "scale-50 opacity-0")}
      />
      <span className={cn("relative transition-colors duration-200", active && "text-accent-ink")}>{children}</span>
    </span>
  );
}

/**
 * The phone's whole navigation, pinned to the bottom like a mobile app: one button per section,
 * plus "Account" for the profile, theme and sign-out (there is no top bar on a phone).
 */
export function BottomNav() {
  const pathname = usePathname();
  const { can } = useAuth();
  const user = useCurrentUser();
  const sections = visibleSections(can);
  const [accountOpen, setAccountOpen] = useState(false);
  useOnChange(pathname, () => setAccountOpen(false));
  const onProfile = pathname === "/profile";
  const name = user.fullName ?? user.username;

  return (
    <>
      <nav
        aria-label="Main"
        className="fixed inset-x-0 bottom-0 z-[45] border-t border-line bg-surface/95 pb-[env(safe-area-inset-bottom)] shadow-[0_-12px_32px_-18px_rgba(0,0,0,0.6)] backdrop-blur-xl lg:hidden print:hidden"
      >
        <ul className="mx-auto flex max-w-xl items-stretch px-1">
          {sections.map(({ label, short, icon: Icon, href, tabs }) => {
            const active = !accountOpen && tabs.some((t) => isOnTab(pathname, t.href));
            return (
              <li key={label} className="min-w-0 flex-1">
                <Link href={href} aria-current={active ? "page" : undefined} className={cn(itemClass, active ? "text-foreground" : "text-muted")}>
                  <Pill active={active}>
                    <Icon className="size-[22px]" strokeWidth={active ? 2.3 : 1.8} aria-hidden />
                  </Pill>
                  <span className="max-w-full truncate px-0.5">{short ?? label}</span>
                </Link>
              </li>
            );
          })}
          <li className="min-w-0 flex-1">
            <button
              type="button"
              aria-haspopup="dialog"
              aria-expanded={accountOpen}
              onClick={() => setAccountOpen((v) => !v)}
              className={cn(itemClass, accountOpen || onProfile ? "text-foreground" : "text-muted")}
            >
              <Pill active={accountOpen || onProfile}>
                <Avatar name={name} photoUrl={user.photoUrl} size="sm" className="size-6 text-[10px]" />
              </Pill>
              <span>Account</span>
            </button>
          </li>
        </ul>
      </nav>
      <AccountSheet open={accountOpen} onClose={() => setAccountOpen(false)} />
    </>
  );
}

/** Slides up over the bar: who is signed in, the theme and sign out. */
function AccountSheet({ open, onClose }: { open: boolean; onClose: () => void }) {
  const user = useCurrentUser();
  const { signOut } = useAuth();
  const { theme, toggle } = useTheme();
  const router = useRouter();
  const name = user.fullName ?? user.username;

  useEffect(() => {
    if (!open) {
      return;
    }
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [open, onClose]);

  const row = "flex h-14 w-full items-center gap-3.5 rounded-2xl px-4 text-left text-[15px] font-semibold transition active:bg-glass";

  return (
    <div className={cn("lg:hidden print:hidden", !open && "pointer-events-none")} aria-hidden={!open}>
      <div onClick={onClose} className={cn("fixed inset-0 z-40 bg-black/55 backdrop-blur-sm transition-opacity duration-300", open ? "opacity-100" : "opacity-0")} />
      <div
        role="dialog"
        aria-label="Account"
        className={cn(
          "fixed inset-x-0 bottom-[calc(4rem+env(safe-area-inset-bottom))] z-[44] rounded-t-3xl border-t border-line bg-elevated px-4 pt-3 pb-3 shadow-pop transition-transform duration-300 ease-out",
          open ? "translate-y-0" : "translate-y-full",
        )}
      >
        <span aria-hidden className="mx-auto mb-4 block h-1 w-10 rounded-full bg-foreground/20" />
        <div className="mb-2 flex items-center gap-3.5 px-2">
          <Avatar name={name} photoUrl={user.photoUrl} size="lg" />
          <div className="min-w-0">
            <p className="truncate text-lg font-semibold">{name}</p>
            <p className="truncate text-sm text-muted">{user.roles.map((r) => ROLE_LABEL[r]).join(" · ")}</p>
          </div>
        </div>
        <div className="mt-3 space-y-1 border-t border-line pt-3">
          <button type="button" tabIndex={open ? 0 : -1} className={row} onClick={() => { onClose(); router.push("/profile"); }}>
            <LuUser className="size-5 text-muted" aria-hidden /> My profile
          </button>
          <button type="button" tabIndex={open ? 0 : -1} className={row} onClick={toggle}>
            {theme === "dark" ? <LuSun className="size-5 text-muted" aria-hidden /> : <LuMoon className="size-5 text-muted" aria-hidden />}
            {theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
          </button>
          <button type="button" tabIndex={open ? 0 : -1} className={cn(row, "text-danger")} onClick={() => void signOut()}>
            <LuLogOut className="size-5" aria-hidden /> Sign out
          </button>
        </div>
      </div>
    </div>
  );
}
