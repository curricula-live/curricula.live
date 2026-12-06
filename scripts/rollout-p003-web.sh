#!/usr/bin/env bash
# Web-only rollout for the qualified P003 release on the existing Pass 6 stack.
set -Eeuo pipefail
umask 077
root="$HOME/curricula-pass6-production-20261206"
candidate="$HOME/curricula-p003-20261206"
record="$candidate/production-qualification"
mkdir -p "$record"/before "$record"/after
exec 9>"$HOME/.curricula-production-deploy.lock"
flock -n 9
exec 8>"$HOME/curricula-j002/.ui-rollout.lock"
flock -n 8
old=2fab2300fe0748cf504599b699bb862148b83ba9
new=00fa61697107433667c44fe2aba9e2bc3ecbafb8
apiRev=d91d484029c95849871574aa437f37e4440d0f72
project=curricula-integration-rc5-candidate
api="$project-api-1"
web="$project-web-1"
origin=http://127.0.0.1:18284
docker(){ sudo -n /usr/bin/docker "$@"; }
stack(){
  local override=$1
  shift
  docker compose --env-file "$root/release.env" --env-file "$root/port-18284.env" --env-file "$override" --project-name "$project" -f "$root/curricula.live/deploy/compose.yaml" -f "$root/curricula.live/deploy/compose.persisted.yaml" -f "$root/curricula.live/deploy/compose.article-authorization.yaml" -f "$root/selected-volume.yaml" "$@"
}
test -s "$root/production.passed"
test "$(git -C "$candidate" rev-parse HEAD)" = "$new"
test "$(git ls-remote https://github.com/curricula-live/curricula.live.git refs/heads/feat/rdf-client-integration | cut -f1)" = "$new"
grep -Fx "WEB_REVISION=$old" "$root/release.env"
grep -Fx "API_REVISION=$apiRev" "$root/release.env"
test "$(docker inspect -f '{{.Config.Image}}' "$web")" = "curricula-staging-web:$old"
test "$(docker inspect -f '{{.Config.Image}}' "$api")" = "curricula-staging-api:$apiRev"
test "$(docker image inspect -f '{{.Architecture}}' "curricula-staging-web:$new")" = arm64
docker image inspect -f '{{.Id}} {{.Architecture}}' "curricula-staging-web:$old" "curricula-staging-web:$new" > "$record/images"
cp -p "$root/release.env" "$record/release.before.env"
printf 'WEB_REVISION=%s\n' "$old" > "$record/old.env"
printf 'WEB_REVISION=%s\n' "$new" > "$record/new.env"
stack "$record/new.env" config --images | grep -Fx "curricula-staging-web:$new"
verify(){
  local dir=$1
  docker inspect -f '{{.Id}} {{.State.StartedAt}} {{.Config.Image}} {{json .Mounts}}' "$api" > "$dir/api-identity"
  docker inspect "$api" | jq -e '.[0].Mounts | any(.Destination == "/approved/article-authorization.json" and .Type == "bind" and .RW == false)' >/dev/null
  docker inspect "$api" | jq -e '.[0].Mounts | any(.Name == "curricula-pass6-production-20261206_rdf-data")' >/dev/null
  docker exec "$api" curricula-healthcheck 8081 /api/v1/knowledge/publication '"available":true' > "$dir/publication.json"
  jq -e '.available and .sourceCommit == "8be281e8e6c544128176d6fa344fce9f1755c053" and .manifestSha256 == "e5b133d4f6ab984725599aac21a866b4017ba62e4d3195acdd23b73351b9c401" and .concepts == 4252' "$dir/publication.json" >/dev/null
  docker exec "$api" curricula-healthcheck 8081 /api/v1/knowledge/formal/publication '"availability":"AVAILABLE"' > "$dir/formal.json"
  jq -e --arg receipt "$(cat "$root/evidence/production-installation-receipt.sha256")" '.receipt == $receipt and .nativeLookup.selectedShards == 2 and .nativeLookup.indexedDeclarations == 1056' "$dir/formal.json" >/dev/null
}
verify "$record/before"
echo 'Verified active Pass 6, article authorization, formal shards, and web rollback image.'
rollback(){
  local rc=$?
  trap - EXIT
  if ((rc)); then
    current="$(docker inspect -f '{{.Config.Image}}' "$web" 2>/dev/null || true)"
    if [[ -z "$current" || "$current" == "curricula-staging-web:$new" ]]; then
      echo 'P003 qualification failed; restoring prior web image only.'
      cp -p "$record/release.before.env" "$root/release.env"
      stack "$record/old.env" up --no-build --no-deps -d --wait --wait-timeout 120 web
    else
      echo 'Another web revision is active; not overwriting it.'
    fi
  fi
  exit "$rc"
}
trap rollback EXIT
stack "$record/new.env" up --no-build --no-deps -d --wait --wait-timeout 120 web
test "$(docker inspect -f '{{.Config.Image}}' "$web")" = "curricula-staging-web:$new"
verify "$record/after"
cmp "$record/before/api-identity" "$record/after/api-identity"
cmp <(jq -S . "$record/before/publication.json") <(jq -S . "$record/after/publication.json")
cmp <(jq -S . "$record/before/formal.json") <(jq -S . "$record/after/formal.json")
echo 'API identity, volume and formal receipt unchanged.'
python3 "$root/verify-production.py" p003-after-web "$api" "$origin"
for route in /planner /concepts/binary-search /concepts/program-assignment /evidence /graph; do
  curl -fsS --retry 3 --retry-all-errors --max-time 25 "https://curricula.live$route" > "$record/public$(echo "$route" | tr / _).html"
done
grep -Fq 'Course structure' "$record/public_planner.html"
grep -Fq 'planner-starters.js' "$record/public_planner.html"
grep -Fq 'Download PDF' "$record/public_planner.html"
grep -Fq 'Start a new plan' "$record/public_planner.html"
for asset in js/planner.js js/planner-starters.js js/planner-collection.js css/planner.css; do
  name="$(echo "$asset" | tr / _)"
  curl -fsS --retry 3 --retry-all-errors --max-time 25 "https://curricula.live/$asset?v=p003-2" > "$record/public-$name"
  curl -fsS "$origin/$asset?v=p003-2" > "$record/origin-$name"
  cmp "$record/public-$name" "$record/origin-$name"
done
sed "s/^WEB_REVISION=.*/WEB_REVISION=$new/" "$record/release.before.env" > "$record/release.after.env"
install -m 600 "$record/release.after.env" "$root/release.env.p003"
mv "$root/release.env.p003" "$root/release.env"
date -Is > "$record/passed"
trap - EXIT
echo 'PASS P003 web rollout; Pass 6, API, authorization and native shards preserved; rollback image retained.'
