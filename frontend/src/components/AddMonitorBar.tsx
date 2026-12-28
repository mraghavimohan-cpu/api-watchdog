import { FormEvent, useState } from "react";
import { Plus } from "lucide-react";
import { api } from "../api";

export default function AddMonitorBar({ onAdded }: { onAdded: () => void }) {
  const [url, setUrl] = useState("");
  const [interval, setIntervalSec] = useState(60);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError("");
    const full = /^https?:\/\//.test(url) ? url : `https://${url}`;
    try {
      setBusy(true);
      await api.create(new URL(full).hostname, full, interval);
      setUrl("");
      onAdded();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not add this monitor");
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="add-bar" onSubmit={submit}>
      <input
        value={url}
        onChange={(e) => setUrl(e.target.value)}
        placeholder="Enter a website or API URL, for example api.example.com/health"
        aria-label="URL to monitor"
        required
      />
      <select value={interval} onChange={(e) => setIntervalSec(Number(e.target.value))} aria-label="Check interval">
        <option value={30}>Every 30 seconds</option>
        <option value={60}>Every minute</option>
        <option value={300}>Every 5 minutes</option>
        <option value={600}>Every 10 minutes</option>
      </select>
      <button className="btn-primary" disabled={busy}>
        <Plus size={16} /> Start monitoring
      </button>
      {error && <p className="form-error" role="alert">{error}</p>}
    </form>
  );
}
