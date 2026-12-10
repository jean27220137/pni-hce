#!/bin/bash
# Crea bases de datos y usuarios separados por servicio (ADR-0012).
# Este script se ejecuta una sola vez al levantar el contenedor postgres
# con la variable POSTGRES_DB=pnihce y un volumen vacío.
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    CREATE USER mpi_user     WITH PASSWORD 'mpi_dev';
    CREATE USER audit_user   WITH PASSWORD 'audit_dev';
    CREATE USER consent_user WITH PASSWORD 'consent_dev';

    CREATE DATABASE mpi_db     WITH OWNER mpi_user;
    CREATE DATABASE audit_db   WITH OWNER audit_user;
    CREATE DATABASE consent_db WITH OWNER consent_user;
EOSQL

# Extensión uuid-ossp en cada base de datos (usada por gen_random_uuid())
for db in mpi_db audit_db consent_db; do
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$db" <<-EOSQL
      CREATE EXTENSION IF NOT EXISTS pgcrypto;
EOSQL
done
