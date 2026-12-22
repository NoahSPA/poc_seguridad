#!/bin/bash
set -euo pipefail
sqlplus -L -s "UNIJUD_APP/$(tr -d '\r\n' < /opt/unijud/secrets/bd/ORACLE_JUDICIAL_PASSWORD)@//localhost:1521/UNIJUDPDB" @/tmp/oracle-parcial.sql
