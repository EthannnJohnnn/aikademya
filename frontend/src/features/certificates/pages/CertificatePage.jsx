import { Link } from "react-router";
import "./certificate-page.css";

// First milestone only. Do not infer eligibility from client-side progress or
// treat legacy certificate CRUD records as verified awards.
export default function CertificatePage() {
  return (
    <section className="account-section certificate-page" aria-labelledby="certificate-title">
      <header>
        <span className="eyebrow">YOUR LEARNING RECORD</span>
        <h1 id="certificate-title">Your certificate</h1>
        <p className="muted">A place to view and download your learning certificate when it becomes available.</p>
      </header>

      <section className="settings-card certificate-availability" aria-labelledby="certificate-availability-title">
        <span className="certificate-symbol" aria-hidden="true">☆</span>
        <div>
          <h2 id="certificate-availability-title">Certificates are not available yet</h2>
          <p>Certificate eligibility checks and downloads are coming soon.</p>
          <p className="muted">Your eligibility has not been checked. You can continue exploring your learning modules in the meantime.</p>
          <button className="primary-button" disabled aria-describedby="certificate-download-note">Download PDF</button>
          <p id="certificate-download-note" className="muted">Download will be available when a certificate has been issued to you.</p>
        </div>
      </section>

      <nav className="certificate-actions" aria-label="Continue learning">
        <Link to="/dashboard">Back to teacher dashboard</Link>
        <Link to="/modules">Browse learning modules</Link>
      </nav>
    </section>
  );
}
