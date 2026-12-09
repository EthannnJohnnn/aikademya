import { useRef, useState } from "react";
import { registrationErrors } from "../lib/registrationValidation";
import { register } from "../api/sessionApi";
import { errorMessage } from "../../../lib/apiClient";

export default function RegistrationForm({ onSuccess }) {
  const [values, setValues] = useState({ email: "", password: "", confirmation: "" });
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmation, setShowConfirmation] = useState(false);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const emailRef = useRef(null);
  const passwordRef = useRef(null);
  const confirmationRef = useRef(null);

  const hasMinLength = values.password.trim().length > 0 && values.password.length >= 8;
  const passwordsMatch = values.confirmation.length > 0 && values.password === values.confirmation;

  function updateField(name, nextValue) {
    const nextValues = { ...values, [name]: nextValue };
    setValues(nextValues);
    if (errors[name] !== undefined || (name === "password" && errors.confirmation !== undefined)) {
      const nextProblems = registrationErrors(nextValues);
      setErrors(current => ({
        ...current,
        [name]: nextProblems[name] || undefined,
        ...(name === "password" && current.confirmation !== undefined
          ? { confirmation: nextProblems.confirmation || undefined }
          : {}),
      }));
    }
  }

  async function submit(event) {
    event.preventDefault();
    if (submitting) return;
    const problems = registrationErrors(values);
    setErrors(problems);
    setServerError("");
    const [firstInvalid] = Object.keys(problems);
    if (firstInvalid) {
      const refs = { email: emailRef, password: passwordRef, confirmation: confirmationRef };
      refs[firstInvalid]?.current?.focus();
      return;
    }
    setSubmitting(true);
    try {
      await register(values);
      onSuccess(values.email.trim());
    } catch (error) {
      setServerError(errorMessage(error, "register"));
      setSubmitting(false);
    }
  }

  return (
    <form className="form" onSubmit={submit} aria-busy={submitting} noValidate>
      {serverError && <div role="alert" className="message message-error">{serverError}</div>}

      <div className="form-field">
        <label htmlFor="register-email">Email address</label>
        <input
          ref={emailRef}
          id="register-email"
          name="email"
          type="email"
          autoComplete="username"
          placeholder="you@example.com"
          required
          value={values.email}
          disabled={submitting}
          aria-invalid={Boolean(errors.email)}
          aria-describedby={errors.email ? "email-error" : undefined}
          onChange={event => updateField("email", event.target.value)}
        />
        {errors.email && <span className="field-error" id="email-error" role="alert">{errors.email}</span>}
      </div>

      <div className="form-field">
        <label htmlFor="register-password">Password</label>
        <div className="password-field">
          <input
            ref={passwordRef}
            id="register-password"
            name="password"
            type={showPassword ? "text" : "password"}
            autoComplete="new-password"
            required
            value={values.password}
            disabled={submitting}
            aria-invalid={Boolean(errors.password)}
            aria-describedby={errors.password ? "password-error" : "password-hint"}
            onChange={event => updateField("password", event.target.value)}
          />
          <button
            type="button"
            className="password-toggle"
            disabled={submitting}
            aria-label={showPassword ? "Hide password" : "Show password"}
            aria-pressed={showPassword}
            aria-controls="register-password"
            onClick={() => setShowPassword(value => !value)}
          >
            {showPassword ? "Hide" : "Show"}
          </button>
        </div>
        <small id="password-hint" className="muted">Use at least 8 characters.</small>
        {errors.password && <span className="field-error" id="password-error" role="alert">{errors.password}</span>}
      </div>

      <div className="form-field">
        <label htmlFor="register-confirmation">Confirm password</label>
        <div className="password-field">
          <input
            ref={confirmationRef}
            id="register-confirmation"
            name="confirmation"
            type={showConfirmation ? "text" : "password"}
            autoComplete="new-password"
            required
            value={values.confirmation}
            disabled={submitting}
            aria-invalid={Boolean(errors.confirmation)}
            aria-describedby={errors.confirmation ? "confirmation-error" : undefined}
            onChange={event => updateField("confirmation", event.target.value)}
          />
          <button
            type="button"
            className="password-toggle"
            disabled={submitting}
            aria-label={showConfirmation ? "Hide confirm password" : "Show confirm password"}
            aria-pressed={showConfirmation}
            aria-controls="register-confirmation"
            onClick={() => setShowConfirmation(value => !value)}
          >
            {showConfirmation ? "Hide" : "Show"}
          </button>
        </div>
        {errors.confirmation && (
          <span className="field-error" id="confirmation-error" role="alert">{errors.confirmation}</span>
        )}
      </div>

      {(values.password.length > 0 || values.confirmation.length > 0) && (
        <ul className="register-checklist" aria-label="Password requirements">
          <li className={hasMinLength ? "is-met" : ""}>
            <span aria-hidden="true">{hasMinLength ? "✓" : "○"}</span> At least 8 characters
          </li>
          <li className={passwordsMatch ? "is-met" : ""}>
            <span aria-hidden="true">{passwordsMatch ? "✓" : "○"}</span> Passwords match
          </li>
        </ul>
      )}

      <button type="submit" className="primary-button" disabled={submitting}>
        {submitting ? "Creating account…" : "Create account"}
      </button>
    </form>
  );
}
