# 🏢 EAMS — Employee Attendance Management System

EAMS is an employee and HR portal with role-based workspaces for attendance, leave, employee records, compensation requests, and work-from-home requests. The repository contains a Next.js frontend and a Spring Boot REST API backed by MongoDB.

## Technology

- **Frontend:** Next.js 16, React 19, TypeScript, Tailwind CSS 4
- **Backend:** Spring Boot 4, Java 25, Maven, Spring Security, JWT
- **Database:** MongoDB (including MongoDB Atlas)

## Repository layout

```text
EAMS/
├── frontend/eams-chatbot/   # Next.js app and browser-facing API routes
└── backend/eams-chatbot/    # Spring Boot API and Maven wrapper
```

The frontend uses role-specific routes for Admin, HR, Manager, and Employee workspaces. Its Next.js API routes read the authentication cookie on the server and forward requests to the backend with a Bearer token.

## Features

The backend currently provides:

- Login and JWT authentication
- Employee listing and registration for HR/Admin
- Employee attendance listing, check-in, and check-out
- Leave requests and approval/rejection
- Compensation requests, options, and review workflows
- Employee work-from-home requests
- Employee attendance correction requests

The frontend also includes pages or routes for salary and an AI chatbot. Their corresponding backend APIs are not implemented yet, so those features are not currently functional end to end. Admin reporting pages are also present in the frontend.

Access checks are enforced by Spring Security and controller method authorization. The backend derives the caller from the JWT and applies access rules in the service layer; frontend role-based navigation is for the user experience and is not the security boundary.

## Requirements

- Java 25
- Node.js and npm
- A MongoDB database

## Run locally

Start the backend and frontend in separate terminals.

### 1. Configure and run the backend

The backend reads `MONGODB_URI` and `JWT_SECRET` from the environment. `MONGODB_URI` should point to the `eams` database, and the JWT secret should be a long random value.

PowerShell example:

```powershell
$env:MONGODB_URI = "mongodb://localhost:27017/eams"
$env:JWT_SECRET = "replace-with-a-long-random-secret"
cd backend/eams-chatbot
.\mvnw.cmd spring-boot:run
```

For MongoDB Atlas, set `MONGODB_URI` to your Atlas connection string and ensure the cluster allows connections from your machine. The API listens on `http://localhost:8081`.

On an empty database, the backend seeds an initial Admin account:

- Email: `admin@eams.com`
- Password: `ChangeMe123!`

These are the defaults from `DataSeeder`. Change the password after the first login. You can override them with the `ADMIN_SEED_EMAIL` and `ADMIN_SEED_PASSWORD` environment variables. The seeder does not create another account once the users collection has records.

### 2. Configure and run the frontend

```powershell
cd frontend/eams-chatbot
npm install
```

Create `frontend/eams-chatbot/.env.local` with:

```dotenv
BACKEND_URL=http://localhost:8081
```

Then start Next.js:

```powershell
npm run dev
```

Open `http://localhost:3000` and sign in with the seeded Admin account. The backend CORS setting defaults to `http://localhost:3000`.

## Useful commands

From `frontend/eams-chatbot`:

```bash
npm run dev      # Start the development server
npm run build    # Build the production app
npm run start    # Serve the production build
npm run lint     # Run ESLint
```

From `backend/eams-chatbot` on Windows:

```powershell
.\mvnw.cmd spring-boot:run
.\mvnw.cmd test
.\mvnw.cmd package
```

## API overview

The Spring Boot API is rooted at `http://localhost:8081`:

| Area | Routes | Current access |
|---|---|---|
| Authentication | `POST /api/auth/login` | Public login |
| Employees | `GET /api/employees`, `POST /api/employees/register` | HR/Admin |
| Attendance | `GET /api/attendance`, `POST /api/attendance/check-in`, `POST /api/attendance/check-out` | Authenticated; check-in/out for employees |
| Attendance corrections | `GET /api/attendance/corrections`, `POST /api/attendance/corrections` | Employees |
| Leave | `GET /api/leaves`, `POST /api/leaves`, `POST /api/leaves/{id}/approve`, `POST /api/leaves/{id}/reject` | Employees apply; Manager/HR/Admin review |
| Compensation | `/api/compensation` and related options, request, and review routes | Employees submit; Manager/HR/Admin review |
| Work from home | `GET /api/work-from-home`, `POST /api/work-from-home` | Employees |

Protected API requests use `Authorization: Bearer <JWT>`. See the controllers in `backend/eams-chatbot/src/main/java/com/eams/eams_chatbot/controller/` for request and response details.

