import { useState } from "react";
import { Link } from "react-router";
import RegistrationForm from "../components/RegistrationForm";

export default function RegisterPage() {
  const [registered, setRegistered] = useState(false);
  return (
    <section className="auth-card login-card" aria-labelledby="register-title">
      <h1 id="register-title">Create a teacher account</h1>
      {registered
        ? <p className="message message-success" role="status">Your account is ready. Sign in to continue.</p>
        : <RegistrationForm onSuccess={() => setRegistered(true)} />}
      <p className="signup-note"><Link to="/login">Back to sign in</Link></p>
    </section>
  );
}
