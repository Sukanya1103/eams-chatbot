# 🏢 EAMS — Employee Attendance Management System

![Next.js](https://img.shields.io/badge/Next.js-000000?style=for-the-badge&logo=nextdotjs&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Java](https://img.shields.io/badge/Java-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)
![Lombok](https://img.shields.io/badge/Lombok-BC4521?style=for-the-badge)
![MongoDB](https://img.shields.io/badge/MongoDB_Atlas-47A248?style=for-the-badge&logo=mongodb&logoColor=white)
![Zustand](https://img.shields.io/badge/Zustand-433E38?style=for-the-badge)
![TanStack Query](https://img.shields.io/badge/TanStack_Query-FF4154?style=for-the-badge&logo=reactquery&logoColor=white)
![JWT](https://img.shields.io/badge/JWT-000000?style=for-the-badge&logo=jsonwebtokens&logoColor=white)

EAMS is a role-based portal for managing employee **attendance, leave, and salary**. It includes a built-in **AI assistant** that answers natural-language questions ("who's on leave today?", "how many leave days do I have left?") using only the data the signed-in user is allowed to see.

> 🚧 **Status: In progress.** The frontend is complete for all roles. The backend currently covers authentication and employee management. See [Project Status](#-project-status).

- **Frontend:** Next.js 16, React 19, TypeScript, Tailwind CSS 4
- **Backend:** Spring Boot 4, Java 25, Maven, Spring Security, JWT
- **Database:** MongoDB (including MongoDB Atlas)

## 📑 Table of Contents

- [Tech Stack](#-tech-stack)
- [Roles and Permissions](#-roles-and-permissions)
- [How Access Control Works](#-how-access-control-works)
- [Authentication Flow](#-authentication-flow)
- [Project Structure](#-project-structure)
- [Setup](#-setup)
- [Project Status](#-project-status)
- [Security Notes](#-security-notes)

---

## 🧰 Tech Stack

| Layer | Technologies |
|---|---|
| Frontend | Next.js 14+ (App Router), TypeScript, Tailwind CSS, Zustand, TanStack Query |
| Backend | Spring Boot 4, Java, Spring Security, Maven, Lombok |
| Database | MongoDB Atlas |
| Auth | JWT (httpOnly cookie on the frontend, Bearer token to the backend), bcrypt |

---

## 👥 Roles and Permissions

| Role | Can see | Can do |
|---|---|---|
| **Admin** | Everyone's data | Everything HR can do, plus company-wide reports |
| **HR** | Everyone's data | Register employees, approve/reject leaves, manage salary, reset anyone's password |
| **Manager** | Direct reports only | Approve/reject team leaves, view team attendance |
| **Employee** | Own data only | Check in/out, apply for leave, view own payslips |

There is **no self-registration**. HR or Admin creates every account, and the system issues a one-time temporary password. Nobody chooses their own initial password.

Every role also gets the AI assistant, which only answers using data that role is allowed to see.

---

## 🔐 How Access Control Works

The key design decision in this project: **the frontend never decides who can see what.**

Every data endpoint (`GET /api/leaves`, `GET /api/attendance`, `GET /api/salary`, `POST /api/chatbot/ask`, etc.) is called the same way for every role. There is no `?scope=team` parameter and no role flag sent from the client. The backend reads the caller's **role and employee ID from the JWT** and returns only what that role may see.

A Manager and an HR user can call the same endpoint and safely get different results, because filtering happens once, server-side.

**Why this matters**
- The frontend can't be tricked into showing restricted data, because it never receives it.
- Adding a new page for an existing data type (for example a future `/admin/attendance`) usually needs no new backend work.

---

## 🔑 Authentication Flow

1. **HR/Admin registers an employee.** The backend creates a `User` (credentials) and an `Employee` (profile) document, and returns a random temporary password once.
2. **The employee logs in** with it. The backend issues a JWT containing their `role` and `employeeId`.
3. **The Next.js login route stores the JWT in an httpOnly cookie** (not accessible to client-side JavaScript) and redirects to the dashboard for their role.
4. **On each request,** a Next.js API route reads the cookie server-side and forwards the token to Spring Boot as `Authorization: Bearer <token>`. The backend only trusts Bearer tokens, never cookies.
5. **Spring Boot's `JwtAuthFilter` validates the token** on every request and sets up the security context, so `@PreAuthorize` checks (for example `hasAnyRole('HR', 'ADMIN')`) work correctly.

A bootstrap seeder (`DataSeeder`) creates exactly one Admin account the first time the backend starts against an empty database. That gives you the first login before anyone else can be registered.

---

## 📁 Project Structure

```
EAMS/
├── (frontend — Next.js, project root)
│   ├── app/
│   │   ├── (auth)/login/              # Public login page
│   │   ├── (dashboard)/               # Everything behind auth
│   │   │   ├── admin/                 # Overview, Employees, Reports, Chatbot
│   │   │   ├── hr/                    # Overview and separate HR module routes
│   │   │   ├── manager/               # Overview, Team attendance, Team leaves, Chatbot
│   │   │   ├── employee/              # Overview, My attendance, My leaves, My salary, Chatbot
│   │   │   └── settings/              # Change password (shared by all roles)
│   │   └── api/                       # BFF routes: bridge cookie auth to Bearer tokens
│   ├── components/                    # Sidebars, tables, forms, chat window
│   ├── lib/
│   │   ├── api/                       # Client-side calls (browser → BFF routes)
│   │   ├── server/                    # Server Component calls (direct → Spring Boot)
│   │   └── auth/                      # Session/JWT helpers
│   ├── types/                         # Shared TypeScript types
│   └── middleware.ts                  # Route-level auth + role guarding
│
└── backend/eams-chatbot/              # Spring Boot, Maven
    └── src/main/java/com/eams/eams_chatbot/
        ├── controller/                # REST endpoints
        ├── service/                   # Business logic
        ├── security/                  # JWT provider, filter, Spring Security config
        ├── model/                     # MongoDB documents (User, Employee, ...)
        ├── repository/                # Spring Data MongoDB repositories
        ├── dto/request/ + dto/response/
        ├── config/                    # CORS, DataSeeder (bootstrap admin)
        └── exception/                 # Centralized error handling
```

The frontend uses role-specific routes for Admin, HR, Manager, and Employee workspaces. Its Next.js API routes read the authentication cookie on the server and forward requests to the backend with a Bearer token.

## ⚙️ Setup

### Prerequisites
- Node.js and npm
- Java and Maven
- A MongoDB Atlas cluster (Network Access must allow your IP)

### 1. Backend

Set these environment variables:

```env
MONGODB_URI=mongodb+srv://<user>:<password>@<cluster>.mongodb.net/eams?retryWrites=true&w=majority
JWT_SECRET=<a long random string, e.g. from: openssl rand -base64 32>
```

Then build and run:

```bash
cd backend/eams-chatbot
mvn clean install
```

Run `EamsChatbotApplication` from your IDE (or with `mvn spring-boot:run`).

On first run, **watch the console**: it prints the seeded Admin's email and temporary password.

The backend runs on `http://localhost:8081` by default.

### 2. Frontend

```bash
npm install
```

Create `.env.local` in the project root:

```env
BACKEND_URL=http://localhost:8081
```

Start the dev server:

```bash
npm run dev
```

The frontend runs on `http://localhost:3000`.

### 3. First login

### 1. Configure and run the backend

The backend reads `MONGODB_URI` and `JWT_SECRET` from the environment. `MONGODB_URI` should point to the `eams` database, and the JWT secret should be a long random value.

## 📊 Project Status

## HR Module Architecture and Delivery Plan

The HR workspace uses the existing role-based portal rather than a second application. Next.js Server Components load HR pages through `lib/server/*` with the httpOnly session token; browser mutations use same-origin Next.js API routes as a BFF. Spring Boot remains the authorization and business-logic boundary, and MongoDB documents are reused across HR, manager, and employee workflows.

### Pages and components

The HR workspace has separate route families for all 13 modules: Employee Management, Announcements, Policies Configuration, Holiday Calendar, Leave Management, WFH Management, Comp-Off Management, Overtime Management, Daily Activities, Timesheet Management, Performance Management, Document Management, and Job Portal. Employee add, details, edit, and promotion use separate routes. Announcements and holidays have list, create, details, and edit routes. Attendance, leave, WFH, overtime, and working-hours policies have separate configuration routes. The sidebar groups multi-page modules under expandable headings; a module with one destination is linked directly without a dropdown.

Existing leave requests, WFH requests, comp-off requests, attendance, payroll, and employee operations continue to use their established APIs and components. The additional module pages share HR record list, detail, and form components, while each module has its own URL, configuration, and record kind.

| HR module | Main routes |
|---|---|
| Employee Management | `/hr/employees`, `/hr/employees/new`, `/hr/employees/[employeeId]`, `/edit`, `/promote` |
| Announcements | `/hr/announcements`, `/new`, `/[id]`, `/[id]/edit` |
| Policies Configuration | `/hr/policies/attendance`, `/leave`, `/wfh`, `/overtime`, `/working-hours` (each supports create and edit routes) |
| Holiday Calendar | `/hr/holidays`, `/new`, `/[id]`, `/[id]/edit` |
| Leave Management | `/hr/leaves`; `/hr/modules/leave-config`, `/leave-balances`, `/leave-history` |
| WFH Management | `/hr/work-from-home`; `/hr/modules/wfh-config`, `/wfh-history` |
| Comp-Off Management | `/hr/compensation`; `/hr/modules/compoff-config`, `/compoff-balances` |
| Overtime Management | `/hr/modules/overtime-requests`, `/overtime-config`, `/overtime-reports` |
| Daily Activities | `/hr/modules/activities`, `/activity-reports`; activity details use the record detail route |
| Timesheet Management | `/hr/modules/timesheets`, `/bulk-download`, and `/[id]/download` |
| Performance Management | `/hr/modules/employee-performance`, `/department-performance`, `/performance-reports` |
| Document Management | `/hr/modules/document-templates`, `/documents/new`, `/documents` |
| Job Portal | `/hr/modules/jobs`, `/applicants`, `/recruitment-reports`; job create/edit use `/jobs/new` and `/jobs/[id]/edit` |

### Data model and relationships

`User` stores credentials and role; `Employee` stores profile and manager relationship (`managerId`), plus promotion history. Existing collections include `employees`, `users`, `attendance_records`, `leave_requests`, `work_from_home_requests`, and `compensation_requests`, linked by employee IDs. HR module records are stored in the MongoDB `hr_records` collection with a `kind`, a flexible `data` map, and creation/update timestamps. Supported kinds include policies, holidays, announcements, balances, activities, timesheets, performance, documents, jobs, applicants, and report records.

The flexible `hr_records` collection currently backs CRUD in the newer modules. It is not yet a substitute for domain-specific collections, generated-file storage, or a dedicated audit-event collection.

### API structure

Existing employee, attendance, leave, work-from-home, compensation, salary, and authentication APIs remain authoritative for their workflows. HR dashboard data is served by `GET /api/hr/dashboard`. HR record CRUD uses `GET/POST /api/hr/records/{kind}`, `PUT /api/hr/records/{kind}/{id}`, and `DELETE /api/hr/records/{kind}/{id}`. `GET /api/hr/records/public/{kind}` returns published records filtered by the caller's role and department. HR record mutations require the HR or Admin role; the public-read route still requires an authenticated caller.

### Role and permission mapping

| Role | Scope | HR operations |
|---|---|---|
| Admin | Organization-wide | All HR operations, including Admin role governance |
| HR | Organization-wide | Employee records, approvals, salary, policies, and reports; cannot grant Admin |
| Manager | Direct reports | Team attendance, leave review, and team activity where enabled |
| Employee | Own records | Self-service attendance, leave, WFH, activities, and personal documents |

Every sensitive Spring endpoint must enforce roles with method security and derive scope from the authenticated principal. Frontend route checks are only navigation support.

### Implementation status and boundaries

- Employee Management supports employee list, add, details, edit, and manager promotion routes. Promotion updates the account role, designation, reporting assignments, and employee promotion history.
- Announcements and holidays support persisted list/create/edit/delete flows. Published announcements and holidays feed employee-facing views.
- Policies have separate configuration pages and persist active policy records. Their settings are not yet enforced by attendance, leave, WFH, or overtime business rules.
- Existing leave, WFH, comp-off, attendance, and salary operations continue to use their current backend services.
- Additional balance, history, activity, overtime, performance, document, recruitment, and timesheet modules use HR record CRUD. Timesheet records can be exported individually or in bulk as CSV.
- Performance and recruitment pages do not yet calculate analytics from operational records. Generated document records are not rendered as PDF files. HR record pages do not yet have dedicated domain collections, audit events, or fine-grained export permissions.

The dashboard is an incremental implementation. These boundaries describe current behavior and should be closed as the modules gain dedicated validation and domain services.

The frontend has role workspaces and separate HR routes for the 13 requested modules. The newer HR module pages are backed by persisted, HR-authorized records; see the implementation boundaries above for features that still need dedicated domain logic or generated-file support.

**Backend implemented**
- [x] Login, JWT issuance and validation
- [x] Employee registration, updates, deletion, and manager promotion (HR/Admin)
- [x] Attendance, leave, WFH, comp-off, and salary operations
- [x] HR dashboard aggregation
- [x] HR record CRUD with HR/Admin authorization
- [x] Self-service password change and Admin/HR password reset

**Backend gaps**
- Performance and recruitment analytics are not yet calculated from operational records.
- Policy values are saved but are not yet enforced by attendance, leave, WFH, or overtime rules.
- Generated HR documents are not yet rendered or stored as PDFs.
- Dedicated domain collections, audit events, and fine-grained exports remain future work for the newer HR modules.

These are the defaults from `DataSeeder`. Change the password after the first login. You can override them with the `ADMIN_SEED_EMAIL` and `ADMIN_SEED_PASSWORD` environment variables. The seeder does not create another account once the users collection has records.

## 🛡️ Security Notes

- Passwords are never stored or sent in plaintext, except in a single one-time API response (registration or password reset). The database only holds a **bcrypt hash**.
- JWTs live in **httpOnly cookies** on the frontend, never accessible to JavaScript, and are sent to the backend only as **Bearer tokens**. Because the API doesn't rely on cookies for auth, CSRF is not a relevant attack surface for the API itself.
- Every protected backend endpoint enforces its own role check with `@PreAuthorize`. Hiding a button or link in the frontend is a UX convenience, never the real security boundary.

---

## 👩‍💻 Author

**Sukanya Rana** — [GitHub](https://github.com/Sukanya1103) · [LinkedIn](https://www.linkedin.com/in/sukanya-rana-719832345)
