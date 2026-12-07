export const statusLabels = { NOT_STARTED: "Not started", IN_PROGRESS: "In progress", COMPLETED: "Completed" };

// Match ADMIN-01: distinct linked modules, completed / total, rounded; empty is 0%.
export function progressSummary(modules) {
  const total = modules.length;
  const completed = modules.filter(row => row.status === "COMPLETED").length;
  const inProgress = modules.filter(row => row.status === "IN_PROGRESS").length;
  return { total, completed, inProgress, notStarted: total - completed - inProgress,
    percentage: total ? Math.round(completed / total * 100) : 0 };
}
