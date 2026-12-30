import { useCallback, useState, type FormEvent } from "react";
import { Link, useParams } from "react-router";
import { api, type Activity, type Registration, type Status } from "../api";
import { formatTime, formatWhen } from "../format";
import { SeatMap } from "../SeatMap";
import { useLive } from "../useLive";

const STATUS: Record<Status, string> = {
  CONFIRMED: "Has a seat", OFFERED: "Seat on offer", WAITLISTED: "In line",
  CANCELLED: "Cancelled", EXPIRED: "Offer ran out",
};
const ORDER: Status[] = ["CONFIRMED", "OFFERED", "WAITLISTED", "EXPIRED", "CANCELLED"];
const ACTIVITY: Record<Activity["kind"], string> = {
  CONFIRMED: "got a seat", WAITLISTED: "joined the line", OFFERED: "was offered a seat",
  CLAIMED: "claimed their seat", CANCELLED: "cancelled", EXPIRED: "did not claim in time",
  CHECKED_IN: "checked in",
};

export function ControlRoomPage() {
  const { id = "" } = useParams();
  const { data, error, refresh } = useLive(useCallback(() => api.controlRoom(id), [id]), id);
  const [search, setSearch] = useState("");
  const [problem, setProblem] = useState("");

  if (error && !data) return <p role="alert">{error.message}</p>;
  if (!data) return <p>Loading event…</p>;
  const { event, roster, activity } = data;

  async function run(action: Promise<unknown>) {
    setProblem("");
    try {
      await action;
      await refresh();
    } catch (e) {
      setProblem((e as Error).message);
    }
  }
  function changeCapacity(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    void run(api.changeCapacity(id, Number(new FormData(e.currentTarget).get("capacity"))));
  }

  const query = search.trim().toLowerCase();
  const shown = roster
    .filter((r) => r.name.toLowerCase().includes(query) || r.email.toLowerCase().includes(query))
    .sort((a, b) => ORDER.indexOf(a.status) - ORDER.indexOf(b.status) || a.queueNo - b.queueNo);

  return (
    <>
      <p><Link to="/organizer">Your events</Link></p>
      <h1>{event.title}</h1>
      <p className="lede">{formatWhen(event.startsAt)}, {event.location}</p>
      <SeatMap event={event} legend />
      {problem && <p role="alert" className="error">{problem}</p>}
      <div className="columns wide-left">
        <section>
          <div className="row between">
            <h2>People</h2>
            <a href={`/api/organizer/events/${id}/roster.csv`} download>Download CSV</a>
          </div>
          <label>Find somebody
            <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} />
          </label>
          <div className="scroll">
            <table>
              <thead><tr><th>Name</th><th>Status</th><th>At the door</th></tr></thead>
              <tbody>
                {shown.map((r) => <Row key={r.id} person={r} onCheckIn={() => run(api.checkIn(r.id))} />)}
              </tbody>
            </table>
          </div>
          {shown.length === 0 && <p>{roster.length === 0 ? "Nobody has registered yet." : "Nobody matches that search."}</p>}
        </section>
        <section>
          <h2>Seats</h2>
          <form className="row" onSubmit={changeCapacity}>
            <label>Capacity
              <input key={event.capacity} name="capacity" type="number" min={1} max={5000} defaultValue={event.capacity} required />
            </label>
            <button className="quiet">Change</button>
          </form>
          <p className="muted">Extra seats are offered to the line straight away.</p>
          <p><strong>{event.checkedIn} of {event.confirmed}</strong> checked in</p>
          <h2>Activity</h2>
          <ol className="activity">
            {activity.map((a) => (
              <li key={a.id}><time dateTime={a.at}>{formatTime(a.at)}</time><span>{a.name} {ACTIVITY[a.kind]}</span></li>
            ))}
          </ol>
        </section>
      </div>
    </>
  );
}

function Row({ person, onCheckIn }: { person: Registration; onCheckIn: () => void }) {
  return (
    <tr className={person.status === "CANCELLED" || person.status === "EXPIRED" ? "gone" : ""}>
      <td>{person.name}<br /><span className="muted">{person.email}</span></td>
      <td>{STATUS[person.status]}{person.offerExpiresAt && ` until ${formatTime(person.offerExpiresAt)}`}</td>
      <td>
        {person.checkedInAt ? `In at ${formatTime(person.checkedInAt)}`
          : person.status === "CONFIRMED" && <button className="quiet" onClick={onCheckIn}>Check in</button>}
      </td>
    </tr>
  );
}
