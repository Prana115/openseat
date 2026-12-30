export type Status = "CONFIRMED" | "WAITLISTED" | "OFFERED" | "CANCELLED" | "EXPIRED";

export interface EventSummary {
  id: string;
  title: string;
  description: string;
  location: string;
  startsAt: string;
  capacity: number;
  offerMinutes: number;
  confirmed: number;
  offered: number;
  waitlisted: number;
  checkedIn: number;
}

export interface Ticket {
  token: string;
  name: string;
  status: Status;
  placeInLine: number | null;
  offerExpiresAt: string | null;
  checkedIn: boolean;
  event: EventSummary;
}

export interface Registration {
  id: string;
  queueNo: number;
  name: string;
  email: string;
  status: Status;
  offerExpiresAt: string | null;
  checkedInAt: string | null;
}

export interface Activity {
  id: number;
  name: string;
  kind: Status | "CLAIMED" | "CHECKED_IN";
  at: string;
}

export interface ControlRoom {
  event: EventSummary;
  roster: Registration[];
  activity: Activity[];
}

export interface NewEvent {
  title: string;
  description: string;
  location: string;
  startsAt: string;
  capacity: number;
  offerMinutes: number;
}

export class ApiError extends Error {
  constructor(readonly status: number, message: string) {
    super(message);
  }
}

/** Spring Security sets this cookie and expects it back as a header on organizer requests. */
function csrfToken(): string {
  return decodeURIComponent(/(?:^|; )XSRF-TOKEN=([^;]*)/.exec(document.cookie)?.[1] ?? "");
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const isForm = body instanceof URLSearchParams;
  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers: {
        ...(method !== "GET" && { "X-XSRF-TOKEN": csrfToken() }),
        ...(body !== undefined && !isForm && { "Content-Type": "application/json" }),
      },
      body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, "Could not reach the server. Check your connection and try again.");
  }
  if (!response.ok) {
    const problem = (await response.json().catch(() => null)) as { detail?: string } | null;
    throw new ApiError(response.status, problem?.detail ?? "Something went wrong. Try again.");
  }
  return (response.status === 204 ? undefined : await response.json()) as T;
}

export const api = {
  events: () => request<EventSummary[]>("GET", "/events"),
  event: (id: string) => request<EventSummary>("GET", `/events/${id}`),
  register: (id: string, name: string, email: string) =>
    request<Ticket>("POST", `/events/${id}/registrations`, { name, email }),
  ticket: (token: string) => request<Ticket>("GET", `/registrations/${token}`),
  accept: (token: string) => request<Ticket>("POST", `/registrations/${token}/accept`),
  cancel: (token: string) => request<Ticket>("POST", `/registrations/${token}/cancel`),

  me: () => request<{ signedIn: boolean }>("GET", "/auth/me"),
  signIn: (password: string) =>
    request<void>("POST", "/auth/login", new URLSearchParams({ username: "organizer", password })),
  signOut: () => request<void>("POST", "/auth/logout"),

  allEvents: () => request<EventSummary[]>("GET", "/organizer/events"),
  create: (event: NewEvent) => request<EventSummary>("POST", "/organizer/events", event),
  controlRoom: (id: string) => request<ControlRoom>("GET", `/organizer/events/${id}`),
  changeCapacity: (id: string, capacity: number) =>
    request<EventSummary>("PATCH", `/organizer/events/${id}/capacity`, { capacity }),
  checkIn: (id: string) => request<Registration>("POST", `/organizer/registrations/${id}/check-in`),
};
