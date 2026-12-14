#!/bin/sh
git add -A
git commit -m "${1:-update}" || true
git push origin main
