#!/bin/bash

set -e

SCRIPT_DIR=$( cd -- "$( dirname -- "${BASH_SOURCE[0]}" )" &> /dev/null && pwd )

k6 run -e BASE_URL=http://localhost:8090 \
    -e USER_WEB_LOGIN=catherine.bailly \
    -e USER_WEB_PWD=EasyDemo \
    -e SCRAPBOOK_ID=5caa4f23-e141-401d-8071-093708c18683 \
    -e SCRAPBOOK_PAGE_ID=5a1eca9d-ea43-41f4-9717-556107914cda \
    -e DURATION=60s \
    $SCRIPT_DIR/../src/test/js/stresstest/scenarios/keepalive/index.js
