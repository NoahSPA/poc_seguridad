set -eu
umask 077
export HOME=/tmp/raft-test BAO_ADDR=https://openbao:8200 BAO_CACERT=/tls/ca.pem
unset BAO_TOKEN VAULT_TOKEN
mkdir -p "$HOME/data"
head -c 32 /dev/urandom > "$HOME/seal.key"
cat >"$HOME/server.hcl" <<'HCL'
api_addr = "https://openbao:8200"
cluster_addr = "https://openbao:8201"
storage "raft" {
  path = "/tmp/raft-test/data"
  node_id = "disposable-raft-test"
}
seal "static" {
  current_key_id = "disposable-lab"
  current_key = "file:///tmp/raft-test/seal.key"
}
listener "tcp" {
  address = "0.0.0.0:8200"
  tls_cert_file = "/tls/ca.pem"
  tls_key_file = "/tls/ca-key.pem"
}
HCL
bao server -config="$HOME/server.hcl" >/dev/null 2>&1 &
for tick in $(seq 1 15); do
    if bao status >/tmp/raft-status 2>/dev/null || test "$?" = 2; then break; fi
    sleep 1
done
test -s /tmp/raft-status
BAO_TOKEN=$(printf '%s' '{"recovery_shares":0,"recovery_threshold":0}' | bao write -field=root_token sys/init -)
export BAO_TOKEN
sleep 2
bao secrets enable transit >/dev/null
bao write transit/keys/unijud-reservados type=aes256-gcm96 >/dev/null
for policy in app rewrap rotate backup restore backup-cleanup; do
    bao policy write "$policy" "/policies/$policy.hcl" >/dev/null
done

check() {
    result=$(printf '{"accessor":"%s","paths":["%s"]}' "$accessor" "$1" |
        bao write -format=json sys/capabilities-accessor - | tr -d '[:space:]')
    if ! printf '%s' "$result" | grep -Fq "\"capabilities\":[\"$2\"]"; then
        printf 'ACL-CHECK-FAIL path=%s expected=%s\n' "$1" "$2" >&2
        exit 40
    fi
}
case_token() {
    token_json=$(bao token create -format=json -ttl=3m -no-default-policy -policy="$1")
    accessor=$(printf '%s' "$token_json" | sed -n 's/.*"accessor": "\([^"]*\)".*/\1/p')
    test -n "$accessor"
    unset token_json
}

case_token app
check transit/keys/unijud-reservados read
check transit/datakey/plaintext/unijud-reservados update
check transit/decrypt/unijud-reservados update
check transit/keys/unijud-reservados/rotate deny
check transit/export/encryption-key/unijud-reservados deny
check transit/keys/unijud-reservados/config deny
check transit/keys/otro-alias deny
check auth/token/create deny
check sys/storage/raft/snapshot deny
printf 'ACL-APP-EFFECTIVE-PASS\n'

case_token rewrap
check transit/rewrap/unijud-reservados update
check transit/decrypt/unijud-reservados deny
check transit/datakey/plaintext/unijud-reservados deny
check transit/keys/unijud-reservados/rotate deny
printf 'ACL-REWRAP-EFFECTIVE-PASS\n'

case_token rotate
check transit/keys/unijud-reservados read
check transit/keys/unijud-reservados/rotate update
check transit/decrypt/unijud-reservados deny
check transit/export/encryption-key/unijud-reservados deny
check sys/storage/raft/snapshot deny
printf 'ACL-ROTATE-EFFECTIVE-PASS\n'

case_token restore
check sys/storage/raft/snapshot update
check sys/storage/raft/snapshot-force deny
check transit/datakey/plaintext/unijud-reservados deny
printf 'ACL-RESTORE-EFFECTIVE-PASS\n'

token_json=$(bao token create -format=json -ttl=3m -no-default-policy -policy=backup -policy=backup-cleanup)
accessor=$(printf '%s' "$token_json" | sed -n 's/.*"accessor": "\([^"]*\)".*/\1/p')
check sys/storage/raft/snapshot read
check sys/storage/raft/snapshot-force deny
check auth/token/revoke-self update
check auth/token/revoke deny
check transit/datakey/plaintext/unijud-reservados deny
printf '%s' "$token_json" | sed -n 's/.*"client_token": "\([^"]*\)".*/\1/p' > /handoff/token
test -s /handoff/token
unset token_json BAO_TOKEN
bao status -format=json | sed -n 's/.*"cluster_id": "\([^"]*\)".*/\1/p' > /handoff/cluster-id
test -s /handoff/cluster-id
printf 'ACL-BACKUP-EFFECTIVE-PASS\n'
exit 0
