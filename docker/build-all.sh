#!/bin/bash
#
# Copyright (C) 2015-2026 Philip Helger and contributors
# philip[at]helger[dot]com
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#         http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

# Builds the Docker image(s) of phoss SMP (XML, SQL and MongoDB backend) and pushes them. Run it from this directory.
# The default images are built for linux/amd64 and linux/arm64; all images are tagged with $version and latest.
# The "-arm64" images are only built for backwards compatibility - use the default (multi-architecture) images instead.
# The Dockerfile downloads the released version from the GitHub release - a local build is never used.

# Usage: build-all.sh [version]
#   version  The released version to build - default: 8.8.1
if [ $# -gt 1 ]; then
  echo "Usage: $0 [version]" >&2
  exit 2
fi
version=${1:-8.8.1}

#echo Docker login
#echo "$DOCKER_TOKEN" | docker login -u "$DOCKER_USER" --password-stdin

set -e

echo Starting buildx
docker buildx rm phoss-smp || true
docker buildx create --name phoss-smp --driver docker-container

# --------------- XML -----------------------
docker buildx build --builder phoss-smp --platform=linux/amd64,linux/arm64 --push --pull --build-arg VERSION="$version" -t phelger/smp:"$version" -t phelger/smp:latest -t phelger/phoss-smp-xml:"$version" -t phelger/phoss-smp-xml:latest -f Dockerfile-release-binary-xml .
docker buildx build --builder phoss-smp --platform=linux/arm64 --push --pull --build-arg VERSION="$version" -t phelger/phoss-smp-xml-arm64:"$version" -t phelger/phoss-smp-xml-arm64:latest -f Dockerfile-release-binary-xml .

# --------------- SQL -----------------------
docker buildx build --builder phoss-smp --platform=linux/amd64,linux/arm64 --push --pull --build-arg VERSION="$version" -t phelger/phoss-smp-sql:"$version" -t phelger/phoss-smp-sql:latest -f Dockerfile-release-binary-sql .
docker buildx build --builder phoss-smp --platform=linux/arm64 --push --pull --build-arg VERSION="$version" -t phelger/phoss-smp-sql-arm64:"$version" -t phelger/phoss-smp-sql-arm64:latest -f Dockerfile-release-binary-sql .

# --------------- MongoDB -----------------------
docker buildx build --builder phoss-smp --platform=linux/amd64,linux/arm64 --push --pull --build-arg VERSION="$version" -t phelger/phoss-smp-mongodb:"$version" -t phelger/phoss-smp-mongodb:latest -f Dockerfile-release-binary-mongodb .
docker buildx build --builder phoss-smp --platform=linux/arm64 --push --pull --build-arg VERSION="$version" -t phelger/phoss-smp-mongodb-arm64:"$version" -t phelger/phoss-smp-mongodb-arm64:latest -f Dockerfile-release-binary-mongodb .
