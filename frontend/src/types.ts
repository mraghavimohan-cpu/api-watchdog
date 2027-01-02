export type Status = "UNKNOWN" | "UP" | "DOWN";

export interface Monitor {
  id: number;
  name: string;
  url: string;
  status: Status;
  active: boolean;
  intervalSeconds: number;
  uptime24h: number;
  lastResponseMs: number | null;
  lastCheckedAt: string | null;
  recent: number[];
}

export interface CheckResult {
  checkedAt: string;
  statusCode: number | null;
  responseMs: number;
  success: boolean;
  error: string | null;
}

export interface Summary {
  total: number;
  up: number;
  down: number;
  uptime24h: number;
  avgResponseMs: number;
}
export interface AlertChannel {
  id: number;
  type: "TELEGRAM" | "EMAIL";
  destination: string;
  createdAt: string;
}

export interface Incident {
  id: number;
  monitorId: number;
  monitorName: string;
  monitorUrl: string;
  startedAt: string;
  resolvedAt: string | null;
  durationSeconds: number;
  reason: string | null;
  ongoing: boolean;
}
