#!/bin/sh
# Run this after every change to index.html: stamps the build time (shown in More) and copies the file to the two app folders.
cd "$(dirname "$0")" || exit 1
sed -i "s/APP_BUILD='[^']*'/APP_BUILD='$(date -u +'%Y-%m-%d %H:%M') UTC'/" index.html
cp index.html app/www/index.html
cp index.html app/android/app/src/main/assets/public/index.html
cmp index.html app/www/index.html && cmp index.html app/android/app/src/main/assets/public/index.html && grep -o "APP_BUILD='[^']*'" index.html
