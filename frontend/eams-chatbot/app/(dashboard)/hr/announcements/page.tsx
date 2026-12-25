import HrRecordList from "@/components/hr/HrRecordList"; import { getHrRecords } from "@/lib/server/hrRecords";
export default async function AnnouncementsPage() { return <HrRecordList kind="announcements" title="Announcements" basePath="/hr/announcements" records={await getHrRecords("announcements")} />; }
