import "@fontsource-variable/bricolage-grotesque";
import "@fontsource-variable/figtree";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { createBrowserRouter, Link, Outlet, RouterProvider } from "react-router";
import { ControlRoomPage } from "./pages/ControlRoomPage";
import { EventPage } from "./pages/EventPage";
import { EventsPage } from "./pages/EventsPage";
import { OrganizerGate } from "./pages/OrganizerGate";
import { OrganizerPage } from "./pages/OrganizerPage";
import { TicketPage } from "./pages/TicketPage";
import "./styles.css";

function Layout() {
  return (
    <>
      <header className="top">
        <Link to="/" className="brand"><span className="seat offered" aria-hidden="true" />OpenSeat</Link>
        <Link to="/organizer">Organizers</Link>
      </header>
      <main><Outlet /></main>
    </>
  );
}

const router = createBrowserRouter([
  {
    element: <Layout />,
    errorElement: <main><h1>Something broke</h1><p><a href="/">Back to events</a></p></main>,
    children: [
      { path: "/", element: <EventsPage /> },
      { path: "/events/:id", element: <EventPage /> },
      { path: "/t/:token", element: <TicketPage /> },
      {
        path: "/organizer",
        element: <OrganizerGate />,
        children: [
          { index: true, element: <OrganizerPage /> },
          { path: "events/:id", element: <ControlRoomPage /> },
        ],
      },
      { path: "*", element: <><h1>Page not found</h1><p><Link to="/">See upcoming events</Link></p></> },
    ],
  },
]);

createRoot(document.getElementById("root")!).render(
  <StrictMode><RouterProvider router={router} /></StrictMode>,
);
