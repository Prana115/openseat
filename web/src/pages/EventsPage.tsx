import { Link } from "react-router";
import { api } from "../api";
import { formatWhen } from "../format";
import { SeatMap } from "../SeatMap";
import { availability } from "../seats";
import { useLive } from "../useLive";

export function EventsPage() {
  const { data: events, error } = useLive(api.events, undefined);
  if (error) return <p role="alert">{error.message}</p>;
  if (!events) return <p>Loading events…</p>;
  return (
    <>
      <h1>Upcoming events</h1>
      <p className="lede">Full is not the end. Join the line and the next free seat is offered to you.</p>
      {events.length === 0 && <p>Nothing is scheduled right now. Check back soon.</p>}
      <ul className="event-list">
        {events.map((e) => (
          <li key={e.id}>
            <div>
              <h2><Link to={`/events/${e.id}`}>{e.title}</Link></h2>
              <p className="muted">{formatWhen(e.startsAt)}<br />{e.location}</p>
              <p><strong>{availability(e)}</strong></p>
            </div>
            <SeatMap event={e} />
          </li>
        ))}
      </ul>
    </>
  );
}
