#!/bin/zsh

set -e
cd -- "${0:A:h}"

if [[ ! -r .env ]]; then
  print -u2 -- "back/.env 파일이 필요합니다. back/.env.example을 참고해 만들어 주세요."
  exit 1
fi

# 로컬 설정을 Spring Boot 실행 프로세스에 전달한다.
set -a
source ./.env
set +a

export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
export SERVER_PORT="${SERVER_PORT:-8081}"
exec ./gradlew bootRun
