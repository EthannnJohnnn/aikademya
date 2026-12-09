// Match the role names returned by GET /api/auth/me. Unknown roles grant nothing.
export const TEACHER = "Teacher";
export const ADMINISTRATOR = "Administrator";

export const navigationItems = [
  { path: "/dashboard", label: "Teacher Dashboard", roles: [TEACHER] },
  { path: "/admin/dashboard", label: "School Dashboard", roles: [ADMINISTRATOR] },
  { path: "/admin/content", label: "Content Management", roles: [ADMINISTRATOR] },
  { path: "/account", label: "Account Settings", roles: [TEACHER, ADMINISTRATOR] },
  { path: "/diagnostic", label: "Diagnostic", roles: [TEACHER] },
  { path: "/pathway", label: "Learning Pathway", roles: [TEACHER] },
  { path: "/modules", label: "Learning Modules", roles: [TEACHER] },
  { path: "/certificates", label: "Certificates", roles: [TEACHER] },
];

export function hasAnyRole(user, allowedRoles) {
  return Array.isArray(user?.roles) && allowedRoles.some(role => user.roles.includes(role));
}

export function navigationFor(user) {
  return navigationItems.filter(item => hasAnyRole(user, item.roles));
}

export function homeFor(user) {
  if (hasAnyRole(user, [ADMINISTRATOR])) return "/admin/dashboard";
  if (hasAnyRole(user, [TEACHER])) return "/dashboard";
  return "/access-denied";
}

export function loginDestination(user, requested) {
  const permitted = navigationFor(user).some(item => item.path === requested?.pathname)
    || (hasAnyRole(user, [TEACHER]) && /^\/(?:modules|pathway)\/\d+$/.test(requested?.pathname));
  if (!permitted) return homeFor(user);
  const search = typeof requested.search === "string" && requested.search.startsWith("?") ? requested.search : "";
  const hash = typeof requested.hash === "string" && requested.hash.startsWith("#") ? requested.hash : "";
  return `${requested.pathname}${search}${hash}`;
}
