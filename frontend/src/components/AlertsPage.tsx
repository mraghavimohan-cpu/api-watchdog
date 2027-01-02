import { FormEvent, useCallback, useEffect, useState } from "react";
import { Send, Trash2 } from "lucide-react";
import { api } from "../api";
import type { AlertChannel } from "../types";

type Note = { ok: boolean; text: string };

export default function AlertsPage() {
  const [channels, setChannels] = useState<AlertChannel[]>([]);
  const [type, setType] = useState<"TELEGRAM" | "EMAIL">("TELEGRAM");
  const [destination, setDestination] = useState("");
  const [error, setError] = useState("");
  const [notes, setNotes] = useState<Record<number, Note>>({});
  const [busyId, setBusyId] = useState<number | null>(null);

  const load = useCallback(() => {
    api.alerts().then(setChannels).catch((e: Error) => setError(e.message));
  }, []);

  useEffect(load, [load]);

  async function add(e: FormEvent) {
    e.preventDefault();
    setError("");
    try {
      await api.addAlert(type, destination);
      setDestination("");
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not add this channel");
    }
  }

  async function test(c: AlertChannel) {
    setBusyId(c.id);
    try {
      await api.testAlert(c.id);
      setNotes((n) => ({ ...n, [c.id]: { ok: true, text: "Test sent. Check your " + (c.type === "EMAIL" ? "inbox." : "Telegram.") } }));
    } catch (err) {
      setNotes((n) => ({ ...n, [c.id]: { ok: false, text: err instanceof Error ? err.message : "Could not send" } }));
    } finally {
      setBusyId(null);
    }
  }

  async function remove(c: AlertChannel) {
    await api.removeAlert(c.id);
    load();
  }

  return (
    <div>
      <h1>Alert channels</h1>

      <section className="card">
        <h3>Add a channel</h3>
        <form className="add-bar" onSubmit={add}>
          <select value={type} onChange={(e) => setType(e.target.value as "TELEGRAM" | "EMAIL")} aria-label="Channel type">
            <option value="TELEGRAM">Telegram</option>
            <option value="EMAIL">Email</option>
          </select>
          <input
            value={destination}
            onChange={(e) => setDestination(e.target.value)}
            placeholder={type === "TELEGRAM" ? "Your Telegram chat ID, for example 123456789" : "you@example.com"}
            aria-label="Destination"
            required
          />
          <button className="btn-primary">Add channel</button>
          {error && <p className="form-error" role="alert">{error}</p>}
        </form>
        <ol className="help">
          <li>Telegram: open @BotFather, create a bot and start the backend with its token in <code>TELEGRAM_BOT_TOKEN</code>.</li>
          <li>Send any message to your new bot, then open <code>https://api.telegram.org/bot&lt;TOKEN&gt;/getUpdates</code> and copy the number after <code>"chat":{"{"}"id":</code>.</li>
          <li>Press <strong>Send test</strong> after adding a channel to check that it works.</li>
        </ol>
      </section>

      <section className="card flush">
        {channels.length === 0 ? (
          <div className="empty">
            <h3>No channels yet</h3>
            <p>Add one above to get alerts when a monitor goes down or recovers.</p>
          </div>
        ) : (
          <table>
            <thead>
              <tr><th>Type</th><th>Destination</th><th>Test result</th><th aria-label="Actions" /></tr>
            </thead>
            <tbody>
              {channels.map((c) => (
                <tr key={c.id} style={{ cursor: "default" }}>
                  <td><span className="pill unknown">{c.type === "EMAIL" ? "Email" : "Telegram"}</span></td>
                  <td>{c.destination}</td>
                  <td>
                    {notes[c.id] && (
                      <span className={notes[c.id].ok ? "note-ok" : "note-bad"}>{notes[c.id].text}</span>
                    )}
                  </td>
                  <td className="actions">
                    <button className="btn-secondary" disabled={busyId === c.id} onClick={() => test(c)}>
                      <Send size={14} /> {busyId === c.id ? "Sending…" : "Send test"}
                    </button>
                    <button className="icon-btn" title="Delete" onClick={() => remove(c)}>
                      <Trash2 size={16} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </div>
  );
}