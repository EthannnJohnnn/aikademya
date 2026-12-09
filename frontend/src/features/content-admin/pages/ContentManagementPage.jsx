import { useEffect, useState } from "react";
import { contentAdminError, listAdminModules } from "../api/contentAdminApi";
import ModulesLessonsTab from "../components/ModulesLessonsTab";
import ScenariosTab from "../components/ScenariosTab";
import CompetencyMappingsTab from "../components/CompetencyMappingsTab";
import DiagnosticsTab from "../components/DiagnosticsTab";
import "./content-management.css";

const TABS = [
  { id: "modules", label: "Modules & Lessons" },
  { id: "scenarios", label: "Interactive Scenarios" },
  { id: "competencies", label: "Competency Mappings" },
  { id: "diagnostics", label: "Diagnostics" },
];

export default function ContentManagementPage() {
  const [activeTab, setActiveTab] = useState("modules");
  const [selectedModuleId, setSelectedModuleId] = useState(null);
  const [selectedLessonId, setSelectedLessonId] = useState(null);
  const [attempt, setAttempt] = useState(0);
  const [modulesState, setModulesState] = useState({
    status: "loading",
    items: [],
    error: "",
  });
  const [feedback, setFeedback] = useState(null);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    listAdminModules(controller.signal)
      .then(items => {
        if (active) setModulesState({ status: "ready", items, error: "" });
      })
      .catch(error => {
        if (active && error.name !== "AbortError") {
          setModulesState({
            status: "error",
            items: [],
            error: contentAdminError(error, "load"),
          });
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [attempt]);

  function handleTabChange(nextTab) {
    setActiveTab(nextTab);
    setFeedback(null);
  }

  function handleRetry() {
    setFeedback(null);
    setModulesState({ status: "loading", items: [], error: "" });
    setAttempt(value => value + 1);
  }

  function handleFeedback(kind, text) {
    setFeedback({ kind, text });
  }

  function handleModulesChanged(nextModules) {
    setModulesState({ status: "ready", items: nextModules, error: "" });
  }

  function handleOpenLessonScenarios(moduleId, lessonId) {
    setSelectedModuleId(moduleId);
    setSelectedLessonId(lessonId);
    setFeedback(null);
    setActiveTab("scenarios");
  }

  return (
    <div className="content-admin-page">
      <header className="content-admin-header">
        <div>
          <span className="eyebrow">Administrator content studio</span>
          <h1>Learning content management</h1>
          <p className="muted">
            Create, organize, and update AIKademya learning modules, lessons, interactive scenarios,
            competency mappings, and diagnostic assessments.
          </p>
        </div>
        <button
          type="button"
          className="secondary-button"
          disabled={modulesState.status === "loading"}
          onClick={handleRetry}
        >
          Refresh content
        </button>
      </header>

      {feedback && (
        <div
          className={`message ${feedback.kind === "error" ? "message-error" : "message-success"} content-admin-banner`}
          role={feedback.kind === "error" ? "alert" : "status"}
        >
          <span>{feedback.text}</span>
          <button
            type="button"
            className="admin-banner-dismiss"
            aria-label="Dismiss notification"
            onClick={() => setFeedback(null)}
          >
            Dismiss
          </button>
        </div>
      )}

      <div className="admin-tabs" role="tablist" aria-label="Content management sections">
        {TABS.map(tab => {
          const isSelected = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              id={`tab-${tab.id}`}
              type="button"
              role="tab"
              aria-selected={isSelected}
              aria-controls={`panel-${tab.id}`}
              className={`admin-tab-button${isSelected ? " is-active" : ""}`}
              onClick={() => handleTabChange(tab.id)}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {modulesState.status === "loading" ? (
        <section className="settings-card admin-state-card" role="status" aria-busy="true">
          <h2>Loading learning content</h2>
          <p className="muted">Fetching modules, lessons, and content configuration…</p>
        </section>
      ) : modulesState.status === "error" ? (
        <section className="settings-card admin-state-card" role="alert">
          <h2>We couldn’t load learning content</h2>
          <p className="message message-error">{modulesState.error}</p>
          <button type="button" className="primary-button" onClick={handleRetry}>
            Try again
          </button>
        </section>
      ) : (
        <div
          id={`panel-${activeTab}`}
          role="tabpanel"
          aria-labelledby={`tab-${activeTab}`}
          className="admin-tabpanel"
        >
          {activeTab === "modules" && (
            <ModulesLessonsTab
              modules={modulesState.items}
              selectedModuleId={selectedModuleId}
              onSelectModule={moduleId => {
                setSelectedModuleId(moduleId);
                setSelectedLessonId(null);
              }}
              onOpenScenarios={handleOpenLessonScenarios}
              onModulesChanged={handleModulesChanged}
              onFeedback={handleFeedback}
            />
          )}
          {activeTab === "scenarios" && (
            <ScenariosTab
              modules={modulesState.items}
              selectedModuleId={selectedModuleId}
              selectedLessonId={selectedLessonId}
              onSelectModule={moduleId => {
                setSelectedModuleId(moduleId);
                setSelectedLessonId(null);
              }}
              onSelectLesson={setSelectedLessonId}
              onFeedback={handleFeedback}
            />
          )}
          {activeTab === "competencies" && (
            <CompetencyMappingsTab
              modules={modulesState.items}
              onFeedback={handleFeedback}
            />
          )}
          {activeTab === "diagnostics" && (
            <DiagnosticsTab onFeedback={handleFeedback} />
          )}
        </div>
      )}
    </div>
  );
}
