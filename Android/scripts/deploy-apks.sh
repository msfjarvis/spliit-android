#!/usr/bin/env bash
set -euo pipefail

if (($# == 0)); then
	printf 'Usage: %s APK [APK ...]\n' "$0" >&2
	exit 2
fi

for apk in "$@"; do
	if [[ ! -f "$apk" || "$apk" != *.apk ]]; then
		printf 'Not an APK file: %s\n' "$apk" >&2
		exit 2
	fi
done

rsync -av -- "$@" msfjarvis@wailord:/var/lib/file_share/
