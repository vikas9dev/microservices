#!/usr/bin/env bash
# Creates the PeopleBank setup in Keycloak (part 09), so a new machine needs no clicks:
#   - realm roles ACCOUNTS, CARDS, LOANS
#   - client peoplebank-callcenter-cc (client credentials grant) with all three roles
#   - client peoplebank-callcenter-ac (authorization code grant)
#   - end user priya with all three roles
# It uses Keycloak's admin CLI (kcadm.sh) inside the running container, in the master realm.
# It skips anything that already exists, so it is safe to run again.
# Keycloak creates the client secrets. The script prints them at the end for Postman.
# No secret is stored in this repo.
#
# Usage (Keycloak must be running):
#   ./keycloak-setup.sh                                  # Docker Compose (docker compose up -d)
#   KEYCLOAK_NAMESPACE=peoplebank ./keycloak-setup.sh    # Kubernetes (Deployment keycloak-deployment)
#
# In Kubernetes, Keycloak runs `start-dev` with no volume, so this setup is lost when the pod
# restarts. Run the script again after each restart; the client secrets change each time.
#
# Optional environment variables:
#   KEYCLOAK_NAMESPACE       Kubernetes namespace; set it to use kubectl instead of docker
#   KEYCLOAK_DEPLOYMENT      Kubernetes Deployment name (default: keycloak-deployment)
#   KEYCLOAK_CONTAINER       Docker container name      (default: keycloak)
#   KEYCLOAK_ADMIN           admin user                 (default: admin, same as compose.yml)
#   KEYCLOAK_ADMIN_PASSWORD  admin password             (default: admin, same as compose.yml)
#   PEOPLEBANK_USER_PASSWORD password for the user priya (asked for if not set)

set -euo pipefail

CONTAINER="${KEYCLOAK_CONTAINER:-keycloak}"
NAMESPACE="${KEYCLOAK_NAMESPACE:-}"
DEPLOYMENT="${KEYCLOAK_DEPLOYMENT:-keycloak-deployment}"
ADMIN_USER="${KEYCLOAK_ADMIN:-admin}"
ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin}"
REALM="master"
ROLES=(ACCOUNTS CARDS LOANS)
CC_CLIENT="peoplebank-callcenter-cc"
AC_CLIENT="peoplebank-callcenter-ac"
END_USER="priya"

# Git Bash on Windows rewrites arguments that start with / (like /opt/...) into Windows paths.
# This turns that off. It changes nothing on Linux or macOS.
export MSYS_NO_PATHCONV=1

# Run kcadm.sh inside the container (Docker) or the pod (Kubernetes).
# Its login config goes to /tmp, not the image's home folder.
kcadm() {
    if [ -n "$NAMESPACE" ]; then
        kubectl exec -n "$NAMESPACE" "deploy/$DEPLOYMENT" -- \
            /opt/keycloak/bin/kcadm.sh "$@" --config /tmp/kcadm.config
    else
        docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh "$@" --config /tmp/kcadm.config
    fi
}

# Print the internal id of a client, or nothing if the client does not exist.
client_id_of() {
    kcadm get clients -r "$REALM" -q "clientId=$1" --fields id --format csv --noquotes
}

if [ -n "$NAMESPACE" ]; then
    if ! kubectl get deployment "$DEPLOYMENT" -n "$NAMESPACE" >/dev/null 2>&1; then
        echo "Deployment '$DEPLOYMENT' not found in namespace '$NAMESPACE'. Install the chart first." >&2
        exit 1
    fi
    TARGET="deployment/$DEPLOYMENT (namespace $NAMESPACE)"
else
    if ! docker ps --format '{{.Names}}' | grep -qx "$CONTAINER"; then
        echo "Container '$CONTAINER' is not running. Start it first: docker compose up -d" >&2
        exit 1
    fi
    TARGET="container $CONTAINER"
fi

echo "Waiting for Keycloak in $TARGET ..."
for attempt in $(seq 1 60); do
    if kcadm config credentials --server http://localhost:8080 --realm master \
        --user "$ADMIN_USER" --password "$ADMIN_PASSWORD" >/dev/null 2>&1; then
        break
    fi
    if [ "$attempt" -eq 60 ]; then
        echo "Could not log in to Keycloak as '$ADMIN_USER'. Is it up, and is the password right?" >&2
        exit 1
    fi
    sleep 2
done

# 1. Realm roles
for role in "${ROLES[@]}"; do
    if kcadm get "roles/$role" -r "$REALM" >/dev/null 2>&1; then
        echo "Role $role: already there"
    else
        description="$(tr '[:upper:]' '[:lower:]' <<< "${role:1}")"
        kcadm create roles -r "$REALM" -s "name=$role" -s "description=${role:0:1}${description} Role" >/dev/null
        echo "Role $role: created"
    fi
done

role_args=()
for role in "${ROLES[@]}"; do
    role_args+=(--rolename "$role")
done

# 2. Client credentials client: no browser login, a service account carries the roles.
if [ -n "$(client_id_of "$CC_CLIENT")" ]; then
    echo "Client $CC_CLIENT: already there"
else
    kcadm create clients -r "$REALM" \
        -s "clientId=$CC_CLIENT" \
        -s "name=PeopleBank Call Center App" \
        -s publicClient=false \
        -s serviceAccountsEnabled=true \
        -s standardFlowEnabled=false \
        -s directAccessGrantsEnabled=false >/dev/null
    echo "Client $CC_CLIENT: created"
fi
# Adding a role that is already assigned changes nothing, so this always runs.
kcadm add-roles -r "$REALM" --uusername "service-account-$CC_CLIENT" "${role_args[@]}"
echo "Client $CC_CLIENT: service account has ${ROLES[*]}"

# 3. Authorization code client: the user logs in on Keycloak's page.
#    Redirect URI * accepts Postman's callback URL (demo only).
if [ -n "$(client_id_of "$AC_CLIENT")" ]; then
    echo "Client $AC_CLIENT: already there"
else
    kcadm create clients -r "$REALM" \
        -s "clientId=$AC_CLIENT" \
        -s "name=PeopleBank Call Center UI App" \
        -s publicClient=false \
        -s serviceAccountsEnabled=false \
        -s standardFlowEnabled=true \
        -s directAccessGrantsEnabled=false \
        -s 'redirectUris=["*"]' \
        -s 'webOrigins=["*"]' >/dev/null
    echo "Client $AC_CLIENT: created"
fi

# 4. End user for the authorization code flow
if [ -n "$(kcadm get users -r "$REALM" -q "username=$END_USER" -q exact=true --fields id --format csv --noquotes)" ]; then
    echo "User $END_USER: already there (password not changed)"
else
    user_password="${PEOPLEBANK_USER_PASSWORD:-}"
    if [ -z "$user_password" ]; then
        read -rsp "Password for the new user '$END_USER': " user_password
        echo
    fi
    kcadm create users -r "$REALM" \
        -s "username=$END_USER" \
        -s "email=$END_USER@example.com" \
        -s firstName=Priya \
        -s lastName=Sharma \
        -s emailVerified=true \
        -s enabled=true >/dev/null
    # Not temporary: no "change your password" screen at the first login.
    kcadm set-password -r "$REALM" --username "$END_USER" --new-password "$user_password"
    echo "User $END_USER: created"
fi
kcadm add-roles -r "$REALM" --uusername "$END_USER" "${role_args[@]}"
echo "User $END_USER: has ${ROLES[*]}"

# 5. Print the client secrets for the Postman collection variables.
echo
echo "Postman collection variables:"
for pair in "cc-client-secret:$CC_CLIENT" "ac-client-secret:$AC_CLIENT"; do
    variable="${pair%%:*}"
    client="${pair#*:}"
    secret="$(kcadm get "clients/$(client_id_of "$client")/client-secret" -r "$REALM" --fields value --format csv --noquotes)"
    echo "  $variable = $secret"
done
