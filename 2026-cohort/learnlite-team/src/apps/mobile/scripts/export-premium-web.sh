#!/usr/bin/env bash
set -Eeuo pipefail

OUT="${1:?Provide web output directory}"

npx expo export --platform web --output-dir "$OUT"

mkdir -p "$OUT/brand"

cp assets/brand/logo.svg "$OUT/brand/"
cp assets/landing/*.png "$OUT/brand/"

python3 - "$OUT" <<'PY'
import re
import sys
from pathlib import Path

p = Path(sys.argv[1]) / "index.html"
s = p.read_text()

s = re.sub(r"<title>.*?</title>", "", s, flags=re.I | re.S)
s = re.sub(
    r'<link\b[^>]*rel=["\'](?:shortcut icon|icon)["\'][^>]*>',
    "",
    s,
    flags=re.I
)

head = '''
<title>LearnLite | Learn Anywhere. Teach Everywhere.</title>
<meta name="description" content="LearnLite is an offline-first, AI-assisted learning platform for students and educators with limited internet connectivity.">
<meta name="theme-color" content="#2458EB">
<link rel="icon" type="image/svg+xml" href="/brand/logo.svg">
<meta property="og:title" content="LearnLite | Learn Anywhere. Teach Everywhere.">
<meta property="og:description" content="Learn anywhere. Teach everywhere. Accessible education beyond internet connectivity.">
<link rel="canonical" href="https://learnlite-edu.web.app/">
<meta property="og:type" content="website">
<meta property="og:url" content="https://learnlite-edu.web.app">
<meta property="og:image" content="https://learnlite-edu.web.app/brand/02-student-dashboard.png">
'''

assert "</head>" in s
p.write_text(s.replace("</head>", head + "</head>", 1))

print("PASS: Website branding, favicon and metadata")
PY
