import { ROLE_DASHBOARDS, ROLE_PRIORITY, getDefaultDashboardForRoles } from '../constants/roles';
import { sanitizeRedirectPath } from './validation';

export { getDefaultDashboardForRoles };

export function getAvailableRoleDashboards(roles = []) {
  return ROLE_PRIORITY.filter((role) => roles.includes(role)).map((role) => ({
    role,
    label: ROLE_DASHBOARDS[role]?.label || role,
    path: ROLE_DASHBOARDS[role]?.path || '/',
  }));
}

export function resolvePostLoginDestination(rawRedirect, roles = [], preferredRole = null) {
  const defaultPath =
    preferredRole && roles.includes(preferredRole) && ROLE_DASHBOARDS[preferredRole]
      ? ROLE_DASHBOARDS[preferredRole].path
      : getDefaultDashboardForRoles(roles);

  if (!rawRedirect) {
    return defaultPath;
  }
  return sanitizeRedirectPath(rawRedirect, defaultPath);
}
