// types/chat.ts

export type ChatbotResponseType =
  | "TEXT"
  | "TABLE"
  | "BAR_CHART"
  | "PIE_CHART"
  | "LINE_CHART"
  | "ACTION_CONFIRMATION"
  | "ACTION_RESULT"
  | "REGISTER_EMPLOYEE_FORM"
  | "EDIT_EMPLOYEE_FORM"
  | "SUMMARY";

export interface EditEmployeeDto {
  employeeId: string;
  name: string;
  email: string;
  role: string;
  designation: string;
  department: string;
  managerId?: string | null;
  dateOfJoining?: string | null;
  contactNumber?: string | null;
}

export interface ActionConfirmationDto {
  confirmationId: string;
  actionType: string;
  title: string;
  summary: string;
  details: Record<string, string>;
  confirmLabel?: string;
  expiresAt?: string;
  status: "PENDING" | "EXECUTED" | "CANCELLED" | "EXPIRED" | string;
}

export interface ActionResultDto {
  actionType: string;
  status: string;
  succeeded: number;
  failed: number;
  items: string[];
}

export interface ChatMessage {
  id: string;
  role: "user" | "assistant";
  content: string;
  responseType?: ChatbotResponseType;
  pendingAction?: ActionConfirmationDto | null;
  actionResult?: ActionResultDto | null;
  editEmployee?: EditEmployeeDto | null;
}

export interface ChatHistoryMessage {
  role: "user" | "assistant";
  content: string;
}

export interface AskChatbotRequest {
  query: string;
  history?: ChatHistoryMessage[];
}

export interface AskChatbotResponse {
  answer: string;
  responseType?: ChatbotResponseType;
  pendingAction?: ActionConfirmationDto | null;
  actionResult?: ActionResultDto | null;
  editEmployee?: EditEmployeeDto | null;
}
