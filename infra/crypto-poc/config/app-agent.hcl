# For the dedicated identity process. Mount the CA and protected runtime paths
# only; there is no listener, cache, template or application-token wrapping.
exit_after_auth = false
log_level = "info"

vault {
  address = "https://openbao:8200"
  ca_cert = "/tls/ca.pem"
}

auto_auth {
  method "approle" {
    mount_path  = "auth/approle"
    min_backoff = "1s"
    max_backoff = "10s"
    config = {
      role_id_file_path                   = "/run/unijud-openbao/role-id"
      secret_id_file_path                 = "/run/unijud-openbao/inbox/wrapped-secret-id"
      remove_secret_id_file_after_reading = true
      secret_id_response_wrapping_path    = "auth/approle/role/unijud-app/secret-id"
    }
  }

  sink "file" {
    config = {
      path = "/run/unijud-openbao/sink/token"
      mode = 416 # 0640
    }
  }
}
