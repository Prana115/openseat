import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import { api } from "../api";
import { formatWhen } from "../format";
import { useLive } from "../useLive";

export function OrganizerPage() {
  const { data: events, error } = useLive(api.allEvents, undefined);
  const navigate = useNavigate();
  const [problem, setProblem] = useState("");

  async function create(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    const text = (name: string) => String(form.get(name));
    try {
      const event = await api.create({
        title: text("title"),
        description: text("description"),
        location: text("location"),
        startsAt: new Date(text("startsAt")).toISOString(),
        capacity: Number(text("capacity")),
        offerMinutes: Number(text("offerMinutes")),
      });
      await navigate(`/organizer/events/${event.id}`);
    } catch (e) {
      setProblem((e as Error).message);
    }
  }

  return (
    <div className="columns">
      <section>
        <h1>Your events</h1>
        {error && <p role="alert">{error.message}</p>}
        {events?.length === 0 && <p>No events yet. Create the first one here.</p>}
        <ul className="plain-list">
          {events?.map((e) => (
            <li key={e.id}>
              <Link to={`/organizer/events/${e.id}`}>{e.title}</Link>
              <span className="muted">{formatWhen(e.startsAt)}</span>
              <span>{e.confirmed} of {e.capacity} seats taken{e.waitlisted > 0 && `, ${e.waitlisted} in line`}</span>
            </li>
          ))}
        </ul>
      </section>
      <section className="panel">
        <h2>New event</h2>
        <form onSubmit={create}>
          <label>Title<input name="title" required maxLength={120} /></label>
          <label>Description<textarea name="description" rows={3} maxLength={2000} /></label>
          <label>Location<input name="location" required maxLength={120} /></label>
          <label>Starts<input name="startsAt" type="datetime-local" required /></label>
          <label>Seats<input name="capacity" type="number" min={1} max={5000} defaultValue={30} required /></label>
          <label>Time to claim an offered seat
            <select name="offerMinutes" defaultValue="120">
              <option value="30">30 minutes</option>
              <option value="120">2 hours</option>
              <option value="720">12 hours</option>
              <option value="1440">1 day</option>
            </select>
          </label>
          {problem && <p role="alert" className="error">{problem}</p>}
          <button>Create event</button>
        </form>
      </section>
    </div>
  );
}
