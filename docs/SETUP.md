# FreshBulk Setup Guide (Windows 11 + PowerShell)

## 1. Verify Local Tools

```powershell
java -version
node -v
npm -v
git --version
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" --version
```

---

## 2. Initialize MySQL 8 Databases & Least-Privilege Users

```sql
CREATE DATABASE IF NOT EXISTS freshbulk_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'freshbulk_user'@'localhost' IDENTIFIED BY 'replace_with_strong_local_password';
GRANT ALL PRIVILEGES ON freshbulk_db.* TO 'freshbulk_user'@'localhost';

-- Optional dedicated integration test database (never run destructive tests on freshbulk_db)
CREATE DATABASE IF NOT EXISTS freshbulk_test_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'freshbulk_test_user'@'localhost' IDENTIFIED BY 'replace_with_test_password';
GRANT ALL PRIVILEGES ON freshbulk_test_db.* TO 'freshbulk_test_user'@'localhost';

FLUSH PRIVILEGES;
```

---

## 3. Generate a Secure JWT Signing Key

Spring Boot requires `JWT_SECRET` (>= 32 bytes / 256 bits) at startup. Generate one in PowerShell:

```powershell
[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 }))
```

---

## 4. Configure Environment Variables

Spring Boot does **not** automatically load `.env` files. Copy the templates:

```powershell
Copy-Item backend\.env.example backend\.env
Copy-Item frontend\.env.example frontend\.env
```

Set `DB_PASSWORD` and `JWT_SECRET` inside `backend\.env`.

### Optional: One-Time Super Admin Bootstrap

To create the initial Super Admin on first boot:

```env
SUPER_ADMIN_BOOTSTRAP_ENABLED=true
SUPER_ADMIN_NAME=FreshBulk Super Admin
SUPER_ADMIN_EMAIL=superadmin@freshbulk.local
SUPER_ADMIN_PASSWORD=ReplaceWith12PlusCharStrongPassword!
```

After the first boot completes, set `SUPER_ADMIN_BOOTSTRAP_ENABLED=false` and sign in to change the mandatory initial password.

### Optional: Local Email Testing (SMTP Catcher)

When `MAIL_ENABLED=false`, verification and password reset tokens are stored securely in MySQL but emails are not sent. To test email links locally, run a local SMTP catcher (such as Mailpit on `localhost:1025` with web UI `localhost:8025`) and set:

```env
MAIL_ENABLED=true
MAIL_HOST=localhost
MAIL_PORT=1025
MAIL_FROM=no-reply@freshbulk.local
```

---

## 5. Start Backend & Frontend

```powershell
.\scripts\start-backend.ps1
.\scripts\start-frontend.ps1
```

---

## 6. Run Tests & Verify Health

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd clean verify

cd ..\frontend
npm run lint
npm test
npm run build

Invoke-RestMethod http://localhost:8080/api/v1/health
```
