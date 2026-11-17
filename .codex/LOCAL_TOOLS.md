# Local tool permissions

This trusted project's `local-tools` profile grants read access to the Ollama,
npm CLI, and Node installation directories, plus existing temporary-file writes.
It retains the existing network setting. It does not change Windows ACLs, global
Codex configuration, authentication, or the system PATH.

The adjacent `rules/local-tools.rules` permits selected diagnostic commands and
Ollama `serve` outside the sandbox. It does not automatically start a server.
Model downloads, arbitrary shells, and Codex worker execution have no new allow
rule. Prefix rules match argument prefixes, not exact full command lines.

## Apply and verify

1. Start a new Codex session with this project trusted.
2. Inspect the effective permissions with `/status` and `/debug-config` in the CLI
   or the corresponding permission controls in the host application. Select
   `local-tools` where supported. A legacy `sandbox_mode` setting or `--sandbox`
   flag overrides `default_permissions`; managed policies can also restrict it.
3. Verify the absolute Ollama executable path, `--version`, and the local API.
   The existing API endpoint is `http://127.0.0.1:11434/api/version`.
4. Verify `codex --version` and `codex login status` without printing credentials.

Current-session permission boundaries are not changed by editing these files.
Some host applications may not load local command rules; inspect the effective
configuration before relying on them. If Windows ACLs still block a selected
command, use its approved outside-sandbox execution path and diagnose the ACLs.
The Codex home-discovery warning remains unverified pending these checks.

When starting Ollama, pass this project's server settings from `.env.local`
through the approved configuration loader/startup flow. Starting `serve` alone
does not apply those settings or restart an existing server.

References:
- https://learn.chatgpt.com/docs/permissions
- https://learn.chatgpt.com/docs/agent-configuration/rules
