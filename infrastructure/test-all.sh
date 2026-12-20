
#!/bin/bash

# =====================================================
# CHALLENGEHUB - INTEGRATION TESTS
# =====================================================

BASE="http://localhost:8080"
KC="http://localhost:8180/realms/challengehub/protocol/openid-connect/token"
CLIENT="challengehub-frontend"

PASS_PART1="part1"
PASS_ADMIN='Admin#2026'
PASS_ORGA="orga1"

ORGA_ID="93ead536-90a2-4559-98f4-416aedd12e80"

TOTAL=0
PASSED=0
FAILED=0

HACK_ID=""
TEAM_ID=""
INVITATION_ID=""

# -----------------------------------------------------
# AUTHENTICATION
# -----------------------------------------------------

echo "=========================================="
echo "       KEYCLOAK AUTHENTICATION"
echo "=========================================="

get_token() {
    curl -sS -X POST "$KC" \
        -d "grant_type=password" \
        -d "client_id=$CLIENT" \
        --data-urlencode "username=$1" \
        --data-urlencode "password=$2" |
        jq -r '.access_token // empty'
}

PART1_TOKEN=$(get_token "part1" "$PASS_PART1")
ADMIN_TOKEN=$(get_token "admin1" "$PASS_ADMIN")
ORGA_TOKEN=$(get_token "orga1" "$PASS_ORGA")

for item in \
    "PARTICIPANT:$PART1_TOKEN" \
    "ADMIN:$ADMIN_TOKEN" \
    "ORGANISATEUR:$ORGA_TOKEN"
do
    name="${item%%:*}"
    token="${item#*:}"

    if [ -n "$token" ]; then
        echo "[OK] $name token generated"
    else
        echo "[FAIL] $name authentication failed"
        exit 1
    fi
done

# -----------------------------------------------------
# REQUEST FUNCTION
# -----------------------------------------------------

request() {
    METHOD="$1"
    ENDPOINT="$2"
    TOKEN="$3"
    BODY="$4"
    EXPECTED="$5"
    DESCRIPTION="$6"

    TOTAL=$((TOTAL + 1))

    echo
    echo "------------------------------------------"
    echo "TEST: $DESCRIPTION"
    echo "$METHOD $ENDPOINT"
    echo "EXPECTED: $EXPECTED"

    TMP_FILE=$(mktemp)

    if [ -n "$TOKEN" ]; then
        if [ -n "$BODY" ]; then
            STATUS=$(curl -sS -o "$TMP_FILE" -w "%{http_code}" \
                -X "$METHOD" "$BASE$ENDPOINT" \
                -H "Authorization: Bearer $TOKEN" \
                -H "Content-Type: application/json" \
                -H "Accept: application/json" \
                -d "$BODY")
        else
            STATUS=$(curl -sS -o "$TMP_FILE" -w "%{http_code}" \
                -X "$METHOD" "$BASE$ENDPOINT" \
                -H "Authorization: Bearer $TOKEN" \
                -H "Accept: application/json")
        fi
    else
        if [ -n "$BODY" ]; then
            STATUS=$(curl -sS -o "$TMP_FILE" -w "%{http_code}" \
                -X "$METHOD" "$BASE$ENDPOINT" \
                -H "Content-Type: application/json" \
                -d "$BODY")
        else
            STATUS=$(curl -sS -o "$TMP_FILE" -w "%{http_code}" \
                -X "$METHOD" "$BASE$ENDPOINT")
        fi
    fi

    echo "ACTUAL: $STATUS"

    if [[ ",$EXPECTED," == *",$STATUS,"* ]]; then
        echo "[PASS]"
        PASSED=$((PASSED + 1))
    else
        echo "[FAIL]"
        FAILED=$((FAILED + 1))
    fi

    if [ -s "$TMP_FILE" ]; then
        jq . "$TMP_FILE" 2>/dev/null || cat "$TMP_FILE"
    fi

    RESPONSE=$(cat "$TMP_FILE")
    rm -f "$TMP_FILE"
}

# -----------------------------------------------------
# HACKATHON APIs
# -----------------------------------------------------

echo
echo "========== HACKATHON APIs =========="

request GET "/api/hackathons" "" "" "200" \
    "List hackathons"

request GET "/api/hackathons/1" "" "" "200" \
    "Get hackathon details"

CREATE_BODY=$(cat <<EOF
{
  "titre": "Shell Integration Test",
  "description": "Automated API testing",
  "organisateurId": "$ORGA_ID",
  "dateDebut": "2027-02-20T09:00:00",
  "dureeHeures": 48,
  "tailleMaxEquipe": 4,
  "prix": 0
}
EOF
)

request POST "/api/hackathons" "$PART1_TOKEN" "$CREATE_BODY" "403" \
    "Participant cannot create hackathon"

request POST "/api/hackathons" "" "$CREATE_BODY" "401" \
    "Create without token"

request POST "/api/hackathons" "$ORGA_TOKEN" "$CREATE_BODY" "201" \
    "Create hackathon"

HACK_ID=$(echo "$RESPONSE" | jq -r '.id // empty')
echo "[INFO] HACK_ID=$HACK_ID"

if [ -z "$HACK_ID" ]; then
    echo "[ERROR] Hackathon creation failed. Stopping dependent tests."
    exit 1
fi

request GET "/api/hackathons/$HACK_ID" "$ORGA_TOKEN" "" "200" \
    "Get created hackathon"

UPDATE_BODY=$(cat <<EOF
{
  "titre": "Shell Integration Test Updated",
  "description": "Updated by Bash",
  "organisateurId": "$ORGA_ID",
  "dateDebut": "2027-02-20T09:00:00",
  "dureeHeures": 48,
  "tailleMaxEquipe": 4,
  "prix": 0
}
EOF
)

request PUT "/api/hackathons/$HACK_ID" "$ORGA_TOKEN" "$UPDATE_BODY" "200,204" \
    "Update hackathon"

request PATCH "/api/hackathons/$HACK_ID/statut" "$ORGA_TOKEN" \
    '{"statut":"INSCRIPTIONS_OUVERTES"}' "200,204" \
    "Open registrations"

# -----------------------------------------------------
# TEAM APIs
# -----------------------------------------------------

echo
echo "========== EQUIPE APIs =========="

TEAM_BODY='{
  "nom": "Shell Test Team"
}'

request POST "/api/equipes" "$PART1_TOKEN" "$TEAM_BODY" "201" \
    "Create team"

TEAM_ID=$(echo "$RESPONSE" | jq -r '.id // empty')
echo "[INFO] TEAM_ID=$TEAM_ID"

if [ -z "$TEAM_ID" ]; then
    echo "[ERROR] Team creation failed. Stopping dependent tests."
    exit 1
fi

request GET "/api/equipes/$TEAM_ID" "$PART1_TOKEN" "" "200" \
    "Get team details"

# Invite ORGANISATEUR using the MS1 user UUID
INVITE_BODY=$(cat <<EOF
{
  "utilisateurId": "$ORGA_ID"
}
EOF
)

request POST "/api/equipes/$TEAM_ID/invitations" \
    "$PART1_TOKEN" "$INVITE_BODY" "200,201" \
    "Invite organizer"

INVITATION_ID=$(echo "$RESPONSE" | jq -r '.id // empty')
echo "[INFO] INVITATION_ID=$INVITATION_ID"

if [ -n "$INVITATION_ID" ]; then
    # The invited user must accept with their own token
    request POST "/api/equipes/$TEAM_ID/invitations/$INVITATION_ID/accepter" \
        "$ORGA_TOKEN" "" "200,204" \
        "Accept invitation as invited user"
else
    echo "[WARNING] Invitation ID missing; acceptance skipped."
fi

request GET "/api/equipes/$TEAM_ID" "$PART1_TOKEN" "" "200" \
    "Get team after invitation"

# -----------------------------------------------------
# INSCRIPTION APIs
# -----------------------------------------------------

echo
echo "========== INSCRIPTION APIs =========="

INSCRIPTION_BODY=$(cat <<EOF
{
  "equipeId": $TEAM_ID,
  "hackathonId": $HACK_ID
}
EOF
)

request POST "/api/inscriptions" "$PART1_TOKEN" "$INSCRIPTION_BODY" "201" \
    "Register team"

request GET "/api/inscriptions?equipeId=$TEAM_ID&hackathonId=$HACK_ID" \
    "$PART1_TOKEN" "" "200" \
    "Get registration"

# -----------------------------------------------------
# HACKATHON LIFECYCLE
# -----------------------------------------------------

echo
echo "========== HACKATHON LIFECYCLE =========="

request PATCH "/api/hackathons/$HACK_ID/statut" "$ORGA_TOKEN" \
    '{"statut":"EN_COURS"}' "200,204" \
    "Start hackathon"

request PATCH "/api/hackathons/$HACK_ID/statut" "$ORGA_TOKEN" \
    '{"statut":"CLOTURE"}' "200,204" \
    "Close hackathon"

# -----------------------------------------------------
# SECURITY APIs
# -----------------------------------------------------

echo
echo "========== SECURITY APIs =========="

# Valid payload: authorization should be the reason for rejection
request POST "/api/hackathons" "$PART1_TOKEN" "$CREATE_BODY" "403" \
    "Participant forbidden from creating hackathon"

request GET "/api/hackathons" "" "" "200" \
    "Public hackathon listing"

# -----------------------------------------------------
# FINAL REPORT
# -----------------------------------------------------

echo
echo "=========================================="
echo "              FINAL REPORT"
echo "=========================================="
echo "TOTAL          : $TOTAL"
echo "PASSED         : $PASSED"
echo "FAILED         : $FAILED"
echo "HACK ID        : $HACK_ID"
echo "TEAM ID        : $TEAM_ID"
echo "INVITATION ID  : $INVITATION_ID"
echo "=========================================="

if [ "$FAILED" -eq 0 ]; then
    echo "[SUCCESS] All tests passed."
    exit 0
else
    echo "[WARNING] Some tests failed."
    exit 1
fi
