# Attach alongside unijud-app only after proving Auto-Auth renewal.
path "auth/token/renew-self" { capabilities = ["update"] }
