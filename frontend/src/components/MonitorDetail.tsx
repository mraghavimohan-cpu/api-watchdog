import { useEffect, useState } from "react";
import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { ArrowLeft } from "lucide-react";
import { api } from "../api";
import type { CheckResult, Monitor } from "../types";

export default function MonitorDetail({ monitor, refreshKey, onBack }:
  { monitor: Monitor; refreshKey: number; onBack: () => void }) {
  const [rows, setRows] = useState<CheckResult[]>([]);

  useEffect(() => {
    api.results(monitor.id).then(setRows).catch(() => setRows([]));
  }, [monitor.id, refreshKey]);

  const chart = [...rows].reverse().map((r) => ({
    time: new Date(r.checkedAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit", second: "2-digit" }),
    ms: r.responseMs,
  }));

  return (
    <div>
      <button className="back" onClick={onBack}><ArrowLeft size={16} /> All monitors</button>
      <h2 className="detail-title">{monitor.name}</h2>
      <p className="muted">{monitor.url}</p>

      <section className="card">
        <h3>Response time</h3>
        {chart.length < 2 ? (
          <p className="muted">The chart appears after the second check.</p>
        ) : (
          <ResponsiveContainer width="100%" height={260}>
            <AreaChart data={chart}>
              <defs>
                <linearGradient id="rt" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#ff642d" stopOpacity={0.25} />
                  <stop offset="100%" stopColor="#ff642d" stopOpacity={0} />
                </linearGradient>
              </defs>
              <CartesianGrid stroke="#e8eaf0" vertical={false} />
              <XAxis dataKey="time" tick={{ fontSize: 12 }} minTickGap={40} />
              <YAxis tick={{ fontSize: 12 }} unit=" ms" width={70} />
              <Tooltip />
              <Area type="monotone" dataKey="ms" name="Response" stroke="#ff642d" strokeWidth={2}
                    fill="url(#rt)" isAnimationActive={false} />
            </AreaChart>
          </ResponsiveContainer>
        )}
      </section>

      <section className="card">
        <h3>Recent checks</h3>
        <table>
          <thead><tr><th>Time</th><th>Result</th><th>Code</th><th>Response</th><th>Details</th></tr></thead>
          <tbody>
            {rows.map((r, i) => (
              <tr key={i}>
                <td>{new Date(r.checkedAt).toLocaleString()}</td>
                <td><span className={`pill ${r.success ? "up" : "down"}`}>{r.success ? "Passed" : "Failed"}</span></td>
                <td>{r.statusCode ?? "–"}</td>
                <td>{r.responseMs} ms</td>
                <td className="muted">{r.error ?? ""}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </div>
  );
}
