import HrRecordList from "@/components/hr/HrRecordList"; import { getHrRecords } from "@/lib/server/hrRecords";
export default async function HolidaysPage() { return <HrRecordList kind="holidays" title="Holiday calendar" basePath="/hr/holidays" records={await getHrRecords("holidays")} />; }
