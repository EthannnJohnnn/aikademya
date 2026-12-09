import { useState } from "react";
import { Link } from "react-router";
import { ModuleIllustration } from "../../../components/ui/Visuals";
import RegistrationForm from "../components/RegistrationForm";

export default function RegisterPage() {
  const [registeredEmail, setRegisteredEmail] = useState("");
  const registered = Boolean(registeredEmail);

  return (
    <div className="login-grid">
      <aside className="login-story" aria-label="About AIKademya">
        <div className="auth-hero-art" aria-hidden="true">
          <ModuleIllustration variant={2} />
        </div>
        <span className="eyebrow">Teacher onboarding</span>
        <h1>Structured AI training<br /><span>for everyday classrooms.</span></h1>
        <p>
          Create a teacher account to take the baseline diagnostic, follow a personalized module
          sequence, and earn verified completion certificates.
        </p>
        <ol className="auth-program-list" aria-label="Program steps">
          <li>
            <span className="auth-step-index is-sky">01</span>
            <div>
              <strong>Baseline diagnostic</strong>
              <span>Identify current AI literacy across core competencies</span>
            </div>
          </li>
          <li>
            <span className="auth-step-index is-amber">02</span>
            <div>
              <strong>Personalized pathway</strong>
              <span>Focus first on modules matched to your classroom goals</span>
            </div>
          </li>
          <li>
            <span className="auth-step-index is-emerald">03</span>
            <div>
              <strong>Verified certificates</strong>
              <span>Export completion records once your modules are finished</span>
            </div>
          </li>
        </ol>
      </aside>

      <section className="auth-card login-card" aria-labelledby="register-title">
        <span className="eyebrow">Teacher registration</span>
        <h1 id="register-title" className="register-heading">Create a teacher account</h1>
        {!registered && (
          <p className="muted">Enter your email address and choose a password</p>
        )}

        {registered ? (
          <div className="register-success-box" role="status">
            <p className="message message-success">
              Your account is ready. Sign in to continue.
            </p>
            <p className="muted">
              Registered as <strong>{registeredEmail}</strong>. Sign in with your new credentials
              to access your Teacher Dashboard.
            </p>
            <Link className="primary-button register-signin-cta" to="/login">
              Continue to sign in <span aria-hidden="true">→</span>
            </Link>
          </div>
        ) : (
          <RegistrationForm onSuccess={email => setRegisteredEmail(email || "your account")} />
        )}

        <p className="signup-note">
          Already have an account? <Link to="/login">Back to sign in</Link>
        </p>
      </section>
    </div>
  );
}
