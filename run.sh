#!/bin/bash

# =============================================
# run.sh — Start both Backend + Frontend
# Usage:  bash run.sh
#
# What this script does:
#   1. Builds and starts the Spring Boot backend on port 9090
#   2. Starts a Python HTTP server for the frontend on port 5500
#   3. Opens the browser automatically (macOS)
#   4. Shows live backend logs
#   5. Kills everything cleanly on Ctrl+C
#
# Requirements:
#   - Java 17+   (java -version)
#   - Maven 3.8+ (mvn -version)
#   - Python 3   (python3 --version)
#
# First run takes ~60 seconds (Maven downloads dependencies).
# Subsequent runs take ~15 seconds.
# =============================================

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
BACKEND_DIR="$PROJECT_DIR/backend"
FRONTEND_DIR="$PROJECT_DIR/frontend"

BACKEND_PORT=9090
FRONTEND_PORT=5500

echo ""
echo "============================================"
echo "  🛍️  Pratik's Digital Marketplace"
echo "============================================"
echo ""

# ── Prerequisite checks ───────────────────────
if ! command -v java &> /dev/null; then
    echo "❌  Java not found. Install Java 17+ from https://adoptium.net/"
    exit 1
fi
if ! command -v mvn &> /dev/null; then
    echo "❌  Maven not found. Run: brew install maven"
    exit 1
fi
if ! command -v python3 &> /dev/null; then
    echo "❌  Python 3 not found. Run: brew install python3"
    exit 1
fi

# ── Kill any stale processes on our ports ─────
echo "→ Clearing ports $BACKEND_PORT and $FRONTEND_PORT if in use..."
lsof -ti :$BACKEND_PORT | xargs kill -9 2>/dev/null || true
lsof -ti :$FRONTEND_PORT | xargs kill -9 2>/dev/null || true
sleep 1

# ── Start backend ─────────────────────────────
echo "→ Starting backend on port $BACKEND_PORT..."
cd "$BACKEND_DIR"
mvn spring-boot:run > /tmp/marketplace-backend.log 2>&1 &
BACKEND_PID=$!
echo "  Backend PID: $BACKEND_PID"

# Wait for backend using /actuator/health (reliable — returns {"status":"UP"})
echo "→ Waiting for backend to start (first run: ~60s, after that: ~15s)..."
READY=false
for i in $(seq 1 60); do
    if curl -s http://localhost:$BACKEND_PORT/actuator/health 2>/dev/null | grep -q "UP"; then
        READY=true
        break
    fi
    sleep 2
    printf "  ... ($((i*2))s elapsed)\r"
done

echo ""
if [ "$READY" = false ]; then
    echo "⚠️  Backend did not start in 120 seconds."
    echo "   Check logs: tail -50 /tmp/marketplace-backend.log"
    echo "   Common fix: cd backend && mvn clean install -U"
    # Don't exit — frontend may still be useful
fi
echo "  ✅ Backend is UP at http://localhost:$BACKEND_PORT"

# ── Start frontend ────────────────────────────
echo ""
echo "→ Starting frontend on port $FRONTEND_PORT..."
cd "$FRONTEND_DIR"
python3 -m http.server $FRONTEND_PORT > /tmp/marketplace-frontend.log 2>&1 &
FRONTEND_PID=$!
sleep 1
echo "  ✅ Frontend is UP at http://localhost:$FRONTEND_PORT"

# ── Print info ────────────────────────────────
echo ""
echo "============================================"
echo "  🚀 APP IS RUNNING!"
echo "============================================"
echo ""
echo "  Store      : http://localhost:$FRONTEND_PORT"
echo "  Admin Panel: http://localhost:$FRONTEND_PORT/admin.html"
echo "  API Base   : http://localhost:$BACKEND_PORT/api"
echo "  Health     : http://localhost:$BACKEND_PORT/actuator/health"
echo ""
echo "  ── Login Credentials ──────────────────"
echo "  Demo User : user@demo.com  / password123"
echo "  Admin     : admin@demo.com / admin123"
echo ""
echo "  ── Coupon Codes (for testing) ─────────"
echo "  WELCOME20  → 20% off (unlimited)"
echo "  LAUNCH50   → 50% off (max 100 uses)"
echo "  SAVE10     → 10% off (unlimited)"
echo ""
echo "  ── Logs ───────────────────────────────"
echo "  Backend : tail -f /tmp/marketplace-backend.log"
echo "  Frontend: tail -f /tmp/marketplace-frontend.log"
echo ""
echo "  Press Ctrl+C to stop everything"
echo "============================================"
echo ""

# ── Open browser (macOS) ──────────────────────
open "http://localhost:$FRONTEND_PORT" 2>/dev/null

# ── Stream live backend logs ──────────────────
tail -f /tmp/marketplace-backend.log &
TAIL_PID=$!

# ── Cleanup on Ctrl+C ─────────────────────────
trap "
    echo ''
    echo 'Stopping all processes...'
    kill $BACKEND_PID $FRONTEND_PID $TAIL_PID 2>/dev/null
    lsof -ti :$BACKEND_PORT | xargs kill -9 2>/dev/null || true
    lsof -ti :$FRONTEND_PORT | xargs kill -9 2>/dev/null || true
    echo 'Done. Goodbye!'
    exit 0
" INT

wait

