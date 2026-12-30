import type { EventSummary } from "./api";

export type SeatKind = "confirmed" | "offered" | "open" | "waiting";

/** Above this many squares the map stops being readable, so the page shows numbers only. */
export const MAX_SEATS_DRAWN = 200;

export function seatMap(e: Pick<EventSummary, "capacity" | "confirmed" | "offered" | "waitlisted">): SeatKind[] {
  const open = Math.max(0, e.capacity - e.confirmed - e.offered);
  return [
    ...Array<SeatKind>(e.confirmed).fill("confirmed"),
    ...Array<SeatKind>(e.offered).fill("offered"),
    ...Array<SeatKind>(open).fill("open"),
    ...Array<SeatKind>(e.waitlisted).fill("waiting"),
  ];
}

/** What somebody deciding whether to sign up needs to know, in one line. */
export function availability(e: Pick<EventSummary, "capacity" | "confirmed" | "offered" | "waitlisted">): string {
  const open = e.capacity - e.confirmed - e.offered;
  if (open > 0 && e.waitlisted === 0) return open === 1 ? "1 seat left" : `${open} seats left`;
  return e.waitlisted === 0 ? "Full, you would be first in line" : `Full, ${e.waitlisted} in line`;
}
