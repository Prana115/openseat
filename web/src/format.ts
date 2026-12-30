const when = new Intl.DateTimeFormat("en-CA", {
  weekday: "long", month: "long", day: "numeric", hour: "numeric", minute: "2-digit",
});
const time = new Intl.DateTimeFormat("en-CA", { hour: "numeric", minute: "2-digit" });

export const formatWhen = (iso: string) => when.format(new Date(iso));
export const formatTime = (iso: string) => time.format(new Date(iso));

/** "1 h 05 min", "4 min 09 s", or "0 s" once the moment has passed. */
export function formatCountdown(ms: number): string {
  const total = Math.max(0, Math.ceil(ms / 1000));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  const pad = (n: number) => String(n).padStart(2, "0");
  if (h > 0) return `${h} h ${pad(m)} min`;
  if (m > 0) return `${m} min ${pad(s)} s`;
  return `${s} s`;
}

export function formatDuration(minutes: number): string {
  if (minutes % 60 !== 0) return `${minutes} minutes`;
  return minutes === 60 ? "1 hour" : `${minutes / 60} hours`;
}
