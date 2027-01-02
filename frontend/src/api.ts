import { useEffect, useRef } from "react";
import { Client } from "@stomp/stompjs";
import type { AlertChannel, CheckResult, Incident, Monitor, Summary } from "./types";

const HOST = import.meta.env.VITE_API_HOST ?? "localhost:8080";
const SESSION_KEY = "watchdog.session";

export interface Session {
  token: string;
  email: string;
  userId: number;
}

export const session = {
  get(): Session | null {
    try {
      const raw = localStorage.getItem(SESSION_KEY);
      return raw ? (JSON.parse(raw) as Session) : null;
    } catch {
      return null;
    }
  },
  set(s: Session) {
    localStorage.setItem(SESSION_KEY, JSON.stringify(s));
  },
  clear() {
    localStorage.removeItem(SESSION_KEY);
  },
};

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const s = session.get();
  const res = await fetch(`http://${HOST}${path}`, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      ...(s ? { Authorization: `Bearer ${s.token}` } : {}),
      ...init?.headers,
    },
  });

  if (res.status === 401 && s) {
    // Token expired or invalid: sign out everywhere in the app.
    session.clear();
    window.dispatchEvent(new Event("watchdog:logout"));
    throw new Error("Your session expired. Please sign in again.");
  }
  if (!res.ok) {
    let message = "Something went wrong";
    try {
      message = (await res.json()).message ?? message;
    } catch {
      /* keep default */
    }
    throw new Error(message);
  }
  return res.status === 204 ? (undefined as T) : res.json();
}

export const api = {
  login: (email: string, password: string) =>
    request<Session>("/api/auth/login", { method: "POST", body: JSON.stringify({ email, password }) }),
  register: (email: string, password: string) =>
    request<Session>("/api/auth/register", { method: "POST", body: JSON.stringify({ email, password }) }),

  monitors: () => request<Monitor[]>("/api/monitors"),
  summary: () => request<Summary>("/api/summary"),
  results: (id: number) => request<CheckResult[]>(`/api/monitors/${id}/results`),
  create: (name: string, url: string, intervalSeconds: number) =>
    request<Monitor>("/api/monitors", {
      method: "POST",
      body: JSON.stringify({ name, url, intervalSeconds, expectedStatus: 200 }),
    }),
  toggle: (id: number) => request<Monitor>(`/api/monitors/${id}/toggle`, { method: "PATCH" }),
  remove: (id: number) => request<void>(`/api/monitors/${id}`, { method: "DELETE" }),
  alerts: () => request<AlertChannel[]>("/api/alerts"),
  addAlert: (type: string, destination: string) =>
    request<AlertChannel>("/api/alerts", { method: "POST", body: JSON.stringify({ type, destination }) }),
  removeAlert: (id: number) => request<void>(`/api/alerts/${id}`, { method: "DELETE" }),
  testAlert: (id: number) => request<void>(`/api/alerts/${id}/test`, { method: "POST" }),
  incidents: () => request<Incident[]>("/api/incidents"),
};

export interface LiveResult {
  monitorId: number;
  success: boolean;
  responseMs: number;
  checkedAt: string;
}

/** Subscribes to this user's live check results pushed by the backend over WebSocket. */
export function useLive(userId: number | null, onResult: (r: LiveResult) => void) {
  const handler = useRef(onResult);
  handler.current = onResult;

  useEffect(() => {
    if (userId == null) return;
    const client = new Client({
      brokerURL: `ws://${HOST}/ws`,
      reconnectDelay: 3000,
      onConnect: () =>
        client.subscribe(`/topic/results/${userId}`, (frame) => handler.current(JSON.parse(frame.body))),
    });
    client.activate();
    return () => {
      client.deactivate();
    };
  }, [userId]);
}