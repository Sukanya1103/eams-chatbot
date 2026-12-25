import { notFound } from "next/navigation"; import { TimesheetBulkDownload } from "@/components/hr/HrModuleWorkspace";
export default async function BulkDownloadPage({ params }: { params: Promise<{ module: string }> }) { if ((await params).module !== "timesheets") notFound(); return <TimesheetBulkDownload />; }
