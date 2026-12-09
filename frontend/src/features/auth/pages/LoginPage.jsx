import { useRef, useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router";
import useAuth from "../hooks/useAuth";
import { errorMessage } from "../../../lib/apiClient";
import { emailError } from "../../../lib/validation";
import { loginDestination } from "../lib/roleAccess";
import { ModuleIllustration } from "../../../components/ui/Visuals";

export default function LoginPage() {
  const { user, initialLoading, sessionError, login } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [visible, setVisible] = useState(false);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const emailInput = useRef(null);
  const passwordInput = useRef(null);
  const requested = location.state?.from;

  function handleEmailChange(event) {
    const value = event.target.value;
    setEmail(value);
    setErrors((current) => current.email === undefined ? current : { ...current, email: emailError(value) });
  }

  function handlePasswordChange(event) {
    const value = event.target.value;
    setPassword(value);
    setErrors((current) => current.password === undefined ? current : { ...current, password: value ? "" : "Password is required." });
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) return;
    const fields = { email: emailError(email), password: password ? "" : "Password is required." };
    setErrors(fields);
    setServerError("");
    if (fields.email || fields.password) {
      (fields.email ? emailInput : passwordInput).current?.focus();
      return;
    }
    setSubmitting(true);
    try {
      const authenticatedUser = await login({ email: email.trim(), password });
      navigate(loginDestination(authenticatedUser, requested), { replace: true });
    } catch (error) {
      setServerError(errorMessage(error, "login"));
    } finally {
      setPassword("");
      setSubmitting(false);
    }
  }

  if (initialLoading) return <p role="status">Checking your session…</p>;
  if (user) return <Navigate to={loginDestination(user, requested)} replace />;

  return (
    <div className="login-grid">
      <aside className="login-story" aria-label="About AIKademya">
        <div className="auth-hero-art" aria-hidden="true">
          <ModuleIllustration variant={0} />
        </div>
        <span className="eyebrow">AI literacy for Philippine educators</span>
        <h1>Teach with clarity.<br /><span>Use AI responsibly.</span></h1>
        <p>Practical diagnostics, structured classroom modules, and scenario practice built around real teaching decisions.</p>
        <ol className="auth-program-list" aria-label="Program steps">
          <li>
            <span className="auth-step-index is-sky">01</span>
            <div>
              <strong>Baseline diagnostic</strong>
              <span>Pinpoint strengths and priority AI competencies</span>
            </div>
          </li>
          <li>
            <span className="auth-step-index is-amber">02</span>
            <div>
              <strong>Guided classroom modules</strong>
              <span>Work through concise lessons and interactive scenarios</span>
            </div>
          </li>
          <li>
            <span className="auth-step-index is-emerald">03</span>
            <div>
              <strong>Verified certificates</strong>
              <span>Track school progress and download completion credentials</span>
            </div>
          </li>
        </ol>
      </aside>
      <section className="auth-card login-card" aria-labelledby="login-title">
        <span className="eyebrow">Account access</span>
        <h2 id="login-title">Sign in to AIKademya</h2>
        <p className="muted">Enter your registered email and password to continue</p>
        {(serverError || sessionError) && <div className="message message-error" role="alert">{serverError || sessionError}</div>}
        <form className="form" onSubmit={handleSubmit} noValidate aria-busy={submitting}>
          <div className="form-field">
            <label htmlFor="login-email">Email address</label>
            <input ref={emailInput} id="login-email" name="email" type="email" autoComplete="username" required value={email} onChange={handleEmailChange} disabled={submitting} aria-invalid={Boolean(errors.email)} aria-describedby={errors.email ? "email-error" : undefined} placeholder="you@school.edu.ph" />
            {errors.email && <span id="email-error" className="field-error">{errors.email}</span>}
          </div>
          <div className="form-field">
            <div className="field-heading"><label htmlFor="login-password">Password</label><Link to="/forgot-password">Forgot password?</Link></div>
            <div className="password-field">
              <input ref={passwordInput} id="login-password" name="password" type={visible ? "text" : "password"} autoComplete="current-password" required value={password} onChange={handlePasswordChange} disabled={submitting} aria-invalid={Boolean(errors.password)} aria-describedby={errors.password ? "password-error" : undefined} />
              <button type="button" className="password-toggle" onClick={() => setVisible(!visible)} aria-label={visible ? "Hide password" : "Show password"} aria-pressed={visible} aria-controls="login-password">{visible ? "Hide" : "Show"}</button>
            </div>
            {errors.password && <span id="password-error" className="field-error">{errors.password}</span>}
          </div>
          <button className="primary-button" disabled={submitting} type="submit">{submitting ? "Signing in…" : "Sign in"}<span aria-hidden="true"> →</span></button>
          <span className="sr-only" role="status">{submitting ? "Signing in. Please wait." : ""}</span>
        </form>
        <p className="signup-note">New to AIKademya? <Link to="/register">Create an account</Link></p>
      </section>
    </div>
  );
}
