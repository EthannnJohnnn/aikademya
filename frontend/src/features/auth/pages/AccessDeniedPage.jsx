import { Link } from "react-router";
import useAuth from "../hooks/useAuth";
import { homeFor } from "../lib/roleAccess";

export default function AccessDeniedPage() {
  const { user } = useAuth();
  const home = homeFor(user);
  return (
    <section className="account-section" aria-labelledby="access-denied-title">
      <h1 id="access-denied-title">Access denied</h1>
      <p>Your assigned roles do not allow access to this page.</p>
      {home === "/access-denied"
        ? <p>Contact your school administrator to check your role assignment. You can also log out and sign in with another account.</p>
        : <Link to={home}>Return to your dashboard</Link>}
    </section>
  );
}
