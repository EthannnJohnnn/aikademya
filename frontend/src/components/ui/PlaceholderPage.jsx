import { Link } from "react-router";

export default function PlaceholderPage({ title }) {
  return (
    <section className="auth-card login-card" aria-labelledby="placeholder-title">
      <span className="eyebrow">ACCOUNT RECOVERY</span>
      <h1 id="placeholder-title" className="register-heading">{title}</h1>
      <p className="muted">
        This feature is under development. Self-service email recovery is not enabled yet.
      </p>
      <p className="muted">
        If you need help regaining access to your account, contact your school administrator.
      </p>
      <div className="placeholder-actions">
        <Link className="primary-button register-signin-cta" to="/login">
          Back to sign in
        </Link>
      </div>
    </section>
  );
}
