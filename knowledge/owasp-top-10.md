# OWASP Top 10 (Defensive Quick Reference)

## A01: Broken Access Control
Enforce least privilege and deny-by-default on the server side. Never rely on client-side role checks or hidden UI elements. Validate object ownership on every read, update, and delete request (prevents IDOR). Use centralized authorization middleware and write automated tests for cross-tenant access attempts.

## A02: Cryptographic Failures
Classify sensitive data and minimize retention. Enforce TLS 1.2+ in transit with HSTS. Store passwords using slow, salted hashing (Argon2id or bcrypt). Never hardcode secrets or API keys in source code; load them from a secrets manager or encrypted environment variables.

## A03: Injection (SQL, Command, LDAP, Template)
Separate data from code using parameterized queries / prepared statements. Avoid building shell commands with string interpolation; pass argument arrays (`subprocess.run([...], shell=False)`). Validate inputs against strict allowlists and apply context-aware output encoding to prevent XSS.

## A04: Insecure Design
Perform threat modeling before implementation. Apply defense in depth, rate limiting, and explicit trust boundaries. In GitHub Actions, treat untrusted Issue/PR text as attacker-controlled data and pass it via environment variables rather than inline `${{ ... }}` interpolation in `run:` steps.

## A05: Security Misconfiguration
Disable debug modes, directory listings, and unused services in production. Apply least-privilege permissions (`permissions:` block in GitHub Actions). Keep dependencies and base container images minimal, pinned, and regularly patched.

## A06: Vulnerable and Outdated Components
Maintain an SBOM and lockfiles. Run automated dependency scanning (Dependabot, pip-audit, npm/pnpm audit, Trivy) in CI. Prioritize patching vulnerabilities with known exploitation and internet exposure.

## A07: Identification and Authentication Failures
Support MFA/passkeys, enforce rate limiting and account lockout backoff on login endpoints, and rotate session identifiers after authentication. Use `HttpOnly`, `Secure`, and `SameSite` flags on session cookies.

## A08: Software and Data Integrity Failures
Verify signatures or checksums for downloaded artifacts and models. Pin GitHub Actions to commit SHAs in sensitive repositories. Protect default branches with required reviews and status checks.

## A09: Security Logging and Monitoring Failures
Log authentication events, access control denials, admin actions, and integrity errors in structured JSON with correlation IDs. Exclude passwords, tokens, and secrets from logs. Forward logs off-host and alert on anomalous bursts.

## A10: Server-Side Request Forgery (SSRF)
Restrict outbound server-side fetches with an allowlist of schemes, hosts, and ports. Block loopback, link-local, and cloud metadata IP ranges (`169.254.169.254`) after DNS resolution.
