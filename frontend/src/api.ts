import { useEffect, useRef } from "react";
import { Client } from "@stomp/stompjs";
import type { CheckResult, Monitor, Summary } from "./types";

const HOST = import.meta.env.VITE_API_HOST ?? "localhost:8080";

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`http://${HOST}${path}`, {
    headers: { "Content-Type": "application/json" },
    ...init,
  });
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
};

export interface LiveResult {
  monitorId: number;
  success: boolean;
  responseMs: number;
  checkedAt: string;
}

/** Subscribes to live check results pushed by the backend over WebSocket. */
export function useLive(onResult: (r: LiveResult) => void) {
  const handler = useRef(onResult);
  handler.current = onResult;

  useEffect(() => {
    const client = new Client({
      brokerURL: `ws://${HOST}/ws`,
      reconnectDelay: 3000,
      onConnect: () =>
        client.subscribe("/topic/results", (frame) => handler.current(JSON.parse(frame.body))),
    });
    client.activate();
    return () => {
      client.deactivate();
    };
  }, []);
}
