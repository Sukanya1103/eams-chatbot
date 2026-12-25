import ManagerWorkspace from "./ManagerWorkspace";
import { getCurrentUser } from "@/lib/auth/getCurrentUser";
import { getEmployees } from "@/lib/server/employees";
import { getLeaves } from "@/lib/server/leaves";

export default async function ManagerPage() {
  const [user, teamEmployees, leaves] = await Promise.all([
    getCurrentUser(),
    getEmployees(),
    getLeaves(),
  ]);

  return (
    <ManagerWorkspace
      managerName={user?.name ?? "Manager"}
      managerEmail={user?.email ?? ""}
      initialLeaves={leaves}
      initialTeamEmployees={teamEmployees}
    />
  );
}
