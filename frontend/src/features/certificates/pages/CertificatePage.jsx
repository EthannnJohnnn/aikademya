import { useEffect, useState } from "react";
import { Link } from "react-router";
import useAuth from "../../auth/hooks/useAuth";
import { certificateError, getCertificates, getCertificatePdf, issueCertificate } from "../api/certificateApi";
import "./certificate-page.css";

export function CertificateCard({ item, defaultRecipientName = "" }) {
  const [certificate, setCertificate] = useState(item.certificate);
  const [name, setName] = useState(defaultRecipientName);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  async function issue(event) {
    event.preventDefault();
    if (busy) return;
    if (!name.trim()) { setError("Enter the name to appear on your certificate."); return; }
    setBusy(true); setError("");
    try { setCertificate(await issueCertificate(item.moduleId, name.trim())); }
    catch (failure) { setError(certificateError(failure)); }
    finally { setBusy(false); }
  }
  async function download() {
    if (busy) return;
    setBusy(true); setError("");
    try {
      const blob = await getCertificatePdf(certificate.certificateId);
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url; link.download = `certificate-${certificate.verificationCode}.pdf`;
      document.body.appendChild(link); link.click(); link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (failure) { setError(certificateError(failure)); }
    finally { setBusy(false); }
  }
  const needsDiagnostic = typeof item.reason === "string" && /diagnostic/i.test(item.reason);
  const stateClass = certificate ? "is-issued" : item.eligible ? "is-eligible" : "is-locked";
  return (
    <article className={`settings-card certificate-award ${stateClass}`} aria-busy={busy}>
      <span className="eyebrow">{certificate ? "ISSUED CERTIFICATE" : item.eligible ? "READY TO REQUEST" : "LOCKED · NOT ELIGIBLE YET"}</span>
      <h2>{certificate?.trainingTitle || item.moduleTitle}</h2>
      {certificate ? <>
        <dl className="certificate-details">
          <div><dt>Recipient</dt><dd>{certificate.recipientName}</dd></div>
          <div><dt>Issued (UTC)</dt><dd><time dateTime={certificate.issuedAt}>{certificate.issuedAt.slice(0, 10)}</time></dd></div>
          <div><dt>Certificate ID</dt><dd>{certificate.verificationCode}</dd></div>
        </dl>
        <p>The saved details remain the same on every download.</p>
        <button className="primary-button" onClick={download} disabled={busy}>{busy ? "Preparing PDF…" : "Download PDF"}</button>
      </> : item.eligible ? <form className="form" onSubmit={issue}>
        <p>{item.reason}</p>
        <label className="form-field" htmlFor={`recipient-${item.moduleId}`}>
          Full recipient name
          <input id={`recipient-${item.moduleId}`} value={name} onChange={event => setName(event.target.value)}
            required maxLength={120} autoComplete="name" disabled={busy} aria-describedby={`name-note-${item.moduleId}`} />
        </label>
        <p className="muted" id={`name-note-${item.moduleId}`}>Check your spelling. Your name and the module title will be saved permanently when you request this certificate.</p>
        <button className="primary-button" disabled={busy}>{busy ? "Issuing certificate…" : "Issue certificate"}</button>
      </form> : (
        <div className="certificate-locked-box">
          <p className="certificate-locked-reason">{item.reason}</p>
          <div className="certificate-locked-actions">
            {item.moduleId != null ? (
              <Link className="secondary-button" to={`/modules/${encodeURIComponent(item.moduleId)}`}>
                Continue module
              </Link>
            ) : null}
            {needsDiagnostic ? (
              <Link className="primary-button" to="/diagnostic">
                Take diagnostic
              </Link>
            ) : null}
          </div>
        </div>
      )}
      {error && <p className="message message-error" role="alert">{error}</p>}
    </article>
  );
}

export function CertificateResults({ state, retry, defaultRecipientName = "" }) {
  if (state.loading) return <p role="status">Checking your certificates and recorded progress…</p>;
  if (state.error) return <div className="settings-card"><p role="alert" className="message message-error">{state.error}</p>
    <button className="primary-button" onClick={retry}>Try again</button></div>;
  if (!state.items.length) return <section className="settings-card"><h2>No tracked modules yet</h2>
    <p>Complete a module and record its progress to become eligible for a module certificate.</p>
    <Link to="/modules">Browse learning modules</Link></section>;
  return <div className="certificate-list">{state.items.map(item => <CertificateCard key={item.moduleId} item={item} defaultRecipientName={defaultRecipientName} />)}</div>;
}

function CertificateLoader({ retry, defaultRecipientName }) {
  const [state, setState] = useState({ loading: true, items: [], error: "" });
  useEffect(() => {
    const controller = new AbortController();
    getCertificates(controller.signal).then(items => {
      if (!controller.signal.aborted) {
        if (!Array.isArray(items)) throw new Error("Invalid certificate list");
        setState({ loading: false, items, error: "" });
      }
    }).catch(error => {
      if (!controller.signal.aborted) setState({ loading: false, items: [], error: certificateError(error) });
    });
    return () => controller.abort();
  }, []);
  return <CertificateResults state={state} retry={retry} defaultRecipientName={defaultRecipientName} />;
}

export default function CertificatePage() {
  const { user } = useAuth();
  const [revision, setRevision] = useState(0);
  const refresh = () => setRevision(value => value + 1);
  return (
    <section className="account-section certificate-page" aria-labelledby="certificate-title">
      <header>
        <span className="eyebrow">YOUR LEARNING RECORD</span><h1 id="certificate-title">Your certificates</h1>
        <p className="muted">One certificate for each module recorded as Completed. Certificates use self-reported progress; they do not verify assessment scores or independently assessed proficiency.</p>
        <button className="secondary-button" onClick={refresh}>Refresh certificates</button>
      </header>
      <CertificateLoader key={`${user.userId}-${revision}`} retry={refresh} defaultRecipientName={user?.fullName || ""} />
      <nav className="certificate-actions" aria-label="Continue learning">
        <Link to="/dashboard">Back to teacher dashboard</Link><Link to="/modules">Browse learning modules</Link>
      </nav>
    </section>
  );
}
