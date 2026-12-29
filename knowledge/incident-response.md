# Incident Response Checklist (NIST 800-61 Summary)

## 1. Preparation
Maintain current asset inventories, centralized logging, tested offline backups, contact trees, and pre-approved containment playbooks. Restrict administrative credentials with MFA and separate break-glass accounts.

## 2. Detection and Analysis
Triage alerts by scope, business impact, and confidence. Preserve volatile evidence (process list, network connections, recent auth logs, hashes of suspicious binaries) before making destructive changes. Record UTC timestamps for every finding.

## 3. Containment, Eradication, and Recovery
- **Short-term containment**: Isolate affected hosts from lateral network segments, revoke compromised tokens/API keys, disable breached accounts.
- **Eradication**: Identify the initial access vector, remove unauthorized persistence (cron jobs, SSH keys, malicious workflows), and patch the root cause.
- **Recovery**: Rebuild compromised hosts from known-good images when possible, restore verified clean data, rotate secrets, and monitor closely for recurrence.

## 4. Post-Incident Activity
Hold a blameless post-mortem documenting root cause, timeline, detection gaps, and corrective engineering tasks. Convert new indicators and failure modes into automated tests and detection rules.
