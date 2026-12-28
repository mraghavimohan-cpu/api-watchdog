import { Line, LineChart, YAxis } from "recharts";
import { Pause, Play, Trash2 } from "lucide-react";
import type { Monitor } from "../types";

function timeAgo(iso: string | null) {
  if (!iso) return "Not checked yet";
  const s = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 1000));
  if (s < 60) return `${s}s ago`;
  if (s < 3600) return `${Math.floor(s / 60)}m ago`;
  return `${Math.floor(s / 3600)}h ago`;
}

function Sparkline({ values, down }: { values: number[]; down: boolean }) {
  if (values.length < 2) return <span className="muted">Collecting data</span>;
  return (
    <LineChart width={110} height={32} data={values.map((v, i) => ({ i, v }))}>
      <YAxis hide domain={["dataMin", "dataMax"]} />
      <Line type="monotone" dataKey="v" dot={false} strokeWidth={2} isAnimationActive={false}
            stroke={down ? "#f5424b" : "#ff642d"} />
    </LineChart>
  );
}

interface Props {
  monitors: Monitor[];
  onOpen: (m: Monitor) => void;
  onToggle: (m: Monitor) => void;
  onDelete: (m: Monitor) => void;
}

export default function MonitorTable({ monitors, onOpen, onToggle, onDelete }: Props) {
  if (monitors.length === 0) {
    return (
      <div className="empty">
        <h3>No monitors yet</h3>
        <p>Enter a URL above and Watchdog starts checking it right away.</p>
      </div>
    );
  }
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Status</th>
            <th>Monitor</th>
            <th>Uptime 24h</th>
            <th>Response trend</th>
            <th>Last response</th>
            <th>Last check</th>
            <th aria-label="Actions" />
          </tr>
        </thead>
        <tbody>
          {monitors.map((m) => (
            <tr key={m.id} onClick={() => onOpen(m)}>
              <td>
                <span className={`pill ${m.active ? m.status.toLowerCase() : "paused"}`}>
                  {m.active ? m.status.charAt(0) + m.status.slice(1).toLowerCase() : "Paused"}
                </span>
              </td>
              <td>
                <div className="m-name">{m.name}</div>
                <div className="muted">{m.url}</div>
              </td>
              <td>{m.uptime24h}%</td>
              <td><Sparkline values={m.recent} down={m.status === "DOWN"} /></td>
              <td>{m.lastResponseMs != null ? `${m.lastResponseMs} ms` : "–"}</td>
              <td className="muted">{timeAgo(m.lastCheckedAt)}</td>
              <td className="actions" onClick={(e) => e.stopPropagation()}>
                <button className="icon-btn" title={m.active ? "Pause" : "Resume"} onClick={() => onToggle(m)}>
                  {m.active ? <Pause size={16} /> : <Play size={16} />}
                </button>
                <button className="icon-btn" title="Delete" onClick={() => onDelete(m)}>
                  <Trash2 size={16} />
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
