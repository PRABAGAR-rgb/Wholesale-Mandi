# Gmail SMTP Setup Guide (Arun Wholesale Mandi / FreshBulk)

## 1. Prerequisites

1. Use a Google account with **2-Step Verification** enabled.
2. Generate a **16-character Google App Password** (Google Account -> Security -> 2-Step Verification -> App passwords). Never use your regular Gmail login password.
3. Never commit `backend/.env` or print `MAIL_PASSWORD` in PowerShell logs.

## 2. Configure `backend/.env`

Set the following variables in `backend/.env` (see [backend/.env.example](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/.env.example)):

```env
MAIL_ENABLED=true
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your-app-sender@gmail.com
MAIL_PASSWORD=your-16-char-google-app-password
MAIL_FROM_ADDRESS=your-app-sender@gmail.com
MAIL_FROM_NAME="Arun Wholesale Mandi"
MAIL_REPLY_TO=support@yourdomain.example

APP_FRONTEND_URL=http://localhost:5173

MAIL_VERIFICATION_OTP_EXPIRY_MINUTES=10
MAIL_PASSWORD_RESET_OTP_EXPIRY_MINUTES=10
MAIL_OTP_LENGTH=6
MAIL_OTP_RESEND_COOLDOWN_SECONDS=60
MAIL_OTP_MAX_ATTEMPTS=5

MAIL_MAX_RETRY_ATTEMPTS=3
MAIL_RETRY_DELAY_SECONDS=60
MAIL_LOGIN_ALERT_ENABLED=true
MAIL_ALLOWED_TEST_RECIPIENTS=your-test-inbox@gmail.com
```

## 3. SMTP Properties Configured in `application.yml`

- Host: `smtp.gmail.com`
- Port: `587`
- `mail.smtp.auth=true`
- `mail.smtp.starttls.enable=true`
- `mail.smtp.starttls.required=true` (TLS verification preserved)
- `mail.smtp.connectiontimeout=5000`, `timeout=5000`, `writetimeout=5000`

## 4. Starting Backend with `.env` in Windows PowerShell

Spring Boot does not load `.env` automatically. Use [scripts/start-backend.ps1](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/scripts/start-backend.ps1), which loads `backend/.env` into process environment variables without printing secrets.

## 5. Production Notes

- Set `SPRING_PROFILES_ACTIVE=prod` and valid `MAIL_OTP_SECRET` / `MAIL_PAYLOAD_ENCRYPTION_KEY` values.
- `MailConfig` fails startup immediately if `SPRING_PROFILES_ACTIVE=prod` and `MAIL_ENABLED=true` with incomplete SMTP credentials.
- Test real Gmail delivery via Super Admin **Email Service Dashboard** (`/super-admin/email-service`) using `MAIL_ALLOWED_TEST_RECIPIENTS` before enabling real user traffic.
