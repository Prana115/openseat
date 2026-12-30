import { useCallback, useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import { api, type Ticket } from "../api";
import { formatCountdown, formatDuration, formatTime, formatWhen } from "../format";
import { useLive } from "../useLive";

export function TicketPage() {
  const { token = "" } = useParams();
  const load = useCallback(() => api.ticket(token), [token]);
  const [eventId, setEventId] = useState<string>();
  const { data: ticket, error, refresh, setData } = useLive(load, eventId);
  const [problem, setProblem] = useState("");
  const [busy, setBusy] = useState(false);
  const [confirming, setConfirming] = useState(false);

  useEffect(() => setEventId(ticket?.event.id), [ticket]);

  async function act(action: (token: string) => Promise<Ticket>) {
    setBusy(true);
    setProblem("");
    try {
      setData(await action(token));
    } catch (e) {
      setProblem((e as Error).message);
      await refresh();
    } finally {
      setBusy(false);
      setConfirming(false);
    }
  }

  if (error && !ticket) {
    return <><h1>We could not open this ticket</h1><p>{error.message} Check that you copied the whole link.</p></>;
  }
  if (!ticket) return <p>Loading your ticket…</p>;

  const { event, status } = ticket;
  const live = status === "CONFIRMED" || status === "OFFERED" || status === "WAITLISTED";
  const cancelLabel = { CONFIRMED: "Give up my seat", OFFERED: "Pass on this seat", WAITLISTED: "Leave the line" };

  return (
    <article className={`ticket ${status.toLowerCase()}`}>
      <div className="ticket-main" aria-live="polite">
        <Headline ticket={ticket} onExpire={refresh} />
        {status === "OFFERED" && (
          <button disabled={busy} onClick={() => act(api.accept)}>Claim my seat</button>
        )}
        {problem && <p role="alert" className="error">{problem}</p>}
      </div>
      <div className="ticket-stub">
        <h2>{event.title}</h2>
        <p>{formatWhen(event.startsAt)}<br />{event.location}</p>
        <p className="muted">Registered as {ticket.name}</p>
        {status === "CONFIRMED" && !ticket.checkedIn && (
          <p><a href={`/api/registrations/${token}/calendar.ics`} download="event.ics">Add to calendar</a></p>
        )}
        {live && !ticket.checkedIn && (confirming ? (
          <p className="row">
            <button className="danger" disabled={busy} onClick={() => act(api.cancel)}>
              {cancelLabel[status as keyof typeof cancelLabel]}
            </button>
            <button className="quiet" onClick={() => setConfirming(false)}>Keep it</button>
          </p>
        ) : (
          <button className="quiet" onClick={() => setConfirming(true)}>
            {cancelLabel[status as keyof typeof cancelLabel]}
          </button>
        ))}
        {!live && <p><Link to={`/events/${event.id}`}>Register again</Link></p>}
      </div>
    </article>
  );
}

function Headline({ ticket, onExpire }: { ticket: Ticket; onExpire: () => void }) {
  if (ticket.checkedIn) return <><h1>You are checked in</h1><p>Enjoy the event.</p></>;
  switch (ticket.status) {
    case "CONFIRMED":
      return <><h1>You have a seat</h1><p>Plans changed? Give it up below and it goes to the next person in line.</p></>;
    case "WAITLISTED":
      return (
        <>
          <h1>{ticket.placeInLine === 1 ? "You are next in line" : `You are number ${ticket.placeInLine} in line`}</h1>
          <p>We email you when a seat is yours to claim. You will have {formatDuration(ticket.event.offerMinutes)} to
            claim it. This page updates by itself.</p>
        </>
      );
    case "OFFERED":
      return (
        <>
          <h1>A seat is yours to claim</h1>
          <p>Held for you until {formatTime(ticket.offerExpiresAt!)}<br /><Countdown until={ticket.offerExpiresAt!} onEnd={onExpire} /></p>
        </>
      );
    case "EXPIRED":
      return <><h1>This offer ran out</h1><p>The seat went to the next person. You can register again to rejoin the line.</p></>;
    case "CANCELLED":
      return <><h1>Your registration is cancelled</h1><p>Thanks for freeing up the seat.</p></>;
  }
}

function Countdown({ until, onEnd }: { until: string; onEnd: () => void }) {
  const [left, setLeft] = useState(() => Date.parse(until) - Date.now());
  useEffect(() => {
    const timer = setInterval(() => {
      const ms = Date.parse(until) - Date.now();
      setLeft(ms);
      if (ms <= 0) {
        clearInterval(timer);
        onEnd();
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [until, onEnd]);
  // Hidden from the live region, or a screen reader would read it out every second.
  return <strong className="countdown" aria-hidden="true">{formatCountdown(left)} left</strong>;
}
