import { useState } from "react";
import { registrationErrors } from "../lib/registrationValidation";
import { register } from "../api/sessionApi";
import { errorMessage } from "../../../lib/apiClient";

const fields = [
  { name: "email", label: "Email address", type: "email", autoComplete: "username" },
  { name: "password", label: "Password", type: "password", autoComplete: "new-password" },
  { name: "confirmation", label: "Confirm password", type: "password", autoComplete: "new-password" },
];

export default function RegistrationForm({ onSuccess }) {
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  async function submit(event) {
    event.preventDefault();
    if (submitting) return;
    const form = event.currentTarget;
    const values = Object.fromEntries(new FormData(form));
    const problems = registrationErrors(values);
    setErrors(problems);
    setServerError("");
    const [firstInvalid] = Object.keys(problems);
    if (firstInvalid) {
      form.elements.namedItem(firstInvalid).focus();
      return;
    }
    setSubmitting(true);
    try {
      await register(values);
      onSuccess();
    } catch (error) {
      setServerError(errorMessage(error, "register"));
      setSubmitting(false);
    }
  }

  return (
    <form className="form" onSubmit={submit} aria-busy={submitting} noValidate>
      {serverError && <div role="alert" className="message message-error">{serverError}</div>}
      {fields.map(({ name, label, type, autoComplete }) => (
        <div className="form-field" key={name}>
          <label htmlFor={`register-${name}`}>{label}</label>
          <input id={`register-${name}`} name={name} type={type} autoComplete={autoComplete} required
            disabled={submitting} aria-invalid={Boolean(errors[name])}
            aria-describedby={errors[name] ? `${name}-error` : name === "password" ? "password-hint" : undefined} />
          {name === "password" && <small id="password-hint">Use at least 8 characters, up to 72 bytes.</small>}
          {errors[name] && <span className="field-error" id={`${name}-error`}>{errors[name]}</span>}
        </div>
      ))}
      <button type="submit" className="primary-button" disabled={submitting}>
        {submitting ? "Creating account…" : "Create account"}
      </button>
    </form>
  );
}
