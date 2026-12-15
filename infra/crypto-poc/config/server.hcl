ui = false

api_addr = "https://openbao:8200"
cluster_addr = "https://openbao:8201"

storage "raft" {
  path    = "/openbao/file"
  node_id = "unijud-crypto-1"
}

listener "tcp" {
  address         = "0.0.0.0:8200"
  cluster_address = "0.0.0.0:8201"
  tls_cert_file   = "/tls/server.pem"
  tls_key_file    = "/tls/server-key.pem"
  tls_min_version = "tls12"
}

audit "file" "file" {
  description = "Auditoria criptografica UNIJUD"

  options {
    file_path = "/openbao/logs/audit.json"
    log_raw   = "false"
  }
}