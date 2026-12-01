#!/usr/bin/env bash
# Copia modelos, texturas e lang do JAR original para src/main/resources.
# Uso: ./setup-assets.sh caminho/para/omz-1_0_0.jar
set -euo pipefail
JAR="${1:-../omz-mod/mod/omz-1_0_0.jar}"
[ -f "$JAR" ] || { echo "JAR não encontrado: $JAR"; exit 1; }
unzip -q -o "$JAR" 'assets/*' -d src/main/resources
echo "OK: assets copiados de $JAR"
