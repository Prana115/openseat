import { useCallback, useEffect, useState } from "react";
import { ApiError } from "./api";

/**
 * Loads data, and loads it again whenever the server says the event changed. The server only
 * sends "something changed", so permissions are checked in one place: the normal request.
 */
export function useLive<T>(load: () => Promise<T>, eventId: string | undefined) {
  const [data, setData] = useState<T>();
  const [error, setError] = useState<ApiError>();

  const refresh = useCallback(async () => {
    try {
      setData(await load());
      setError(undefined);
    } catch (e) {
      setError(e as ApiError);
    }
  }, [load]);

  useEffect(() => void refresh(), [refresh]);

  useEffect(() => {
    if (!eventId) return;
    const source = new EventSource(`/api/events/${eventId}/live`);
    source.addEventListener("changed", () => void refresh());
    // EventSource reconnects by itself; catch up on anything missed while it was away.
    let dropped = false;
    source.onerror = () => (dropped = true);
    source.onopen = () => {
      if (dropped) void refresh();
      dropped = false;
    };
    return () => source.close();
  }, [eventId, refresh]);

  return { data, error, refresh, setData };
}
