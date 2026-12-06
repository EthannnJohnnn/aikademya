import { Fragment, useState } from "react";
import { completion, progressStatus, schoolSummary, visibleTeachers } from "../lib/schoolProgress";

const statusClass = status => status === "Completed" ? "complete" : status === "In progress" ? "active" : "waiting";

export default function SchoolOverview({ data, preview = false }) {
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("All");
  const [sort, setSort] = useState("name");
  const [expanded, setExpanded] = useState(null);
  const summary = schoolSummary(data.teachers);
  const teachers = visibleTeachers(data.teachers, { query, status, sort });
  const metrics = [
    { label: "Teachers", value: summary.total, note: "In this school", mark: "01" },
    { label: "Learning started", value: summary.started, note: `Of ${summary.total} teachers`, mark: "02" },
    { label: "Average completion", value: `${summary.average}%`, note: "Across all teachers", mark: "03" },
    { label: "Completed", value: summary.completed, note: "All linked modules", mark: "04" },
  ];
  const distribution = [
    { label: "Completed", count: summary.completed, style: "complete" },
    { label: "In progress", count: summary.inProgress, style: "active" },
    { label: "Not started", count: summary.notStarted, style: "waiting" },
  ];

  function clearFilters() { setQuery(""); setStatus("All"); }

  return (
    <>
      <div className="school-summary" aria-label="School summary">
        {metrics.map(metric => <section className="school-metric" key={metric.label}>
          <div><span>{metric.label}</span><span className="school-metric-index" aria-hidden="true">{metric.mark}</span></div>
          <strong>{metric.value}</strong><p>{metric.note}</p>
        </section>)}
      </div>

      <div className="school-content-grid">
        <section className="school-panel school-teachers" aria-labelledby="teachers-heading">
          <div className="school-panel-heading"><div><h2 id="teachers-heading">Teacher progress</h2><p>Small steps. Shared progress.</p></div><span className="school-count">{summary.total} teachers</span></div>
          <div className="school-filters">
            <label className="school-search">Search teachers<input type="search" placeholder={preview ? "Search name or email" : "Search teacher email"} value={query} onChange={event => setQuery(event.target.value)} /></label>
            <label>Status<select value={status} onChange={event => setStatus(event.target.value)}><option value="All">All statuses</option><option>Completed</option><option>In progress</option><option>Not started</option></select></label>
            <label>Sort by<select value={sort} onChange={event => setSort(event.target.value)}><option value="name">{preview ? "Name A–Z" : "Email A–Z"}</option><option value="progress">Highest progress</option></select></label>
          </div>
          <p className="school-result-count" role="status">Showing {teachers.length} of {summary.total} teachers</p>
          {teachers.length === 0 ? <div className="school-no-results"><h3>No matching teachers</h3><p>Try a different name or status.</p><button className="secondary-button" onClick={clearFilters}>Clear filters</button></div> :
            <div className="school-table-scroll" tabIndex={0} role="region" aria-label="Teacher progress table; scroll horizontally on small screens">
              <table className="school-table">
                <caption className="sr-only">Teacher module completion and learning status</caption>
                <thead><tr><th scope="col">Teacher</th><th scope="col">Progress</th><th scope="col">Status</th><th scope="col"><span className="sr-only">Details</span></th></tr></thead>
                <tbody>{teachers.map(teacher => {
                  const teacherStatus = progressStatus(teacher);
                  const isExpanded = expanded === teacher.id;
                  return <Fragment key={teacher.id}>
                    <tr>
                      <th scope="row"><div className="school-person"><span className="school-avatar" aria-hidden="true">{teacher.name.slice(0, 2).toUpperCase()}</span><div><strong>{teacher.name}</strong>{preview && <span>{teacher.email}</span>}</div></div></th>
                      <td><div className="school-progress-label"><span>{teacher.completed}/{teacher.total} modules</span><strong>{completion(teacher)}%</strong></div><progress value={completion(teacher)} max="100" aria-label={`${teacher.name} module completion`} /></td>
                      <td><span className={`school-status ${statusClass(teacherStatus)}`}>{teacherStatus}</span></td>
                      <td><button className="school-detail-button" aria-label={`${isExpanded ? "Hide" : "View"} progress for ${teacher.name}`} aria-expanded={isExpanded} aria-controls={isExpanded ? `progress-${teacher.id}` : undefined} onClick={() => setExpanded(isExpanded ? null : teacher.id)}>{isExpanded ? "Close" : "View"}</button></td>
                    </tr>
                    {isExpanded && <tr id={`progress-${teacher.id}`} className="school-detail-row"><td colSpan={4}><strong>{teacher.name} · Learning snapshot</strong><dl><div><dt>Completed modules</dt><dd>{teacher.completed} of {teacher.total}</dd></div><div><dt>Remaining modules</dt><dd>{Math.max(0, teacher.total - teacher.completed)}</dd></div><div><dt>Last progress update</dt><dd>{preview ? teacher.lastActivity || "No recorded update" : teacher.lastUpdated ? new Date(teacher.lastUpdated).toLocaleString() : "No recorded update"}</dd></div></dl>{preview && <p>Fictional sample record for UI demonstration.</p>}</td></tr>}
                  </Fragment>;
                })}</tbody>
              </table>
            </div>}
        </section>

        <aside className="school-insights" aria-label="School learning overview">
          <section className="school-panel">
            <h2>Learning at a glance</h2><p className="school-panel-description">Every teacher’s next step counts.</p>
            <div className="school-participation"><strong>{summary.total ? Math.round(summary.started / summary.total * 100) : 0}<span>%</span></strong><p>have started learning</p></div>
            <div className="school-distribution" aria-hidden="true">{distribution.map(item => <span key={item.label} className={item.style} style={{ flexGrow: item.count }} />)}</div>
            <ul className="school-legend">{distribution.map(item => <li key={item.label}><span><i className={item.style} aria-hidden="true" />{item.label}</span><strong>{item.count}</strong></li>)}</ul>
          </section>
          <section className="school-support"><span className="eyebrow">SUPPORT THE NEXT STEP</span><h2>Make room for growth.</h2><p>{summary.notStarted} teachers have yet to begin. A little encouragement can help them take their first step.</p><button onClick={() => { setStatus("Not started"); setQuery(""); }} className="school-support-button">Show teachers not started <span aria-hidden="true">→</span></button></section>
          <p className="school-snapshot-note">{preview ? `Sample snapshot · ${data.snapshotLabel}` : `Updated · ${new Date(data.generatedAt).toLocaleString()}`}<br />Based on linked module completion. Teachers without linked modules count as not started.</p>
        </aside>
      </div>
    </>
  );
}
