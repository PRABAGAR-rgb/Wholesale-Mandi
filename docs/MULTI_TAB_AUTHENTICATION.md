# FreshBulk Multi-Tab Independent Authentication Architecture

## Root Cause of Previous Cross-Tab Leakage

1. **Single shared refresh cookie:** Previously, `AuthController` set a single origin-wide HttpOnly cookie (`freshbulk_refresh_token` under `/api/v1/auth`). Logging into Tab 2 overwrote the cookie for Tab 1 on the same origin (`http://localhost:5173`).
2. **Unconditional startup refresh:** `AuthContext` unconditionally invoked `POST /api/v1/auth/refresh` on every mount, causing new tabs and refreshed tabs to adopt whichever user had last written the global cookie.
3. **No session binding in JWT:** Access tokens lacked a server-side session identifier (`sid`), preventing independent per-tab session validation and revocation.

## New Tab-Scoped Session Design

Each browser tab now owns an independent authentication lifecycle:

| Layer | Storage / Carrier | Scope | Purpose |
|---|---|---|---|
| React Memory (`AuthContext` + `authStorage.js`) | Access token (`Bearer`) | Single JS tab runtime | Short-lived API credential; cleared on unload/logout |
| `sessionStorage` (`freshbulk_tab_id`, `freshbulk_tab_session_id`) | Cryptographic `UUID` identifiers | Single browser tab | Enables a tab to restore only its own `sid` across reloads |
| Per-session `HttpOnly` Cookie (`fb_rt_<sid>`) | Opaque refresh secret | Scoped by `sid` name (`Path=/api/v1/auth`) | Prevents Tab 2 login from overwriting Tab 1's refresh cookie |
| Request Binding Headers (`X-Auth-Session-Id`, `X-Tab-Instance-Id`) | Tab ID + Session ID | Per HTTP request | Binds JWT/refresh calls to the active `auth_sessions` row |
| `BroadcastChannel` (`freshbulk_tab_coordination`) | `PING_TAB` / `PONG_TAB_ACTIVE` | Same-origin browser tabs | Detects duplicated tabs (`Duplicate Tab` / `window.open`) without sharing tokens, roles, or profiles |

## Tab Lifecycle Flows

### 1. Fresh Tab Opened
1. `initializeTabSession()` in [tabSession.js](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/utils/tabSession.js) finds no `freshbulk_tab_session_id` in `sessionStorage`.
2. Generates a fresh `freshbulk_tab_id` via `crypto.randomUUID()`.
3. `AuthContext.restoreSession()` sees `restoredSid === null`, does **not** call `/api/v1/auth/refresh`, and stays in **Guest** state.

### 2. Tab Login
1. `authService.login()` sends credentials plus `clientInstanceId = getTabId()`.
2. Backend [AuthSessionService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/AuthSessionService.java) creates a new row in `auth_sessions` with unique `session_identifier` (`sid`) and stores only SHA-256 hashes of the refresh token.
3. [AuthController.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/controller/AuthController.java) sets `fb_rt_<sid>` as an `HttpOnly`, `SameSite=Lax` cookie under `/api/v1/auth` and returns the JWT access token (embedding `"sid": "<sid>"`) + `sessionId` + `user`.
4. `AuthContext` holds the access token in React/module memory and stores `freshbulk_tab_session_id = sid` in that tab's `sessionStorage`.

### 3. Tab Page Refresh (Reload)
1. `AuthContext.restoreSession()` (coalesced across React `<StrictMode>` double-mounts via `inflightRestorePromise` and `inflightInitPromise`) reads `freshbulk_tab_id` and `freshbulk_tab_session_id` from `sessionStorage`.
2. Sends `PING_TAB` on `BroadcastChannel`. Because no *other* live tab holds that `tabId`, duplication check returns `false`.
3. Calls single-flight `refreshTabSession()` in [api.js](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/services/api.js), sending `X-Auth-Session-Id` + `X-Tab-Instance-Id` + `X-XSRF-TOKEN` + cookie `fb_rt_<sid>`.
4. Backend rotates that tab's refresh token, sets updated `fb_rt_<sid>`, issues a fresh access token bound to `<sid>`, and restores only that tab's user & role state.

### 4. Browser Tab Duplication / Cloned `sessionStorage`
1. When a browser clones `sessionStorage` into a second active tab while the original tab is open, `detectDuplicatedTabId(storedTabId)` receives `PONG_TAB_ACTIVE` from the original live tab (with a different `instanceNonce`).
2. The new tab regenerates a fresh `freshbulk_tab_id`, deletes `freshbulk_tab_session_id`, and enters **Guest** state without touching the original tab's session.

### 5. Independent Tab Logout vs Logout-All
- **Tab Logout (`POST /api/v1/auth/logout`):** Revokes only the current tab's `AuthSession` (`status = REVOKED`), clears only `fb_rt_<sid>` (`Max-Age=0`), and clears only that tab's state. Other tabs (including other accounts or other sessions of the same user) remain active.
- **Logout All (`POST /api/v1/auth/logout-all`):** Revokes all `auth_sessions` and `refresh_tokens` belonging to `currentUserId` only, leaving all other user accounts in other browser tabs untouched.

## Documented Browser Limitations & Trade-Offs

- **Same-origin cookie jar sharing:** Browsers share cookies across tabs by origin, so a user with dozens of concurrent active logins on one origin would create one `fb_rt_<sid>` cookie per active session. FreshBulk expires `fb_rt_<sid>` on logout/expiry to keep cookie count bounded to genuinely active tabs.
- **Instant tab close + reopen (`Ctrl+Shift+T`):** Because no live original tab remains open to reply `PONG_TAB_ACTIVE`, a reopened closed tab retains its `sessionStorage` and legitimately resumes its own session until revoked or expired.
- **`noopener` on external/new-window links:** Opening new application tabs avoids cloning `window.opener` and forces `sessionStorage`-clean startup.
