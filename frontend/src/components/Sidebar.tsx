import { Activity, Bell, Globe, LayoutDashboard, Settings, ShieldAlert } from "lucide-react";

export type Page = "overview" | "incidents" | "status" | "alerts" | "settings";

const items: { id: Page; label: string; icon: JSX.Element }[] = [
  { id: "overview", label: "Overview", icon: <LayoutDashboard size={18} /> },
  { id: "incidents", label: "Incidents", icon: <ShieldAlert size={18} /> },
  { id: "status", label: "Status page", icon: <Globe size={18} /> },
  { id: "alerts", label: "Alert channels", icon: <Bell size={18} /> },
  { id: "settings", label: "Settings", icon: <Settings size={18} /> },
];

export default function Sidebar({ page, onNavigate }: { page: Page; onNavigate: (p: Page) => void }) {
  return (
    <aside className="sidebar">
      <div className="brand">
        <Activity size={22} />
        <span>Watchdog</span>
      </div>
      <nav>
        {items.map((i) => (
          <button
            key={i.id}
            className={`nav-item ${page === i.id ? "active" : ""}`}
            onClick={() => onNavigate(i.id)}
          >
            {i.icon}
            {i.label}
          </button>
        ))}
      </nav>
    </aside>
  );
}
