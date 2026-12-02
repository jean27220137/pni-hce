#!/usr/bin/env bash
# =================================================================
# Genera la PKI de desarrollo del prototipo PNI-HCE.
#
# Crea:
#   - CA raíz "PNI-HCE Development CA" (RSA 4096, 10 años)
#   - Certificados de médicos (RSA 2048, 2 años) firmados por la CA
#   - Formatos: PEM (para JWS) y PKCS#12 (para keystore Java)
#
# Uso:   bash infra/pki/gen-ca.sh
# Salida:   infra/pki/out/
#
# IMPORTANTE: esta CA NO tiene validez legal. Es solo para el prototipo.
# =================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
OUT="${ROOT_DIR}/out"
CONF="${ROOT_DIR}/openssl.cnf"

# Evita que OpenSSL de Windows busque .cnf en rutas hardcoded (p.ej. PostgreSQL).
# cygpath convierte el path MSYS "/c/..." al path Windows "C:/..." que openssl.exe entiende.
if command -v cygpath >/dev/null 2>&1; then
  export OPENSSL_CONF="$(cygpath -w "${CONF}")"
else
  export OPENSSL_CONF="${CONF}"
fi
# Evita que Git Bash / MSYS convierta los args "/C=PE/..." a rutas Windows
export MSYS_NO_PATHCONV=1
export MSYS2_ARG_CONV_EXCL="*"

mkdir -p "${OUT}"
cd "${OUT}"

# -----------------------------------------------------------------
# 1. CA raíz
# -----------------------------------------------------------------
if [[ ! -f ca.key.pem ]]; then
  echo "▶ Generando llave privada de la CA raíz…"
  openssl genrsa -out ca.key.pem 4096
fi

if [[ ! -f ca.cert.pem ]]; then
  echo "▶ Generando certificado auto-firmado de la CA raíz…"
  openssl req -x509 -new -nodes \
    -key ca.key.pem \
    -sha256 \
    -days 3650 \
    -out ca.cert.pem \
    -subj "/C=PE/ST=Ayacucho/L=Ayacucho/O=PNI-HCE Development CA/OU=Prototipo academico UNSCH/CN=PNI-HCE Development Root CA"
fi

# -----------------------------------------------------------------
# 2. Función auxiliar para emitir un certificado de médico
#
#    Uso: emitir_medico <cmp> <dni> <nombre_completo> <establecimiento>
# -----------------------------------------------------------------
emitir_medico() {
  local cmp="$1"
  local dni="$2"
  local nombre="$3"
  local estab="$4"
  local base="medico_cmp_${cmp}"

  if [[ -f "${base}.cert.pem" ]]; then
    echo "✓ ${base}.cert.pem ya existe — saltando."
    return
  fi

  echo "▶ Emitiendo certificado para ${nombre} (CMP ${cmp})…"

  openssl genrsa -out "${base}.key.pem" 2048 2>/dev/null

  openssl req -new \
    -key "${base}.key.pem" \
    -out "${base}.csr.pem" \
    -subj "/C=PE/ST=Ayacucho/L=Ayacucho/O=${estab}/OU=Profesional Medico/CN=${nombre}/serialNumber=CMP:${cmp}/UID=DNI:${dni}" 2>/dev/null

  local ext_file="${base}.ext"
  cat > "${ext_file}" <<EOF
keyUsage=digitalSignature,nonRepudiation
extendedKeyUsage=clientAuth,emailProtection
EOF

  openssl x509 -req -sha256 \
    -in "${base}.csr.pem" \
    -CA ca.cert.pem -CAkey ca.key.pem -CAcreateserial \
    -out "${base}.cert.pem" \
    -days 730 \
    -extfile "${ext_file}" 2>/dev/null
  rm -f "${ext_file}"

  # Keystore PKCS#12 (útil para integraciones Java si fuera necesario)
  openssl pkcs12 -export \
    -in "${base}.cert.pem" -inkey "${base}.key.pem" \
    -certfile ca.cert.pem \
    -name "${base}" \
    -out "${base}.p12" \
    -passout pass:changeit 2>/dev/null

  rm -f "${base}.csr.pem"
  echo "   ✓ ${base}.cert.pem · ${base}.key.pem · ${base}.p12"
}

# -----------------------------------------------------------------
# 3. Emisión de certificados de médicos ficticios
# -----------------------------------------------------------------
emitir_medico "12345" "71234567" "Juan Perez Flores"           "Puesto de Salud San Juan Bautista"
emitir_medico "67890" "45678901" "Maria Torres Quispe"         "Clinica Santa Maria"
emitir_medico "33333" "48900123" "Carlos Ramirez Huaman"       "Clinica Santa Maria"

# -----------------------------------------------------------------
# 4. Resumen
# -----------------------------------------------------------------
echo ""
echo "=============================================="
echo "PKI de desarrollo generada en: ${OUT}"
echo "----------------------------------------------"
ls -1 "${OUT}" | sed 's/^/  /'
echo "=============================================="
echo "Contraseña de los .p12: changeit"
echo "NOTA: Esta CA NO tiene validez legal. Solo prototipo."
