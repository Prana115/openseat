import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Outlet } from "react-router";
import { api } from "../api";

/** Shows the sign-in form until there is a session. The server enforces this; here it is only UI. */
export function OrganizerGate() {
  const [signedIn, setSignedIn] = useState<boolean>();
  const [problem, setProblem] = useState("");
  const check = useCallback(() => api.me().then((me) => setSignedIn(me.signedIn), (e: Error) => setProblem(e.message)), []);
  useEffect(() => void check(), [check]);

  async function signIn(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setProblem("");
    try {
      await api.signIn(String(new FormData(e.currentTarget).get("password")));
      await check(); // also picks up the fresh CSRF cookie
    } catch {
      setProblem("That password did not work. Try again.");
    }
  }

  if (signedIn) {
    return (
      <>
        <Outlet />
        <p className="signout"><button className="quiet" onClick={() => api.signOut().then(check)}>Sign out</button></p>
      </>
    );
  }
  if (signedIn === undefined) return problem ? <p role="alert">{problem}</p> : <p>Loading…</p>;
  return (
    <section className="panel narrow">
      <h1>Organizer sign-in</h1>
      <form onSubmit={signIn}>
        <label>Password<input name="password" type="password" autoComplete="current-password" required /></label>
        {problem && <p role="alert" className="error">{problem}</p>}
        <button>Sign in</button>
      </form>
    </section>
  );
}
