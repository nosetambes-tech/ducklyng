#!/usr/bin/env bash
# Descarga llama.cpp en ./llama.cpp en la versión (tag) fijada.
# Cambia la versión así:  LLAMA_CPP_TAG=bXXXXX ./scripts/fetch-llama.sh
set -euo pipefail

TAG="${LLAMA_CPP_TAG:-b13442}"
cd "$(dirname "$0")/.."

if [ -d llama.cpp/.git ]; then
  echo "llama.cpp ya existe; cambiando a $TAG"
  git -C llama.cpp fetch --depth 1 origin "refs/tags/$TAG:refs/tags/$TAG"
  git -C llama.cpp checkout --quiet "$TAG"
else
  # Reintenta: GitHub a veces corta la conexión a mitad de la descarga.
  for attempt in 1 2 3 4; do
    rm -rf llama.cpp
    if git clone --depth 1 --branch "$TAG" https://github.com/ggml-org/llama.cpp llama.cpp; then
      break
    fi
    if [ "$attempt" = 4 ]; then echo "No se pudo descargar llama.cpp" >&2; exit 1; fi
    echo "Intento $attempt falló; reintentando en 10 s..."
    sleep 10
  done
fi
echo "llama.cpp listo en $(pwd)/llama.cpp ($TAG)"
