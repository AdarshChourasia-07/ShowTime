#!/bin/bash
# Runs once on every "docker compose up", after Keycloak starts.
# Keycloak only imports showtime-realm.json the very first time, so settings added later
# (like the ShowTime login theme) are applied here with Keycloak's admin CLI. Safe to run repeatedly.
KCADM=/opt/keycloak/bin/kcadm.sh

for attempt in $(seq 1 60); do
  if $KCADM config credentials --server http://keycloak:8180 --realm master --user admin --password admin >/dev/null 2>&1; then
    break
  fi
  echo "Waiting for Keycloak to be ready ($attempt)..."
  sleep 5
done

$KCADM update realms/showtime \
  -s loginTheme=showtime \
  -s registrationAllowed=true \
  -s 'displayNameHtml=<div class="st-brand"><span class="st-logo">&#127903;</span><span>Show<b>Time</b></span></div><span class="st-tagline">Movies, concerts and events near you</span>' \
  && echo "ShowTime login theme applied to realm 'showtime'"
