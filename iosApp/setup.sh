#!/bin/sh
# Downloads what the iOS app carries inside it. Run once before opening the Xcode project.
set -e
cd "$(dirname "$0")"

PYTHON_URL=https://github.com/beeware/Python-Apple-support/releases/download/3.13-b13/Python-3.13-iOS-support.b13.tar.gz
PYTHON_SHA=d1f95f95137a4b91dc0cbe9b99ddfc0a78918dde883c7fbe7147074a5e715274

curl -fL --retry 5 -o python.tar.gz "$PYTHON_URL"
echo "$PYTHON_SHA  python.tar.gz" | shasum -a 256 -c
rm -rf Python.xcframework
tar xzf python.tar.gz Python.xcframework 2>/dev/null || tar xzf python.tar.gz ./Python.xcframework
rm python.tar.gz

curl -fL --retry 5 -o python/yt-dlp https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp
curl -fL --retry 5 -o python/cacert.pem https://curl.se/ca/cacert.pem
echo "Ready. Open iosApp.xcodeproj."
