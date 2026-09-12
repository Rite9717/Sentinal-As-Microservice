#!/bin/sh
set -eu

require_safe_secret() {
  name="$1"
  eval "value=\${$name:-}"
  if [ -z "$value" ]; then
    echo "$name is required" >&2
    exit 1
  fi
  case "$value" in
    *[!A-Za-z0-9_@%+=.,:-]*)
      echo "$name contains unsupported characters for local database bootstrap" >&2
      exit 1
      ;;
  esac
}

for secret in AUTH_DB_PASSWORD INSTANCE_DB_PASSWORD MONITORING_DB_PASSWORD INCIDENT_DB_PASSWORD REMEDIATION_DB_PASSWORD; do
  require_safe_secret "$secret"
done

mysql --protocol=socket -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS sentinal_auth CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS sentinal_instance CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS sentinal_monitoring CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS sentinal_incident CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS sentinal_remediation CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'sentinal_auth'@'%' IDENTIFIED BY '${AUTH_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'sentinal_instance'@'%' IDENTIFIED BY '${INSTANCE_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'sentinal_monitoring'@'%' IDENTIFIED BY '${MONITORING_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'sentinal_incident'@'%' IDENTIFIED BY '${INCIDENT_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'sentinal_remediation'@'%' IDENTIFIED BY '${REMEDIATION_DB_PASSWORD}';

GRANT ALL PRIVILEGES ON sentinal_auth.* TO 'sentinal_auth'@'%';
GRANT ALL PRIVILEGES ON sentinal_instance.* TO 'sentinal_instance'@'%';
GRANT ALL PRIVILEGES ON sentinal_monitoring.* TO 'sentinal_monitoring'@'%';
GRANT ALL PRIVILEGES ON sentinal_incident.* TO 'sentinal_incident'@'%';
GRANT ALL PRIVILEGES ON sentinal_remediation.* TO 'sentinal_remediation'@'%';
FLUSH PRIVILEGES;
SQL
