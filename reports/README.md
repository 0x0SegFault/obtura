# Anonymous reports

A small Scaleway Serverless Function (Paris) that lets users report a problem, suggest a feature or ask for a camera **without an account or an email**. It keeps nothing about the sender (no IP address, no cookie). Reports become issues in a **private** GitHub repository.

```
App (no internet permission) ──opens──▶ browser ──▶ form page (this function)
                                                     │  anti-spam puzzle solved in the browser
                                                     ▼
                                        issue in a private repository
```

## Privacy

- The code never reads request headers: it cannot see or store the IP address, the browser or cookies. A test checks this.
- Nothing is logged. Only random puzzle tokens are kept in memory for 15 minutes, to stop re-use.
- Anti-spam is a proof-of-work puzzle solved by the browser (ALTCHA format): no CAPTCHA company, no tracking.
- The page has a strict Content Security Policy, no third-party script and no referrer.
- Hosting: Scaleway (France), region `fr-par`. Like any host, Scaleway's network sees connections; see their privacy policy.

## Files

| File | Role |
|---|---|
| `handler.js` | Routes: `GET /` form, `GET /form.js` script, `GET /challenge` puzzle, `POST /report`, `GET /follow?code=` status page, `GET /status?code=` status as JSON |
| `pow.js` | Creates and checks the puzzles |
| `report.js` | Validates a report and turns it into an issue |
| `github.js` | Creates the issue (retries without labels if they are missing) |
| `page.js` | The form page (with a live preview of the issue), its script, and the status page |
| `test/` | `npm test` (Node 18+, no dependencies) |

## Deploy (once)

### 1. GitHub
1. Create a **private** repository for the reports, with the labels `bug`, `enhancement`, `camera`, `anonymous` and `crash`.
2. Create a fine-grained token: Settings → Developer settings → Fine-grained tokens.
   - Repository access: **Only select repositories** → the private repository
   - Permissions: **Issues: Read and write** (nothing else)
   - Expiration: 1 year (set a reminder to renew it)

### 2. Scaleway
1. Console → Serverless → Functions → **Create namespace**, region **Paris (fr-par)**.
2. Package the code:
   ```sh
   cd reports && zip function.zip handler.js pow.js report.js github.js page.js package.json
   ```
3. **Create function**: runtime **Node 22**, handler `handler.handle`, upload `function.zip`.
   - Privacy: **Public**. Min scale **0**, max scale **1** (limits cost). Memory: smallest. Timeout: 10 s.
4. Environment:
   - Variable `GITHUB_REPO` = `<owner>/<private repository>`
   - Secret `GITHUB_TOKEN` = the token from step 1
   - Secret `POW_KEY` = a random value: `openssl rand -hex 32`
5. Deploy, open the function URL in a browser, send a test report, and check the private repository.
6. Optional: Billing → set a budget alert (the free tier covers 1 million requests per month).

### 3. Turn it on in the app
Set `ANONYMOUS_FORM_URL` in `app/src/main/java/app/obtura/feedback/Feedback.kt` to the function URL, then release a new version. The app then offers "Anonymous form" in Settings → Help and requests, in Cameras → "Ask to add a camera for everyone", and after a crash.

## Follow-up, preview and crashes

- **Follow-up:** Obtura has no internet permission. When the user opens the form, the app makes a random
  code, keeps it in Settings → My reports, and puts it in the form link. The issue holds only a hash of
  the code. "My reports" opens `/follow?code=…` in the browser: Received, Published (with the public
  link), Closed, or Closed: not planned. Comments are never shown.
- **Preview:** the app shows what the issue will contain before the browser opens. The form shows the
  exact issue text, live, before Send.
- **Crashes:** after a crash, the user can include the crash details. The app removes error messages
  (they can hold user text) and keeps error types and code lines. Such issues get the `crash` label.
  Nothing is sent automatically: Obtura cannot connect to the internet.

## Update
Run the tests (`npm test`), package again (step 2), and upload the new `function.zip`.
