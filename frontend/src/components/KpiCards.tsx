import type { Summary } from "../types";

export default function KpiCards({ s }: { s: Summary | null }) {
  const cards = [
    { label: "Monitors", value: s ? s.total : "–" },
    { label: "Up", value: s ? s.up : "–", tone: "good" },
    { label: "Down", value: s ? s.down : "–", tone: s && s.down > 0 ? "bad" : "" },
    { label: "Uptime, last 24 hours", value: s ? `${s.uptime24h}%` : "–" },
    { label: "Average response", value: s ? `${s.avgResponseMs} ms` : "–" },
  ];
  return (
    <section className="kpis">
      {cards.map((c) => (
        <div className="kpi" key={c.label}>
          <span className="kpi-label">{c.label}</span>
          <strong className={`kpi-value ${c.tone ?? ""}`}>{c.value}</strong>
        </div>
      ))}
    </section>
  );
}
