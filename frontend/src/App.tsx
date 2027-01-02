import { useCallback, useEffect, useRef, useState } from "react";
import { api, session, useLive } from "./api";
import type { Session } from "./api";
import type { Monitor, Summary } from "./types";
import Sidebar, { Page } from "./components/Sidebar";
import AddMonitorBar from "./components/AddMonitorBar";
import KpiCards from "./components/KpiCards";
import MonitorTable from "./components/MonitorTable";
import MonitorDetail from "./components/MonitorDetail";
import LoginPage from "./components/LoginPage";
import AlertsPage from "./components/AlertsPage";
import IncidentsPage from "./components/IncidentsPage";

const comingNext: Record<"status" | "settings", { title: string; text: string }> = {
  status: { title: "Public status page", text: "A shareable page for your customers will be set up here." },
  settings: { title: "Settings", text: "Account and team settings will live here." },
};

export default function App() {
  const [auth, setAuth] = useState<Session | null>(() => session.get());
  const [page, setPage] = useState<Page>("overview");
  const [monitors, setMonitors] = useState<Monitor[]>([]);
  const [summary, setSummary] = useState<Summary | null>(null);
  const [openId, setOpenId] = useState<number | null>(null);
  const [liveTick, setLiveTick] = useState(0);
  const [offline, setOffline] = useState(false);

  const load = useCallback(async () => {
    try {
      const [m, s] = await Promise.all([api.monitors(), api.summary()]);
      setMonitors(m);
      setSummary(s);
      setOffline(false);
    } catch {
      setOffline(true);
    }
  }, []);

  useEffect(() => { if (auth) load(); }, [auth, load]);

  // The API helper fires this event when the token expires.
  useEffect(() => {
    const onLogout = () => setAuth(null);
    window.addEventListener("watchdog:logout", onLogout);
    return () => window.removeEventListener("watchdog:logout", onLogout);
  }, []);

  // Refresh at most once per second when results stream in.
  const timer = useRef<number | undefined>();
  useLive(auth?.userId ?? null, () => {
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(() => { load(); setLiveTick((t) => t + 1); }, 1000);
  });

  function logout() {
    session.clear();
    setAuth(null);
    setMonitors([]);
    setSummary(null);
    setOpenId(null);
    setPage("overview");
  }

  async function toggle(m: Monitor) { await api.toggle(m.id); load(); }
  async function remove(m: Monitor) {
    if (window.confirm(`Delete ${m.name}? Its history will be removed too.`)) {
      await api.remove(m.id);
      load();
    }
  }

  if (!auth) return <LoginPage onSignedIn={setAuth} />;

  const open = monitors.find((m) => m.id === openId) ?? null;

  return (
    <div className="app">
      <Sidebar page={page} onNavigate={(p) => { setPage(p); setOpenId(null); }} />
      <main>
        <header className="topbar">
          <AddMonitorBar onAdded={load} />
          <div className="user-chip">
            <span className="muted">{auth.email}</span>
            <button className="link-btn" onClick={logout}>Log out</button>
          </div>
        </header>

        {offline && (
          <div className="banner" role="alert">
            Cannot reach the Watchdog server. Check that the backend is running on port 8080.
          </div>
        )}

        <div className="content">
          {page === "alerts" ? (
            <AlertsPage />
          ) : page === "incidents" ? (
            <IncidentsPage refreshKey={liveTick} />
          ) : page !== "overview" ? (
            <div className="empty">
              <h3>{comingNext[page].title}</h3>
              <p>{comingNext[page].text}</p>
            </div>
          ) : open ? (
            <MonitorDetail monitor={open} refreshKey={liveTick} onBack={() => setOpenId(null)} />
          ) : (
            <>
              <h1>Overview</h1>
              <KpiCards s={summary} />
              <section className="card flush">
                <MonitorTable monitors={monitors} onOpen={(m) => setOpenId(m.id)} onToggle={toggle} onDelete={remove} />
              </section>
            </>
          )}
        </div>
      </main>
    </div>
  );
}