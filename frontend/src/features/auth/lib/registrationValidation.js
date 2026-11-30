import { emailError } from "../../../lib/validation";

export function registrationErrors({ email, password, confirmation }) {
  const errors = {};
  const invalidEmail = emailError(email);
  if (invalidEmail) errors.email = invalidEmail;
  else if (email.trim().length > 254) errors.email = "Use an email address of up to 254 characters.";

  if (!password.trim() || password.length < 8) errors.password = "Use at least 8 characters.";
  else if (new TextEncoder().encode(password).length > 72) errors.password = "Password exceeds the 72-byte limit.";

  if (!confirmation) errors.confirmation = "Confirm your password.";
  else if (password !== confirmation) errors.confirmation = "Passwords must match.";
  return errors;
}
