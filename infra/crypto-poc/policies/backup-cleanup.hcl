# Attach alongside unijud-backup only for short-lived service tokens
# consumed by the operator's snapshot script.
path "auth/token/revoke-self" { capabilities = ["update"] }
