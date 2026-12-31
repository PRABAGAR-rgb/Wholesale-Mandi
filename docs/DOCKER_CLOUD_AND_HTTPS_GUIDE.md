# Docker, Nginx Reverse Proxy, Cloud & HTTPS Deployment Guide

## 1. Containerization (`docker-compose.yml` / `.dev.yml` / `.prod.yml`)
- **Backend (`backend/Dockerfile`):** Multi-stage Maven + Java 21 JRE Alpine image, non-root `freshbulk` user, container-aware `-XX:MaxRAMPercentage=75.0`, `/api/v1/health` Docker HEALTHCHECK, graceful shutdown.
- **Frontend (`frontend/Dockerfile`):** Node 22 Alpine `npm ci` + Vite build served via Nginx 1.27 Alpine with immutable asset caching and SPA fallback (`frontend/nginx-spa.conf`).
- **Reverse Proxy (`nginx/conf.d/freshbulk.conf`):** Routes `/` -> `frontend:80` and `/api/` -> `backend:8080` with `no-store` cache policy on API traffic, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, and a Razorpay + OpenStreetMap-compatible Content Security Policy.
- **Network Isolation:** MySQL `3306`, Redis, and Prometheus remain on `freshbulk_private` bridge network only (never exposed publicly in `docker-compose.prod.yml`).

## 2. Cloud Hosting Comparison (Summary)
| Criterion | Option A: Single Linux VPS + Docker Compose (Recommended Baseline) | Option B: Managed PaaS + Managed MySQL + Object Storage |
|---|---|---|
| Cost | Low predictable monthly cost | Higher per-service managed fees |
| Background Jobs & Schedulers | Full native Spring Scheduler + local cron support | Varies by worker tier |
| Persistence | Persistent EBS/NVMe Docker volumes + automated mysqldump | Managed DB snapshots + S3-compatible storage |
| HTTPS | Certbot / Let's Encrypt on Nginx cleanly | Managed CDN/Load Balancer TLS |

## 3. Domain & HTTPS Setup Checklist (`<your-approved-domain>`)
1. Point DNS `A` record to your approved VPS IPv4 address.
2. Provision TLS certificates via `certbot --nginx -d <your-approved-domain>`.
3. Set `FRONTEND_URL=https://<your-approved-domain>`, `CORS_ALLOWED_ORIGINS=https://<your-approved-domain>`, `COOKIE_SECURE=true`, `COOKIE_SAME_SITE=Strict`, and enable HSTS only after TLS is verified.
4. Keep Razorpay in `test` mode until business owner approval and live KYC keys are configured.
