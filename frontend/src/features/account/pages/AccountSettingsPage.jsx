import { useEffect, useRef, useState } from "react";
import * as accountApi from "../api/accountApi";
import useAuth from "../../auth/hooks/useAuth";
import { ApiError, errorMessage } from "../../../lib/apiClient";
import { emailError } from "../../../lib/validation";

function passwordErrorMessage(error) {
  if (error.status === 422) return "Your current password is incorrect.";
  if (error.status === 409) return "Choose a new password that is different from your current password.";
  if (error.status === 400) return "New password must be at least 8 characters and at most 72 bytes.";
  return errorMessage(error);
}

export default function AccountSettingsPage() {
  const { user, refreshUser } = useAuth();
  const [attempt, setAttempt] = useState(0);
  const requestKey = `${user.userId}:${attempt}`;
  const [loadState, setLoadState] = useState({ key: null, account: null, error: "" });
  const [email, setEmail] = useState(null);
  const [fullName, setFullName] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState("");
  const [success, setSuccess] = useState("");
  const [fieldError, setFieldError] = useState("");
  const [nameError, setNameError] = useState("");
  const emailInput = useRef(null);

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showCurrent, setShowCurrent] = useState(false);
  const [showNew, setShowNew] = useState(false);
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordError, setPasswordError] = useState("");
  const [passwordSuccess, setPasswordSuccess] = useState("");

  useEffect(() => {
    const controller = new AbortController();
    accountApi.getMe({ signal: controller.signal })
      .then((value) => {
        if (!value || typeof value.email !== "string" || value.userId !== user.userId) {
          throw new ApiError("The backend returned unexpected account information.", { code: "INVALID_RESPONSE" });
        }
        if (!controller.signal.aborted) {
          setLoadState({ key: requestKey, account: value, error: "" });
          setEmail(value.email);
          setFullName(value.fullName || "");
        }
      })
      .catch(async (failure) => {
        if (controller.signal.aborted) return;
        setLoadState({ key: requestKey, account: null, error: errorMessage(failure) });
        if (failure.status === 401) { try { await refreshUser(); } catch { /* The provider clears an expired session. */ } }
      });
    return () => controller.abort();
  }, [requestKey, user.userId, refreshUser]);

  const loading = loadState.key !== requestKey;
  const account = loading ? null : loadState.account;
  const error = saveError || (loading ? "" : loadState.error);
  const emailValue = email ?? account?.email ?? user.email ?? "";
  const fullNameValue = fullName ?? account?.fullName ?? user.fullName ?? "";

  async function handleSave(event) {
    event.preventDefault();
    if (saving || !account) return;
    const validation = emailError(emailValue);
    const trimmedName = fullNameValue.trim();
    const invalidName = trimmedName.length > 120 ? "Full name must be 120 characters or fewer." : "";
    setFieldError(validation);
    setNameError(invalidName);
    setSaveError("");
    setSuccess("");
    if (validation) { emailInput.current?.focus(); return; }
    if (invalidName) return;
    setSaving(true);
    let saved = false;
    try {
      await accountApi.updateMe({ email: emailValue.trim(), fullName: trimmedName });
      saved = true;
      const updatedUser = await refreshUser();
      setLoadState({ key: requestKey, account: updatedUser, error: "" });
      setEmail(updatedUser.email);
      setFullName(updatedUser.fullName || "");
      setSuccess("Your account details have been updated.");
    } catch (failure) {
      setSaveError(saved
        ? "Your changes were saved, but we couldn’t refresh your session. Reload the page to confirm your account information."
        : errorMessage(failure));
      if (!saved && failure.status === 401) { try { await refreshUser(); } catch { /* Session verification handles expiration. */ } }
    } finally {
      setSaving(false);
    }
  }

  async function handlePasswordChange(event) {
    event.preventDefault();
    if (passwordSaving || !account) return;
    setPasswordError("");
    setPasswordSuccess("");
    if (!currentPassword) {
      setPasswordError("Enter your current password.");
      return;
    }
    if (!newPassword.trim() || newPassword.length < 8) {
      setPasswordError("New password must be at least 8 characters.");
      return;
    }
    if (new TextEncoder().encode(newPassword).length > 72) {
      setPasswordError("New password exceeds the 72-byte limit.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setPasswordError("New password and confirmation must match.");
      return;
    }
    setPasswordSaving(true);
    try {
      await accountApi.changePassword({ currentPassword, newPassword });
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      setShowCurrent(false);
      setShowNew(false);
      setPasswordSuccess("Your password has been updated. Use your new password the next time you sign in.");
    } catch (failure) {
      setPasswordError(passwordErrorMessage(failure));
      if (failure.status === 401) { try { await refreshUser(); } catch { /* Session verification handles expiration. */ } }
    } finally {
      setPasswordSaving(false);
    }
  }

  const info = account || user;
  const roles = Array.isArray(info.roles) ? info.roles : [];
  const schoolLabel = info.schoolName
    ? info.schoolName
    : info.schoolId == null
      ? "No school assigned"
      : `School ID: ${info.schoolId}`;

  return (
    <section className="account-section" aria-labelledby="account-title">
      <span className="eyebrow">Your AIKademya account</span>
      <h1 id="account-title">Account settings</h1>
      <p className="muted">Keep your profile details and password up to date.</p>
      <div className="account-grid">
        <div className="account-main-column">
          <section className="settings-card" aria-labelledby="profile-title">
            <h2 id="profile-title">Personal information</h2>
            <p className="muted">Manage your display name and the email address associated with your account.</p>
            {loading && <p role="status">Loading account information…</p>}
            {error && <div className="message message-error" role="alert">{error}</div>}
            {!loading && !account && (
              <button type="button" className="secondary-button" onClick={() => { setSaveError(""); setAttempt(attempt + 1); }}>
                Retry loading account
              </button>
            )}
            {success && <div className="message message-success" role="status">{success}</div>}
            <form className="form" noValidate onSubmit={handleSave} aria-busy={saving || loading}>
              <div className="form-field">
                <label htmlFor="account-full-name">Full name</label>
                <input
                  id="account-full-name"
                  name="fullName"
                  type="text"
                  autoComplete="name"
                  maxLength={120}
                  placeholder="e.g. Maria Santos"
                  value={fullNameValue}
                  onChange={(event) => { setFullName(event.target.value); setSuccess(""); }}
                  disabled={loading || saving || !account}
                  aria-invalid={Boolean(nameError)}
                  aria-describedby="account-full-name-hint"
                />
                <span className="muted" id="account-full-name-hint" style={{ fontSize: "12.5px" }}>
                  Shown in your dashboard greeting and pre-filled when issuing certificates.
                </span>
                {nameError && <span className="field-error">{nameError}</span>}
              </div>

              <div className="form-field">
                <label htmlFor="account-email">Email address</label>
                <input
                  ref={emailInput}
                  id="account-email"
                  name="email"
                  type="email"
                  autoComplete="email"
                  required
                  value={emailValue}
                  onChange={(event) => { setEmail(event.target.value); setSuccess(""); }}
                  disabled={loading || saving || !account}
                  aria-invalid={Boolean(fieldError)}
                  aria-describedby={fieldError ? "account-email-error" : undefined}
                />
                {fieldError && <span className="field-error" id="account-email-error">{fieldError}</span>}
              </div>
              <button type="submit" className="primary-button" disabled={loading || saving || !account}>
                {saving ? "Saving…" : "Save Changes"}
              </button>
            </form>
          </section>

          <section className="settings-card" aria-labelledby="security-title">
            <h2 id="security-title">Change password</h2>
            <p className="muted">Update your password to keep your educator account secure.</p>
            {passwordError && <div className="message message-error" role="alert">{passwordError}</div>}
            {passwordSuccess && <div className="message message-success" role="status">{passwordSuccess}</div>}
            <form className="form" noValidate onSubmit={handlePasswordChange} aria-busy={passwordSaving || loading}>
              <div className="form-field">
                <label htmlFor="current-password">Current password</label>
                <div className="password-field">
                  <input
                    id="current-password"
                    name="currentPassword"
                    type={showCurrent ? "text" : "password"}
                    autoComplete="current-password"
                    required
                    value={currentPassword}
                    onChange={(event) => { setCurrentPassword(event.target.value); setPasswordSuccess(""); }}
                    disabled={loading || passwordSaving || !account}
                  />
                  <button
                    type="button"
                    className="password-toggle"
                    onClick={() => setShowCurrent((value) => !value)}
                    aria-label={showCurrent ? "Hide current password" : "Show current password"}
                    disabled={loading || passwordSaving || !account}
                  >
                    {showCurrent ? "Hide" : "Show"}
                  </button>
                </div>
              </div>

              <div className="form-field">
                <label htmlFor="new-password">New password</label>
                <div className="password-field">
                  <input
                    id="new-password"
                    name="newPassword"
                    type={showNew ? "text" : "password"}
                    autoComplete="new-password"
                    required
                    minLength={8}
                    maxLength={72}
                    value={newPassword}
                    onChange={(event) => { setNewPassword(event.target.value); setPasswordSuccess(""); }}
                    disabled={loading || passwordSaving || !account}
                  />
                  <button
                    type="button"
                    className="password-toggle"
                    onClick={() => setShowNew((value) => !value)}
                    aria-label={showNew ? "Hide new password" : "Show new password"}
                    disabled={loading || passwordSaving || !account}
                  >
                    {showNew ? "Hide" : "Show"}
                  </button>
                </div>
              </div>

              <div className="form-field">
                <label htmlFor="confirm-new-password">Confirm new password</label>
                <input
                  id="confirm-new-password"
                  name="confirmPassword"
                  type={showNew ? "text" : "password"}
                  autoComplete="new-password"
                  required
                  value={confirmPassword}
                  onChange={(event) => { setConfirmPassword(event.target.value); setPasswordSuccess(""); }}
                  disabled={loading || passwordSaving || !account}
                />
              </div>

              <button type="submit" className="primary-button" disabled={loading || passwordSaving || !account}>
                {passwordSaving ? "Updating…" : "Update Password"}
              </button>
            </form>
          </section>
        </div>

        <aside className="settings-card assignment-card" aria-labelledby="assignment-title">
          <h2 id="assignment-title">Your assignment</h2>
          <p className="muted">School and role assignments are managed by your administrator.</p>
          <dl>
            <dt>School assignment</dt>
            <dd>{schoolLabel}</dd>
            {info.divisionName ? (
              <>
                <dt>Division</dt>
                <dd>{info.divisionName}</dd>
              </>
            ) : null}
            <dt>Assigned roles</dt>
            <dd>
              <div className="role-list">
                {roles.length
                  ? roles.map((role, index) => (
                    <span className="role-badge" key={index}>
                      {typeof role === "string" ? role : role?.roleName || role?.name || "Assigned role"}
                    </span>
                  ))
                  : "No roles assigned"}
              </div>
            </dd>
          </dl>
        </aside>
      </div>
    </section>
  );
}
