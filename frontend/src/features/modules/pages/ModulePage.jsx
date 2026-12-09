import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import { getModule, getModules } from "../api/moduleApi";
import { getTeacherProgress } from "../../progress/api/teacherProgressApi";
import { BookOpenIcon } from "../../../components/ui/Icons";
import { ModuleIllustration } from "../../../components/ui/Visuals";
import ModuleCard from "../components/ModuleCard";
import LessonViewer from "../components/LessonViewer";
import useAuth from "../../auth/hooks/useAuth";
import "./modules.css";

const STATUS_FILTERS = [
  { id: "ALL", label: "All status" },
  { id: "NOT_STARTED", label: "Not started" },
  { id: "IN_PROGRESS", label: "In progress" },
  { id: "COMPLETED", label: "Completed" },
];

function ModuleContent({ id }) {
  const [result, setResult] = useState({});
  const [progressByModule, setProgressByModule] = useState({});
  const [attempt, setAttempt] = useState(0);
  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");

  useEffect(() => {
    const controller = new AbortController();
    const pending = id ? getModule(id, controller.signal) : getModules(controller.signal);
    pending.then(data => {
      if (!controller.signal.aborted) setResult({ data });
    }).catch(error => {
      if (!controller.signal.aborted) setResult({ error });
    });

    if (!id) {
      getTeacherProgress({ signal: controller.signal })
        .then(progress => {
          if (controller.signal.aborted) return;
          const map = {};
          for (const row of progress.modules || []) {
            map[row.moduleId] = row.status;
          }
          setProgressByModule(map);
        })
        .catch(() => {
          // Best-effort enrichment; module catalog still works if progress is unavailable.
        });
    }

    return () => controller.abort();
  }, [id, attempt]);

  if (result.error) {
    if (id && result.error.status === 404) {
      return (
        <div className="settings-card module-state-card" role="status">
          <h1>Module not found</h1>
          <p className="muted">This learning module may have been removed or is no longer available.</p>
          <Link className="secondary-button module-state-link" to="/modules">Return to module catalog</Link>
        </div>
      );
    }
    return (
      <div className="settings-card module-state-card" role="alert">
        <p className="message message-error module-state-error">Unable to load module information.</p>
        <button className="secondary-button" type="button" onClick={() => {
          setResult({});
          setAttempt(value => value + 1);
        }}>Try again</button>
      </div>
    );
  }
  if (!result.data) {
    return (
      <div className="settings-card module-state-card" role="status">
        <p className="muted">Loading module information…</p>
      </div>
    );
  }
  if (id) {
    return (
      <div className="module-detail-stack">
        <article className="settings-card module-hero">
          <div className="module-hero-body">
            <div className="module-hero-badges">
              <span className="module-hero-chip is-cobalt">Learning module</span>
              <span className="module-hero-chip">Self-paced</span>
            </div>
            <h1>{result.data.title}</h1>
            <p className="module-description">{result.data.description?.trim() || "No description available."}</p>
          </div>
          <div className="module-hero-art" aria-hidden="true">
            <ModuleIllustration variant={result.data.id ?? id} />
          </div>
        </article>
        <LessonViewer moduleId={id} />
      </div>
    );
  }
  if (!result.data.length) {
    return (
      <div className="settings-card module-state-card">
        <p className="muted">No modules are available yet.</p>
      </div>
    );
  }

  const modules = [...result.data].sort((a, b) => a.title.localeCompare(b.title) || a.id - b.id);
  const inProgressModules = modules.filter(mod => progressByModule[mod.id] === "IN_PROGRESS");
  const normalizedQuery = query.trim().toLowerCase();
  const filteredModules = modules.filter(mod => {
    const status = progressByModule[mod.id] || "NOT_STARTED";
    if (statusFilter !== "ALL" && status !== statusFilter) return false;
    if (!normalizedQuery) return true;
    return (mod.title || "").toLowerCase().includes(normalizedQuery)
      || (mod.description || "").toLowerCase().includes(normalizedQuery);
  });

  return (
    <div className="module-catalog-body">
      {/* Trenning-style Continue Learning horizontal cards */}
      {inProgressModules.length > 0 && !normalizedQuery && statusFilter === "ALL" && (
        <section className="continue-learning-section" aria-labelledby="continue-learning-heading">
          <div className="catalog-section-heading">
            <h2 id="continue-learning-heading">Continue learning</h2>
            <span className="catalog-count-chip">{inProgressModules.length}</span>
          </div>
          <div className="continue-learning-grid">
            {inProgressModules.slice(0, 2).map(mod => (
              <article key={mod.id} className="continue-card">
                <div className="continue-card-main">
                  <div className="continue-card-thumb">
                    <ModuleIllustration variant={mod.id} />
                    <span className="module-banner-badge">In progress</span>
                  </div>
                  <div className="continue-card-body">
                    <div className="module-card-type">
                      <span className="module-type-icon" aria-hidden="true">
                        <BookOpenIcon size={13} />
                      </span>
                      <span>Learning module</span>
                    </div>
                    <h3>
                      <Link to={`/modules/${mod.id}`}>{mod.title}</Link>
                    </h3>
                    <div className="continue-card-bar-row">
                      <div className="continue-bar-wrap">
                        <span className="continue-bar-label">Active progress</span>
                        <div className="continue-bar-track" aria-hidden="true">
                          <span className="continue-bar-fill" style={{ width: "55%" }} />
                        </div>
                      </div>
                      <Link className="secondary-button continue-card-btn" to={`/modules/${mod.id}`}>
                        Continue
                      </Link>
                    </div>
                  </div>
                </div>
                <div className="continue-card-footer">
                  <span>Pick up where you left off in</span>{" "}
                  <Link to={`/modules/${mod.id}`}>module lessons & scenarios →</Link>
                </div>
              </article>
            ))}
          </div>
        </section>
      )}

      <div className="catalog-section-heading">
        <h2>All materials</h2>
        <span className="catalog-count-chip">{modules.length}</span>
      </div>

      <div className="module-catalog-toolbar">
        <div className="module-filter-group" role="group" aria-label="Filter modules by progress">
          {STATUS_FILTERS.map(filter => (
            <button
              key={filter.id}
              type="button"
              className={`module-filter-pill${statusFilter === filter.id ? " is-active" : ""}`}
              aria-pressed={statusFilter === filter.id}
              onClick={() => setStatusFilter(filter.id)}
            >
              {filter.label}
            </button>
          ))}
        </div>

        <div className="module-search-field">
          <label htmlFor="module-catalog-search" className="sr-only">Search learning modules</label>
          <input
            id="module-catalog-search"
            type="search"
            placeholder="Search modules…"
            value={query}
            onChange={event => setQuery(event.target.value)}
          />
        </div>
      </div>

      <p className="muted module-catalog-count" aria-live="polite">
        Showing {filteredModules.length} of {modules.length}{" "}
        {modules.length === 1 ? "module" : "modules"}
      </p>

      {filteredModules.length === 0 ? (
        <div className="settings-card module-state-card">
          <p className="muted">No learning modules match your current search or filter.</p>
          <button
            type="button"
            className="secondary-button"
            onClick={() => {
              setQuery("");
              setStatusFilter("ALL");
            }}
          >
            Clear filters
          </button>
        </div>
      ) : (
        <div className="module-grid">
          {filteredModules.map(module => (
            <ModuleCard
              key={module.id}
              module={module}
              status={progressByModule[module.id] || "NOT_STARTED"}
            />
          ))}
        </div>
      )}
    </div>
  );
}

export default function ModulePage() {
  const { moduleId } = useParams();
  const { user } = useAuth();
  return <section className="account-section module-page">
    {moduleId ? (
      <div className="module-breadcrumb">
        <Link className="module-back-link" to="/modules">
          <span aria-hidden="true">←</span> Back to module catalog
        </Link>
      </div>
    ) : (
      <header className="module-catalog-header">
        <span className="eyebrow">Learning modules</span>
        <h1>Module catalog</h1>
        <p className="muted">
          Explore self-paced AI literacy modules, practice realistic classroom scenarios, and track
          your progress toward completion certificates.
        </p>
      </header>
    )}
    <ModuleContent key={`${user.userId}/${moduleId || "catalog"}`} id={moduleId} />
  </section>;
}
