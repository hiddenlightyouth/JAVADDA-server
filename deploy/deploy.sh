#!/usr/bin/env bash
# 서버에서 root로 돌아요. 새 이미지로 바꾸고, 응답이 없으면 직전 이미지로 되돌려요.
# 쓰는 법: deploy.sh <이미지>
set -euo pipefail

IMAGE=${1:?이미지 이름이 필요해요}

SCRIPT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
APP_DIR=${APP_DIR:-/opt/javadda}
HEALTH_URL=${HEALTH_URL:-http://127.0.0.1:8080/api/v1/config}
HEALTH_TIMEOUT=${HEALTH_TIMEOUT:-180}
BATCH_STARTED="Started JavaddaBatchApplication"

IMAGE_FILE="$APP_DIR/image.env"

log() { echo "[deploy] $*"; }
fail() { echo "[deploy] 실패: $*" >&2; exit 1; }

compose() {
  docker compose --project-name javadda --project-directory "$APP_DIR" \
    -f "$APP_DIR/docker-compose.yml" --env-file "$APP_DIR/.env" --env-file "$IMAGE_FILE" "$@"
}

prepare_server() {
  docker compose version >/dev/null 2>&1 || fail "Docker Compose가 없어요. 서버에 Docker를 먼저 설치해요"

  mkdir -p "$APP_DIR"
  cp "$SCRIPT_DIR/docker-compose.yml" "$APP_DIR/docker-compose.yml"

  if [ ! -f "$APP_DIR/.env" ]; then
    cp "$SCRIPT_DIR/env.example" "$APP_DIR/env.example"
    fail "$APP_DIR/.env가 없어요. $APP_DIR/env.example을 복사해 값을 채운 뒤 다시 배포해요"
  fi
  chmod 600 "$APP_DIR/.env"
}

is_healthy() {
  local deadline=$((SECONDS + HEALTH_TIMEOUT))
  while [ "$SECONDS" -lt "$deadline" ]; do
    curl -fsS -o /dev/null --max-time 3 "$HEALTH_URL" && return 0
    sleep 3
  done
  return 1
}

# 배치는 웹 서버가 없어서, 컨테이너가 떠 있고 시작 로그를 남겼는지로 봐요.
batch_is_healthy() {
  local deadline=$((SECONDS + HEALTH_TIMEOUT))
  while [ "$SECONDS" -lt "$deadline" ]; do
    local id
    id=$(compose ps -q batch)
    if [ -n "$id" ] && [ "$(docker inspect -f '{{.State.Running}}' "$id" 2>/dev/null)" = "true" ] \
        && compose logs batch 2>/dev/null | grep -q "$BATCH_STARTED"; then
      return 0
    fi
    sleep 3
  done
  return 1
}

switch_to() {
  echo "IMAGE=$1" > "$IMAGE_FILE"
  compose up -d --remove-orphans
}

prepare_server

previous=$(sed -n 's/^IMAGE=//p' "$IMAGE_FILE" 2>/dev/null || true)

log "$IMAGE 받기"
docker pull "$IMAGE"

log "새 이미지로 바꿔요"
switch_to "$IMAGE"

if is_healthy && batch_is_healthy; then
  docker image prune -af --filter "until=168h" >/dev/null
  log "배포 끝: $HEALTH_URL 응답과 배치 시작 확인"
  exit 0
fi

log "${HEALTH_TIMEOUT}초 안에 API나 배치가 뜨지 않았어요. 최근 로그:"
compose logs --tail 60 app batch || true

if [ -z "$previous" ]; then
  compose stop app batch || true
  fail "첫 배포라 되돌릴 이미지가 없어요"
fi

log "직전 이미지 ${previous}로 되돌려요"
switch_to "$previous"
# 배치를 나누기 전 이미지에는 batch.jar가 없어요(그때는 API가 모으기도 했어요). 그러면 배치는 멈춰 둬요.
if ! docker run --rm --entrypoint test "$previous" -f /app/batch.jar; then
  log "직전 이미지에 배치가 없어서 배치를 멈춰요"
  compose stop batch || true
fi
is_healthy || fail "되돌린 이미지도 응답이 없어요. 서버를 직접 확인해야 해요"
fail "새 이미지를 띄우지 못해서 직전 이미지로 되돌렸어요"
