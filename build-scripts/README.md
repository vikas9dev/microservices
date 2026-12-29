# build-scripts

> Adapted from [eazybytes/microservices](https://github.com/eazybytes/microservices/tree/4.1.0/section6/v2-spring-cloud-config/build-scripts) (Apache License 2.0).

Build (and optionally push) the Docker images for all microservices (`configserver`,
`accounts`, `loans`, `cards`, `gatewayserver`, `message`) with one command, instead of running
`mvn clean compile jib:dockerBuild` and `docker image push ...` by hand in each module directory.
From part 14 on there is no `eurekaserver`: the Spring Cloud Kubernetes discovery server is a
ready-made image (`springcloud/spring-cloud-kubernetes-discoveryserver`), so there is nothing to build.

From part 16 on, every service has `peoplebank-bom` as its Maven parent, and accounts, loans and
cards use its shared `common` library. So both scripts first run `mvn clean install` in
`peoplebank-bom/`, then build the images. If that install fails, no image is built.

## Contents

| File               | Platform      | Purpose                                   |
|--------------------|---------------|--------------------------------------------|
| `build-images.sh`  | macOS / Linux | Bash script, same behavior as the `.cmd`  |
| `build-images.cmd` | Windows       | Batch script, same behavior as the `.sh`  |

Both scripts resolve paths relative to their own location, so the service folders
(`configserver/`, `accounts/`, `loans/`, `cards/`, `gatewayserver/`, `message/`) must stay one level above `build-scripts/`
at the repo root — you don't need to run the scripts from any particular working directory.

When run with `--parallel`/`-p`, each service's Maven output is written to
`build-scripts/.build-logs/<service>.log` (created automatically, safe to delete between runs).

## Prerequisites

- Maven (`mvn`) on your `PATH`
- Docker daemon running locally (Jib's `dockerBuild` goal loads the image straight into it, and `--push` reuses that same local image for `docker push`)
- For `--push`: run `docker login` once beforehand, same as you would before `docker image push`

## Usage

Run from the repository root.

### macOS / Linux

```bash
./build-scripts/build-images.sh                    # build all 6 services, one at a time
./build-scripts/build-images.sh accounts cards      # build only the named services
./build-scripts/build-images.sh --parallel          # build all 6 services concurrently
./build-scripts/build-images.sh -p accounts cards   # build named services concurrently
./build-scripts/build-images.sh --push              # build all 6 locally, then push each to Docker Hub
./build-scripts/build-images.sh -p --push cards     # push just cards, and combine with -p
```

If the script ever loses its executable bit (e.g. after a fresh clone on some setups), restore it with:

```bash
chmod +x build-scripts/build-images.sh
```

### Windows

From Command Prompt or PowerShell:

```bat
build-scripts\build-images.cmd
build-scripts\build-images.cmd accounts cards
build-scripts\build-images.cmd --parallel
build-scripts\build-images.cmd -p accounts cards
build-scripts\build-images.cmd --push
build-scripts\build-images.cmd -p --push cards
```

## Behavior

- **First step, always**: installs `peoplebank-bom` (the parent POM and the `common` jar) into
  the local Maven repository (`~/.m2`), even when you name only some services.
- **No arguments**: builds all six services, `configserver accounts loans cards gatewayserver message`.
- **Service names as arguments**: builds only the services listed, in the order given.
- **`--parallel` / `-p`**: builds the selected services concurrently instead of one at a time.
  Progress and errors for each service go to its own log file under `.build-logs/`; a summary
  is printed once every build finishes.
- **`--push`**: after each service builds successfully into the local Docker daemon (same
  `jib:dockerBuild` step as always), runs `docker push` for that image before moving on —
  the same two steps you'd run by hand, just chained together and never pushing a build that
  failed. The image ref is read straight out of each service's `pom.xml` (`<to><image>`,
  `vikas9dev/${project.artifactId}:${image.tag}`), with the tag taken from `<image.tag>` in
  `peoplebank-bom/pom.xml` (currently `s20`), rather than hardcoded here, so it can't
  drift out of sync if the tag changes later. Combine freely with `--parallel`/`-p` and
  specific service names.
- **Exit code**: non-zero if any service fails to build (or push). In sequential mode the script
  stops at the first failure; in parallel mode all builds run to completion and the failing
  service(s) are listed at the end.
