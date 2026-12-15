set -eu
umask 077
export HOME=/tmp/bao-probe BAO_ADDR=https://localhost:8200 BAO_CACERT=/tmp/bao-probe/vault-ca.pem
unset BAO_TOKEN VAULT_TOKEN
mkdir -p "$HOME" /tmp/runtime/inbox /tmp/runtime/sink
trap 'test -z "${agent_pid:-}" || kill "$agent_pid" 2>/dev/null; test -z "${server_pid:-}" || kill "$server_pid" 2>/dev/null' EXIT
bao server -dev-tls -dev-tls-cert-dir="$HOME" >/dev/null 2>&1 &
server_pid=$!
for second in $(seq 1 20); do
  if bao status >/dev/null 2>&1 && test -s "$HOME/.bao-token"; then break; fi
  sleep 1
done
bao status >/dev/null 2>&1
stage() { printf '%s\n' "$1"; }

bao secrets enable transit >/dev/null
bao write transit/keys/unijud-reservados type=aes256-gcm96 >/dev/null
bao auth enable approle >/dev/null
cat >/tmp/app.hcl <<'APP_POLICY'
@APP_POLICY@
APP_POLICY
cat >/tmp/renewal.hcl <<'RENEW_POLICY'
@RENEW_POLICY@
RENEW_POLICY
cat >/tmp/issuer.hcl <<'ISSUER_POLICY'
@ISSUER_POLICY@
ISSUER_POLICY
bao policy write unijud-app /tmp/app.hcl >/dev/null
bao policy write unijud-app-renewal /tmp/renewal.hcl >/dev/null
bao policy write issuer /tmp/issuer.hcl >/dev/null
bao write auth/approle/role/unijud-app bind_secret_id=true secret_id_num_uses=1 secret_id_ttl=30s \
  token_type=service token_num_uses=0 token_ttl=20s token_explicit_max_ttl=50s \
  token_max_ttl=50s token_no_default_policy=true token_policies=unijud-app,unijud-app-renewal >/dev/null
bao read -field=role_id auth/approle/role/unijud-app/role-id >/tmp/runtime/role-id
role_id=$(cat /tmp/runtime/role-id)
issuer=$(bao token create -field=token -ttl=3m -no-default-policy -policy=issuer)
issue() {
  BAO_TOKEN="$issuer" bao write -f -wrap-ttl=60s -field=wrapping_token auth/approle/role/unijud-app/secret-id
}
if BAO_TOKEN="$issuer" bao write -f auth/approle/role/unijud-app/secret-id >/dev/null 2>&1; then exit 11; fi
if BAO_TOKEN="$issuer" bao write -f -wrap-ttl=91s auth/approle/role/unijud-app/secret-id >/dev/null 2>&1; then exit 12; fi
if BAO_TOKEN="$issuer" bao write -f -wrap-ttl=60s auth/approle/role/other/secret-id >/dev/null 2>&1; then exit 13; fi
if BAO_TOKEN="$issuer" bao read transit/keys/unijud-reservados >/dev/null 2>&1; then exit 14; fi
stage ACL-06-REJECTIONS-PASS

wrapped=$(issue)
secret_id=$(BAO_TOKEN="$wrapped" bao unwrap -field=secret_id)
if BAO_TOKEN="$wrapped" bao unwrap >/dev/null 2>&1; then exit 15; fi
login=$(printf '{"role_id":"%s","secret_id":"%s"}' "$role_id" "$secret_id" |
  bao write -field=token auth/approle/login -)
stage ID-LOGIN-PASS
if printf '{"role_id":"%s","secret_id":"%s"}' "$role_id" "$secret_id" |
  bao write auth/approle/login - >/dev/null 2>&1; then exit 16; fi
stage ID-ONE-USE-PASS
unset wrapped secret_id role_id login

cat >/tmp/agent.hcl <<'AGENT'
@AGENT_CONFIGURATION@
AGENT
issue >/tmp/runtime/inbox/.pending
mv /tmp/runtime/inbox/.pending /tmp/runtime/inbox/wrapped-secret-id
(umask 027; HOME=/tmp/runtime exec bao agent -config=/tmp/agent.hcl) >/tmp/agent.log 2>&1 &
agent_pid=$!
for second in $(seq 1 20); do
  if test -s /tmp/runtime/sink/token; then break; fi
  sleep 1
done
if ! test -s /tmp/runtime/sink/token; then
  if kill -0 "$agent_pid" 2>/dev/null; then printf 'AGENT-RUNNING\n' >&2; fi
  for category in '403' '404' 'permission denied' 'wrapping' 'certificate' 'cannot assign requested address' 'invalid' 'read-only' 'auth' 'sink' 'error' 'unknown' 'unexpected' 'failed' 'mlock' 'config' 'disabled' 'required' 'unsupported' 'not found'; do
    if grep -qi "$category" /tmp/agent.log; then printf 'INSTALL-AGENT-ERROR-CATEGORY %s\n' "$category" >&2; fi
  done
  if test -f /tmp/runtime/inbox/wrapped-secret-id; then printf 'INBOX-PRESENT\n' >&2; fi
  exit 27
fi
token=$(cat /tmp/runtime/sink/token)
if test -e /tmp/runtime/inbox/wrapped-secret-id; then stage ID-INBOX-NOT-CONSUMED; exit 28; fi
sink_mode=$(stat -c %a /tmp/runtime/sink/token)
if test "$sink_mode" != 640; then stage "ID-UNEXPECTED-SINK-MODE-$sink_mode"; exit 29; fi
BAO_TOKEN="$token" bao read transit/keys/unijud-reservados >/dev/null
if BAO_TOKEN="$token" bao token lookup >/dev/null 2>&1; then exit 17; fi
if BAO_TOKEN="$token" bao write -f transit/keys/unijud-reservados/rotate >/dev/null 2>&1; then exit 18; fi
if BAO_TOKEN="$token" bao token revoke -self >/dev/null 2>&1; then exit 19; fi
stage ID-AGENT-SINK-PASS

sleep 22
test "$token" = "$(cat /tmp/runtime/sink/token)"
BAO_TOKEN="$token" bao read transit/keys/unijud-reservados >/dev/null
stage ID-RENEWAL-BEYOND-INITIAL-TTL-PASS
for second in $(seq 1 40); do
  if ! BAO_TOKEN="$token" bao read transit/keys/unijud-reservados >/dev/null 2>&1; then break; fi
  sleep 1
done
if BAO_TOKEN="$token" bao read transit/keys/unijud-reservados >/dev/null 2>&1; then exit 20; fi
test "$token" = "$(cat /tmp/runtime/sink/token)"
kill -0 "$agent_pid"
stage ID-EXPIRED-AND-NO-IDENTITY-REJECTED-PASS

issue >/tmp/runtime/inbox/.pending
mv /tmp/runtime/inbox/.pending /tmp/runtime/inbox/wrapped-secret-id
for second in $(seq 1 25); do
  new_token=$(cat /tmp/runtime/sink/token)
  if test "$new_token" != "$token"; then break; fi
  sleep 1
done
test "$new_token" != "$token"
BAO_TOKEN="$new_token" bao read transit/keys/unijud-reservados >/dev/null
kill -0 "$agent_pid"
stage ID-REAUTH-SAME-PROCESS-PASS
exit 0
