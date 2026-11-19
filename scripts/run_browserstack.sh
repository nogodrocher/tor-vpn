#!/bin/bash
set -e

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[0;33m'
NC='\033[0m'
BOLD='\033[1m'
TAB="$(printf '\t')"

function quit {
    echo -e "${RED}Task failed. $1 ${NC}"
    exit 1
}

function showtitle {
    echo -e "\n${BOLD}$1 ${NC}"
}

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Build a JUnit XML file from the session JSON. Used when BrowserStack has no report
# (e.g. the session is still running when we give up waiting).
function write_junit_from_json {
    local response="$1"
    local report_file="$2"

    printf '%s' "$response" | python3 "$SCRIPT_DIR/browserstack_report.py" generate - "$report_file" || true
}

function save_report {
    local session_id="$1"
    local response="$2"
    local dev_name
    dev_name=$(echo "$response" | jq -r '.device // "Device"' 2>/dev/null || echo "Device")
    local report_file="reports/${BUILD_ID}-${session_id}.xml"

    echo "Fetching report for session $session_id ($dev_name) and saving to $report_file"
    curl -s -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" -X GET "https://api-cloud.browserstack.com/app-automate/espresso/v2/builds/$BUILD_ID/sessions/$session_id/report" > "$report_file" || true

    # BrowserStack returns a JSON error (not XML) when the report is not ready.
    if ! python3 "$SCRIPT_DIR/browserstack_report.py" validate "$report_file" 2>/dev/null; then
        echo "BrowserStack report not available for session $session_id; generating it from the session JSON"
        rm -f "$report_file"
        write_junit_from_json "$response" "$report_file"
    fi

    if [[ -s "$report_file" ]]; then
        python3 "$SCRIPT_DIR/browserstack_report.py" tag "$report_file" "$dev_name"
    fi
}


# Start clean so CI only uploads and parses reports from this run.
rm -rf "reports"
mkdir -p "reports"

if [[ -e secrets.properties ]]; then
  source secrets.properties
else
  echo "Missing secrets.properties file. Make sure you provide \$BROWSER_STACK_USER_NAME and \$BROWSER_STACK_ACCESS_KEY by other means."
fi

if [[ -z $BROWSER_STACK_USER_NAME || -z $BROWSER_STACK_ACCESS_KEY ]]; then
  quit "Missing environment variables BROWSER_STACK_USER_NAME and BROWSER_STACK_ACCESS_KEY."
fi

APP_APK="$1"
TEST_APK="$2"

if [[ -z $APP_APK || -z $TEST_APK ]]; then
    quit "Usage: $0 <app-apk> <test-apk> [devices-json-array] [number-of-shards]"
fi

# Determine the BrowserStack device list. It can be set via:
#   1. A third positional argument, or
#   2. The BROWSERSTACK_DEVICES environment variable (defined in .gitlab-ci.yml).
# The value must be a JSON array of device strings.
DEFAULT_DEVICES='["Samsung Galaxy S20-10.0", "Google Pixel 7-13.0", "Google Pixel 8-14.0"]'
DEVICES="${3:-${BROWSERSTACK_DEVICES:-$DEFAULT_DEVICES}}"

# Optional test sharding for parallel execution on BrowserStack.
# https://www.browserstack.com/docs/app-automate/espresso/get-started-with-parallel-testing
SHARDS="${4:-${BROWSERSTACK_SHARDS:-}}"
if [[ -n $SHARDS ]]; then
    if ! [[ "$SHARDS" =~ ^[1-9][0-9]*$ ]]; then
        quit "BROWSERSTACK_SHARDS must be a positive integer (got: $SHARDS)"
    fi
    SHARDS_JSON=", \"shards\": {\"numberOfShards\": ${SHARDS}}"
else
    SHARDS_JSON=""
fi

if [[ ! -f $APP_APK ]]; then
    quit "App APK not found: $APP_APK"
fi

if [[ ! -f $TEST_APK ]]; then
    quit "Test APK not found: $TEST_APK"
fi

# Fail fast if the onionmasq native library is missing from the APK. Without it the
# app crashes in Application.onCreate and BrowserStack only reports "Could not start a session".
if ! unzip -l "$APP_APK" | grep -q 'lib/.*/libonionmasq_mobile.so'; then
    quit "$(basename "$APP_APK") is missing libonionmasq_mobile.so (broken onionmasq AAR?)"
fi

showtitle "Uploading App APK"
APP_URL=$(curl -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" \
-X POST "https://api-cloud.browserstack.com/app-automate/espresso/v2/app" \
-F "file=@$APP_APK" | jq -r .app_url)
echo "$APP_URL"

showtitle "Uploading Test APK"
TEST_APP_URL=$(curl -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" \
-X POST "https://api-cloud.browserstack.com/app-automate/espresso/v2/test-suite" \
-F "file=@$TEST_APK" | jq -r .test_suite_url)
echo "$TEST_APP_URL"

showtitle "Submit Espresso test"
BUILD_RESPONSE=$(curl -s -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" \
-X POST "https://api-cloud.browserstack.com/app-automate/espresso/v2/build" \
-d "{\"project\" : \"TorVPN\", \"app\": \"${APP_URL}\", \"testSuite\": \"${TEST_APP_URL}\", \"devices\": ${DEVICES}${SHARDS_JSON}}" \
-H "Content-Type: application/json")
BUILD_ID=$(echo "$BUILD_RESPONSE" | jq -r .build_id)
echo "BUILD_ID: $BUILD_ID"

if [[ -z $BUILD_ID || $BUILD_ID == "null" ]]; then
    echo "$BUILD_RESPONSE"
    quit "Failed to fetch build ID"
fi

showtitle "Get SESSION_ID"
SESSION_IDS=""
for (( session_attempt=1; session_attempt<=10; session_attempt++ )); do
    SESSION_IDS=$(curl -s -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" \
      -X GET "https://api-cloud.browserstack.com/app-automate/espresso/v2/builds/$BUILD_ID" | jq -r '.devices[].sessions[].id')
    echo "SESSION_ID (attempt $session_attempt/10): $SESSION_IDS"

    if [[ -n $SESSION_IDS ]]; then
        break
    fi

    if (( session_attempt < 10 )); then
        echo "No session IDs yet; retrying in 10s..."
        sleep 10
    fi
done

if [[ -z $SESSION_IDS ]]; then
    quit "Failed to fetch session IDs after 10 attempts"
fi

showtitle "Wait until Espresso tests finish"
SEEN_TESTS=""
TEST_FAILED=0
ACTIVE_SESSIONS="$SESSION_IDS"

# Wall-clock limit. Keep it below the GitLab job timeout, else the partial reports are lost.
TIMEOUT_MINUTES="${BROWSERSTACK_TIMEOUT_MINUTES:-50}"
DEADLINE=$((SECONDS + TIMEOUT_MINUTES * 60))

while [[ -n "${ACTIVE_SESSIONS//[[:space:]]/}" ]] && (( SECONDS < DEADLINE )); do
    STILL_ACTIVE=""

    # Loop through each SESSION_ID
    for SESSION_ID in $ACTIVE_SESSIONS; do
        # Make the curl request and capture the response
        response=$(curl -s -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" -X GET "https://api-cloud.browserstack.com/app-automate/espresso/v2/builds/$BUILD_ID/sessions/$SESSION_ID")

        # Errored sessions also carry an `.error` object, so check `.status` first and
        # treat the response as a fetch error only when it has no status.
        if ! echo "$response" | jq -e '.status' > /dev/null 2>&1; then
            echo "Error fetching build result for session $SESSION_ID: $response"
            STILL_ACTIVE="$STILL_ACTIVE $SESSION_ID"
            continue
        else
            # Stream completed test cases and print status updates
            while IFS="$TAB" read -r test_id status dev class log_url name; do
                [[ -z "$test_id" ]] && continue

                # Log each completed test case only once
                if [[ " $SEEN_TESTS " != *" $test_id "* ]]; then
                    SEEN_TESTS="$SEEN_TESTS $test_id"
                    STATUS_UPPER=$(echo "$status" | tr '[:lower:]' '[:upper:]')

                    # Append log URL if available for failed/errored tests
                    log_suffix=""
                    if [[ -n "$log_url" && "$log_url" != "null" ]]; then
                        log_suffix=" (Log: ${log_url})"
                    fi

                    # Print formatted status line with color indicators
                    case "$status" in
                        passed)
                            echo -e "  ${GREEN}✓ [${STATUS_UPPER}]${NC} [${dev}] ${class} > ${name}"
                            ;;
                        failed|error|timedout)
                            echo -e "  ${RED}✗ [${STATUS_UPPER}]${NC} [${dev}] ${class} > ${name}${log_suffix}"
                            ;;
                        *)
                            echo -e "  ${YELLOW}- [${STATUS_UPPER}]${NC} [${dev}] ${class} > ${name}"
                            ;;
                    esac
                fi
            # Parse completed test cases from BrowserStack JSON as tab-separated values (TSV)
            done < <(echo "$response" | jq -r '
                .device as $dev | .testcases.data[]? | .class as $class | .testcases[]? |
                select(.status == "passed" or .status == "failed" or .status == "error" or .status == "timedout" or .status == "skipped") |
                [(.id // ($dev + "#" + $class + "#" + .name)), .status, ($dev // "Device"), $class, (.instrumentation_log // "null"), .name] |
                @tsv
            ' 2>/dev/null)

            STATUS=$(echo "$response" | jq -r '.status // .browserstack_status')
            case "$STATUS" in
                running)
                    echo "$response" | jq -r '
                      .device as $dev |
                      .testcases as $tc |
                      if $tc and ($tc.count // 0) > 0 then
                        ($tc.status.passed // 0) as $p |
                        ($tc.status.failed // 0) as $f |
                        ($tc.status.skipped // 0) as $s |
                        ($tc.status.error // 0) as $err |
                        ($tc.status.timedout // 0) as $to |
                        ($tc.status.running // 0) as $r |
                        ($tc.status.queued // 0) as $q |
                        ($tc.count // 0) as $c |
                        ($p + $f + $s + $err + $to) as $done |
                        "[\($dev // "Device")] Progress: \($done)/\($c) tests completed (Passed: \($p), Failed: \($f), Running: \($r), Queued: \($q))"
                      else
                        "[\($dev // "Device")] Status: running..."
                      end
                    ' 2>/dev/null
                    STILL_ACTIVE="$STILL_ACTIVE $SESSION_ID"
                    ;;
                success|passed)
                    echo -e "${GREEN}SUCCESS${NC}"
                    echo "$response" | jq -r '
                      .device as $dev |
                      .testcases as $tc |
                      if $tc then
                        "[\($dev // "Device")] Total: \($tc.count // 0) | Passed: \($tc.status.passed // 0) | Failed: \($tc.status.failed // 0) | Skipped: \($tc.status.skipped // 0)"
                      else
                        "[\($dev // "Device")] All tests completed successfully."
                      end
                    ' 2>/dev/null
                    save_report "$SESSION_ID" "$response"
                    ;;
                failed)
                    echo -e "${RED}FAILED${NC}"
                    echo "$response" | jq -r '
                      .device as $dev |
                      .testcases as $tc |
                      if $tc then
                        "[\($dev // "Device")] Total: \($tc.count // 0) | Passed: \($tc.status.passed // 0) | Failed: \($tc.status.failed // 0) | Skipped: \($tc.status.skipped // 0)"
                      else
                        "[\($dev // "Device")] Test run failed."
                      end
                    ' 2>/dev/null
                    TEST_FAILED=$((TEST_FAILED + 1))
                    save_report "$SESSION_ID" "$response"
                    ;;
                *)
                    echo -e "${RED}ERROR (${STATUS})${NC}"
                    echo "$response" | jq -r '"[\(.device // "Device")] reason: \(.reason // "unknown") - \(.error.message // "no error message")"' 2>/dev/null
                    TEST_FAILED=$((TEST_FAILED + 1))
                    save_report "$SESSION_ID" "$response"
                    ;;
            esac
        fi
    done

    ACTIVE_SESSIONS="$STILL_ACTIVE"
    if [[ -n "$ACTIVE_SESSIONS" ]]; then
        sleep 10
    fi
done

if [[ -n "${ACTIVE_SESSIONS//[[:space:]]/}" ]]; then
    showtitle "Timed out after ${TIMEOUT_MINUTES} minutes; saving partial reports"
    for SESSION_ID in $ACTIVE_SESSIONS; do
        response=$(curl -s -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" -X GET "https://api-cloud.browserstack.com/app-automate/espresso/v2/builds/$BUILD_ID/sessions/$SESSION_ID" || true)
        save_report "$SESSION_ID" "$response"
    done

    echo "Stopping BrowserStack build $BUILD_ID"
    curl -s -u "$BROWSER_STACK_USER_NAME:$BROWSER_STACK_ACCESS_KEY" -X POST "https://api-cloud.browserstack.com/app-automate/espresso/v2/builds/$BUILD_ID/stop" > /dev/null || true

    quit "Timed out waiting for sessions:$ACTIVE_SESSIONS"
fi

if [[ $TEST_FAILED -gt 0 ]]; then
    quit "At least one test on $TEST_FAILED device(s) failed."
fi
