import { useEffect, useState } from "react";
import { api } from "../api";
import type { Incident } from "../types";

function formatDuration(seconds: number) {
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = seconds % 60;
  if (h > 0) return `${h}h ${m}m`;
  if (m > 0) return `${m}m ${s}s`;
  return `${s}s`;
}

export default function IncidentsPage({ refreshKey }: { refreshKey: number }) {
  const [rows, setRows] = useState<Incident[] | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api.incidents().then(setRows).catch((e: Error) => setError(e.message));
  }, [refreshKey]);

  return (
    <div>
      <h1>Incidents</h1>
      {error && <div className="banner" role="alert">{error}</div>}

      {rows && rows.length === 0 ? (
        <div className="empty">
          <h3>No incidents yet</h3>
          <p>When a monitor fails 3 checks in a row, the outage is listed here until it recovers.</p>
        </div>
      ) : (
        <section className="card flush">
          <table>
            <thead>
              <tr><th>Status</th><th>Monitor</th><th>Started</th><th>Duration</th><th>Reason</th></tr>
            </thead>
            <tbody>
              {(rows ?? []).map((i) => (
                <tr key={i.id} style={{ cursor: "default" }}>
                  <td>
                    <span className={`pill ${i.ongoing ? "down" : "up"}`}>{i.ongoing ? "Ongoing" : "Resolved"}</span>
                  </td>
                  <td>
                    <div className="m-name">{i.monitorName}</div>
                    <div className="muted">{i.monitorUrl}</div>
                  </td>
                  <td>{new Date(i.startedAt).toLocaleString()}</td>
                  <td>{formatDuration(i.durationSeconds)}{i.ongoing ? " so far" : ""}</td>
                  <td className="muted">{i.reason ?? ""}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}
    </div>
  );
}