export const ROLE_HOME: Record<string, string> = {
  user: "/user/home",
  counselor: "/counselor/home",
  admin: "/admin/dashboard",
};

export function getRoleHome(role?: string): string {
  if (role && ROLE_HOME[role]) {
    return ROLE_HOME[role];
  }
  return ROLE_HOME.user;
}