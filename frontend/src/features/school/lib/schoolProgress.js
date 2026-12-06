// See docs/admin-01-contract.md for persisted progress definitions.
export function completion(teacher) {
  return teacher.total > 0 ? Math.round(teacher.completed / teacher.total * 100) : 0;
}

export function progressStatus(teacher) {
  if (teacher.total > 0 && teacher.completed >= teacher.total) return "Completed";
  return (teacher.started ?? teacher.completed) > 0 ? "In progress" : "Not started";
}

export function schoolSummary(teachers) {
  const completed = teachers.filter(teacher => progressStatus(teacher) === "Completed").length;
  const notStarted = teachers.filter(teacher => progressStatus(teacher) === "Not started").length;
  return {
    total: teachers.length,
    started: teachers.length - notStarted,
    completed,
    notStarted,
    inProgress: teachers.length - completed - notStarted,
    average: teachers.length ? Math.round(teachers.reduce((sum, teacher) => sum + completion(teacher), 0) / teachers.length) : 0,
  };
}

export function visibleTeachers(teachers, { query = "", status = "All", sort = "name" }) {
  const search = query.trim().toLowerCase();
  return teachers.filter(teacher =>
    (status === "All" || progressStatus(teacher) === status)
    && `${teacher.name} ${teacher.email}`.toLowerCase().includes(search))
    .sort((a, b) => (sort === "progress" ? completion(b) - completion(a) : 0) || a.name.localeCompare(b.name));
}
