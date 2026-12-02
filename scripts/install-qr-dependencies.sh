#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p lib

# Pinned Maven Central artifacts. Existing matching files need no network access.
install_artifact() {
    local artifact="$1" expected="$2"
    local target="lib/zxing-$artifact-3.5.4.jar"
    if [[ -f "$target" ]] && echo "$expected  $target" | sha256sum --check --status; then
        echo "$target : OK"
        return
    fi
    local temporary
    temporary=$(mktemp "lib/.zxing-download.XXXXXX")
    if ! curl --fail --location --silent --show-error \
        "https://repo.maven.apache.org/maven2/com/google/zxing/$artifact/3.5.4/$artifact-3.5.4.jar" \
        --output "$temporary"; then
        rm -f "$temporary"
        return 1
    fi
    if ! echo "$expected  $temporary" | sha256sum --check --status; then
        echo "Checksum incorrect : $artifact" >&2
        rm -f "$temporary"
        return 1
    fi
    mv "$temporary" "$target"
    echo "$target : installé"
}

install_artifact core 71de5d89341b5fcf5dd89da7f44e84d825d0e084cdf3ec77c9abe26b0f0ceb13
install_artifact javase 1966831f473d72ff7720578419ab113f6417a97234a1710d2bccc650f5ae0c12
