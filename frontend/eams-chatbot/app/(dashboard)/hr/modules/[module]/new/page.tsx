import { notFound } from "next/navigation"; import { HR_MODULES } from "@/lib/hr/modules"; import { HrModuleForm } from "@/components/hr/HrModuleWorkspace";
export default async function ModuleCreatePage({ params }: { params: Promise<{ module: string }> }) { const { module } = await params; if (!HR_MODULES[module]) notFound(); return <HrModuleForm moduleKey={module} />; }
