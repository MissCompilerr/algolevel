"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { Activity, LogOut, Settings, User } from "lucide-react";
import { useAuth } from "@/components/auth/AuthProvider";
import { Button } from "@/components/ui/button";

export function AppHeader() {
  const { user, isLoading, isAuthenticated, logout } = useAuth();
  const router = useRouter();

  const handleLogout = async () => {
    await logout();
    router.push("/");
  };

  return (
    <header className="border-b border-border/40 backdrop-blur-sm px-6 py-4 flex items-center justify-between">
      <Link href="/" className="flex items-center gap-3">
        <div className="h-8 w-8 rounded-lg bg-primary/20 flex items-center justify-center text-primary font-bold text-lg">
          AL
        </div>
        <span className="font-semibold text-lg tracking-tight">AlgoLevel</span>
      </Link>

      <nav className="flex items-center gap-4">
        <Link
          href="/map"
          className="text-sm font-medium text-foreground/80 hover:text-foreground transition-colors"
        >
          Level Map
        </Link>
        <Link
          href="/study"
          className="hidden sm:inline-block text-sm text-foreground/70 hover:text-foreground transition-colors"
        >
          Study
        </Link>
        <Link
          href="/status"
          className="flex items-center gap-2 text-sm text-foreground/70 hover:text-foreground transition-colors"
        >
          <Activity className="h-4 w-4 text-emerald-400" />
          <span className="hidden sm:inline">System Status</span>
        </Link>

        {!isLoading && isAuthenticated && user ? (
          <div className="flex items-center gap-2 pl-2 border-l border-border/60">
            <Link
              href="/settings"
              className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-sm text-foreground/80 hover:bg-secondary/60 hover:text-foreground transition-colors"
            >
              <User className="h-4 w-4 text-primary" />
              <span>@{user.username}</span>
            </Link>
            <Link href="/settings" aria-label="Profile settings">
              <Button variant="ghost" size="icon" title="Settings">
                <Settings className="h-4 w-4" />
              </Button>
            </Link>
            <Button variant="ghost" size="sm" onClick={handleLogout}>
              <LogOut className="h-4 w-4 mr-1.5" />
              Sign out
            </Button>
          </div>
        ) : (
          !isLoading && (
            <div className="flex items-center gap-2 pl-2 border-l border-border/60">
              <Link href="/login">
                <Button variant="ghost" size="sm">
                  Sign in
                </Button>
              </Link>
              <Link href="/signup">
                <Button size="sm">Sign up</Button>
              </Link>
            </div>
          )
        )}
      </nav>
    </header>
  );
}
