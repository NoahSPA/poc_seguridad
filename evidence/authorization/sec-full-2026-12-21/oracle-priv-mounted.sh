#!/bin/bash
set -euo pipefail
echo APP_SESSION
sqlplus -L -s "UNIJUD_APP/$(tr -d '\r\n' < /opt/unijud/secrets/bd/ORACLE_JUDICIAL_PASSWORD)@//localhost:1521/UNIJUDPDB" @/tmp/oracle-priv.sql
echo WRITER_SESSION
sqlplus -L -s "AUDIT_WRITER/$(tr -d '\r\n' < /opt/unijud/secrets/bd/POC_AUDIT_DB_WRITER_PASSWORD)@//localhost:1521/UNIJUDPDB" @/tmp/oracle-priv.sql
