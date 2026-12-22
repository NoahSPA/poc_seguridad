#!/bin/bash
set -euo pipefail
sqlplus -L -s "UNIJUD_RUNTIME/$(tr -d '\r\n' < /opt/unijud/secrets/bd/UNIJUD_RUNTIME_PASSWORD)@//localhost:1521/UNIJUDPDB" @/tmp/oracle-runtime.sql
