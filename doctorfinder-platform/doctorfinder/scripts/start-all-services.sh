#!/bin/bash
# ─────────────────────────────────────────────────────────────────────────────
# DoctorFinder Platform — Start All Services
# Usage: ./scripts/start-all-services.sh [--infra-only] [--services-only]
# ─────────────────────────────────────────────────────────────────────────────

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(dirname "$SCRIPT_DIR")"
SERVICES_DIR="$ROOT_DIR/services"

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; NC='\033[0m'
log()   { echo -e "${GREEN}[✓]${NC} $1"; }
warn()  { echo -e "${YELLOW}[!]${NC} $1"; }
error() { echo -e "${RED}[✗]${NC} $1"; }
info()  { echo -e "${BLUE}[i]${NC} $1"; }

# ─── Start Infrastructure ────────────────────────────────────────────────────

start_infra() {
    info "Starting infrastructure (PostgreSQL, Redis, Kafka, Elasticsearch)..."
    docker-compose -f "$ROOT_DIR/infrastructure/docker-compose.infra.yml" up -d

    info "Waiting for PostgreSQL to be ready..."
    until docker exec df-postgres pg_isready -U doctorfinder &>/dev/null; do
        printf '.'
        sleep 1
    done
    echo ""
    log "PostgreSQL is ready"

    info "Waiting for Redis..."
    until docker exec df-redis redis-cli --no-auth-warning -a df_redis_2024 ping &>/dev/null; do
        sleep 1
    done
    log "Redis is ready"

    info "Waiting for Elasticsearch..."
    until curl -s http://localhost:9200/_cluster/health &>/dev/null; do
        sleep 2
    done
    log "Elasticsearch is ready"

    info "Waiting for Kafka..."
    sleep 10   # Kafka needs extra time
    log "Kafka should be ready"
    log "Infrastructure started ✓"
}

# ─── Build All Services ───────────────────────────────────────────────────────

build_services() {
    info "Building all Spring Boot services..."
    for service in auth-service user-service doctor-service appointment-service payment-service notification-service search-service api-gateway; do
        info "Building $service..."
        (cd "$SERVICES_DIR/$service" && mvn clean package -DskipTests -q) && log "$service built"
    done
}

# ─── Start a Spring Boot Service ─────────────────────────────────────────────

start_service() {
    local name=$1
    local port=$2
    local jar="$SERVICES_DIR/$name/target/$name-1.0.0.jar"

    if [ ! -f "$jar" ]; then
        error "JAR not found for $name. Run build_services first."
        return 1
    fi

    info "Starting $name on port $port..."
    java -jar "$jar" \
        --spring.profiles.active=dev \
        --DB_HOST=localhost \
        --DB_PASSWORD=df_secret_2024 \
        --REDIS_HOST=localhost \
        --REDIS_PASSWORD=df_redis_2024 \
        --KAFKA_SERVERS=localhost:9092 \
        > "$ROOT_DIR/logs/$name.log" 2>&1 &

    echo $! > "$ROOT_DIR/logs/$name.pid"
    log "$name started (PID: $!, Log: logs/$name.log)"
}

# ─── Stop All ────────────────────────────────────────────────────────────────

stop_all() {
    info "Stopping all services..."
    for pidfile in "$ROOT_DIR/logs"/*.pid; do
        [ -f "$pidfile" ] || continue
        pid=$(cat "$pidfile")
        name=$(basename "$pidfile" .pid)
        kill "$pid" 2>/dev/null && log "Stopped $name" || warn "$name was not running"
        rm -f "$pidfile"
    done
    docker-compose -f "$ROOT_DIR/infrastructure/docker-compose.infra.yml" down
    log "All stopped"
}

# ─── Main ─────────────────────────────────────────────────────────────────────

mkdir -p "$ROOT_DIR/logs"

case "${1:-all}" in
    --infra-only)
        start_infra
        ;;
    --build-only)
        build_services
        ;;
    --stop)
        stop_all
        ;;
    all|"")
        start_infra
        build_services

        # Start in dependency order (with health-check waits)
        start_service "auth-service"        8081; sleep 8
        start_service "user-service"        8082; sleep 5
        start_service "doctor-service"      8083; sleep 5
        start_service "search-service"      8086; sleep 5
        start_service "appointment-service" 8084; sleep 5
        start_service "payment-service"     8085; sleep 5
        start_service "notification-service"8087; sleep 3
        start_service "api-gateway"         8080; sleep 8

        echo ""
        log "═══════════════════════════════════════════════"
        log "  DoctorFinder Platform is UP! 🚀"
        log "═══════════════════════════════════════════════"
        info "  API Gateway:   http://localhost:8080"
        info "  Swagger UI:    http://localhost:8081/swagger-ui.html"
        info "  Kafka UI:      http://localhost:8090"
        info "  MailDev:       http://localhost:1080"
        info "  Elasticsearch: http://localhost:9200"
        echo ""
        info "  Start frontend: cd frontend && npm run dev"
        info "  Frontend URL:   http://localhost:3000"
        info "  Stop all:       ./scripts/start-all-services.sh --stop"
        ;;
    *)
        echo "Usage: $0 [all|--infra-only|--build-only|--stop]"
        ;;
esac
