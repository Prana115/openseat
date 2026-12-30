import { useCallback, useState, type FormEvent } from "react";
import { useNavigate, useParams } from "react-router";
import { api } from "../api";
import { formatDuration, formatWhen } from "../format";
import { SeatMap } from "../SeatMap";
import { availability } from "../seats";
import { useLive } from "../useLive";

export function EventPage() {
  const { id = "" } = useParams();
  const navigate = useNavigate();
  const { data: event, error } = useLive(useCallback(() => api.event(id), [id]), id);
  const [problem, setProblem] = useState("");
  const [busy, setBusy] = useState(false);

  async function register(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setBusy(true);
    setProblem("");
    try {
      const ticket = await api.register(id, String(form.get("name")), String(form.get("email")));
      await navigate(`/t/${ticket.token}`);
    } catch (e) {
      setProblem((e as Error).message);
      setBusy(false);
    }
  }

  if (error && !event) return <p role="alert">{error.message}</p>;
  if (!event) return <p>Loading event…</p>;
  const full = event.waitlisted > 0 || event.confirmed + event.offered >= event.capacity;
  const started = new Date(event.startsAt) <= new Date();

  return (
    <div className="columns">
      <section>
        <h1>{event.title}</h1>
        <p className="lede">{formatWhen(event.startsAt)}<br />{event.location}</p>
        <p>{event.description}</p>
        <SeatMap event={event} legend />
      </section>
      <section className="panel" aria-labelledby="signup">
        <h2 id="signup">{started ? "Registration has closed" : full ? "Join the waitlist" : "Save your seat"}</h2>
        {!started && (
          <>
            <p><strong>{availability(event)}</strong></p>
            {full && (
              <p>When a seat opens, it is held for the next person in line for {formatDuration(event.offerMinutes)}.
                We email you when it is your turn.</p>
            )}
            <form onSubmit={register}>
              <label>Name<input name="name" autoComplete="name" required maxLength={100} /></label>
              <label>Email<input name="email" type="email" autoComplete="email" required maxLength={254} /></label>
              {problem && <p role="alert" className="error">{problem}</p>}
              <button disabled={busy}>{full ? "Join the waitlist" : "Save my seat"}</button>
            </form>
          </>
        )}
      </section>
    </div>
  );
}
