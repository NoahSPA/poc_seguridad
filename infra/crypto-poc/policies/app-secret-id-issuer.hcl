# Apply only to the delegated issuer, never to the AppRole consumer.
path "auth/approle/role/unijud-app/secret-id" {
  capabilities     = ["update"]
  min_wrapping_ttl = "1s"
  max_wrapping_ttl = "90s"
}
