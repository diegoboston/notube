#!/usr/bin/env bash
set -euo pipefail

run() {
    echo "==> $*"
    "$@"
}

confirm() {
    local prompt="$1"
    local reply
    read -r -p "$prompt (y/n) " reply
    case "$reply" in
        [yY]|[yY][eE][sS]) return 0 ;;
        *) echo "Aborted."; exit 1 ;;
    esac
}

cd "$(dirname "$0")"

run rsync -avzP shared6:code/d-a/demo ..

echo
run git status
confirm "Proceed?"

echo
run git diff
confirm "Proceed?"

echo
run git add .

read -r -p "Commit message: " message
if [ "${#message}" -lt 10 ]; then
    echo "Commit message must be at least 10 characters. Aborted."
    exit 1
fi

run git commit -m "$message"
run git push origin main
