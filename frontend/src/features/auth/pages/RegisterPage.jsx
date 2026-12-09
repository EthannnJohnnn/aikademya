import { useState } from "react";
import { Link } from "react-router";
import RegistrationForm from "../components/RegistrationForm";

export default function RegisterPage() {
  const [registeredEmail, setRegisteredEmail] = useState("");
  const registered = Boolean(registeredEmail);

  return (
    <div className="login-grid">
      <aside className="login-story" aria-label="About AIKademya">
        <span className="eyebrow">START YOUR AI LITERACY JOURNEY</span>
        <h1>Learn with clarity.<br /><span>Lead with AI.</span></h1>
        <p>
          Create your teacher account to take the AI literacy diagnostic, explore guided classroom
          modules, and earn completion certificates.
        </p>
        <div className="learning-art" aria-hidden="true">
          <span>AI</span>
          <div className="art-orbit" />
          <div className="art-dot" />
        </div>
        <div className="story-note">
          <span className="note-icon" aria-hidden="true">✦</span>
          <p>Structured, classroom-ready training.<br /><strong>Built for Philippine educators.</strong></p>
        </div>
      </aside>

      <section className="auth-card login-card" aria-labelledby="register-title">
        <span className="eyebrow">TEACHER REGISTRATION</span>
        <h1 id="register-title" className="register-heading">Create a teacher account</h1>
        {!registered && (
          <p className="muted">Enter your email and a secure password to get started.</p>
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
        <p className="login-footnote">A little learning. A lasting impact.</p>
      </section>
    </div>
  );
}
