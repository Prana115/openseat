import type { EventSummary } from "./api";
import { MAX_SEATS_DRAWN, seatMap } from "./seats";

const LABELS = { confirmed: "taken", offered: "on offer", open: "open", waiting: "in line" };

/** The room as squares. Decorative for screen readers, which get the same facts from the legend. */
export function SeatMap({ event, legend = false }: { event: EventSummary; legend?: boolean }) {
  const seats = seatMap(event);
  const counts = {
    confirmed: event.confirmed,
    offered: event.offered,
    open: Math.max(0, event.capacity - event.confirmed - event.offered),
    waiting: event.waitlisted,
  };
  return (
    <div>
      {seats.length <= MAX_SEATS_DRAWN && (
        <div className="seats" aria-hidden="true">
          {seats.map((kind, i) => (
            <span key={i} className={`seat ${kind}`} />
          ))}
        </div>
      )}
      {legend && (
        <ul className="legend">
          {(Object.keys(LABELS) as (keyof typeof LABELS)[]).map((kind) => (
            <li key={kind}>
              <span className={`seat ${kind}`} aria-hidden="true" />
              {counts[kind]} {LABELS[kind]}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
