set -eu
umask 077
export HOME=/tmp/bao-integration BAO_ADDR=https://localhost:18200 BAO_CACERT=/tmp/bao-integration/vault-ca.pem
unset BAO_TOKEN VAULT_TOKEN
mkdir -p "$HOME" /tmp/runtime/inbox
bao server -dev-tls -dev-tls-cert-dir="$HOME" -dev-listen-address=127.0.0.1:18200 >/dev/null 2>&1 &
server_pid=$!
report() {
    if test -s /tmp/agent.log; then
        for category in 'authentication successful' 'error authenticating' 'error writing' 'failed to rename' 'permission denied' 'no such file' '403' '400'; do
            count=$(grep -ic "$category" /tmp/agent.log || true)
            printf '%s=%s\n' "$category" "$count"
        done > /control/agent-categories
    fi
}
trap 'report; kill "$server_pid" "${agent_pid:-$server_pid}" 2>/dev/null || true' EXIT
for second in $(seq 1 20); do
    if bao status >/dev/null 2>&1 && test -s "$HOME/.bao-token"; then break; fi
    sleep 1
done
bao status >/dev/null 2>&1
bao secrets enable transit >/dev/null
bao write transit/keys/unijud-reservados type=aes256-gcm96 >/dev/null
bao auth enable approle >/dev/null
for policy in app app-renewal app-secret-id-issuer; do
    bao policy write "$policy" "/policies/$policy.hcl" >/dev/null
done
bao write auth/approle/role/unijud-app bind_secret_id=true secret_id_num_uses=1 secret_id_ttl=1m \
    token_type=service token_num_uses=0 token_ttl=20s token_explicit_max_ttl=50s \
    token_max_ttl=50s token_no_default_policy=true token_policies=app,app-renewal >/dev/null
bao read -field=role_id auth/approle/role/unijud-app/role-id >/tmp/runtime/role-id
issuer=$(bao token create -field=token -ttl=4m -no-default-policy -policy=app-secret-id-issuer)
issue() {
    BAO_TOKEN="$issuer" bao write -f -wrap-ttl=60s -field=wrapping_token auth/approle/role/unijud-app/secret-id >/tmp/runtime/inbox/.pending
    mv /tmp/runtime/inbox/.pending /tmp/runtime/inbox/wrapped-secret-id
}
cp "$BAO_CACERT" /sink/ca.pem
chmod 0640 /sink/ca.pem
printf 'BAO-BOOTSTRAP-OK\n' > /control/bao-ready
for second in $(seq 1 80); do
    test ! -e /control/start-identity || break
    sleep 1
done
test -e /control/start-identity
issue
sed -e 's#https://openbao:8200#https://localhost:18200#' -e "s#/tls/ca.pem#$BAO_CACERT#" \
    -e 's#/run/unijud-openbao/sink/token#/sink/token#' -e 's#/run/unijud-openbao#/tmp/runtime#' /config/app-agent.hcl >/tmp/agent.hcl
(umask 027; HOME=/tmp/runtime exec bao agent -config=/tmp/agent.hcl) >/tmp/agent.log 2>&1 &
agent_pid=$!
for second in $(seq 1 125); do
    test ! -e /control/replace-identity || break
    sleep 1
done
test -e /control/replace-identity
printf 'REPLACEMENT-REQUESTED\n' > /control/replacement-requested
issue
printf 'REPLACEMENT-ISSUED\n' > /control/replacement-issued
for second in $(seq 1 85); do
    report
    test ! -e /control/probe-finished || exit 0
    sleep 1
done
exit 30
