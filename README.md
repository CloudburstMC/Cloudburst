![Cloudburst](.github/images/banner.png)

[![License: LGPL-3.0-or-later](https://img.shields.io/badge/License-LGPL--3.0--or--later-blue.svg)](LICENSE.LESSER)
[![Build Status](https://github.com/CloudburstMC/Cloudburst/actions/workflows/deploy.yml/badge.svg?branch=develop)](https://github.com/CloudburstMC/Cloudburst/actions/workflows/deploy.yml)
[![Discord](https://img.shields.io/discord/393465748535640064.svg)](https://discord.gg/5PzMkyK)

## Introduction

Cloudburst is a server software for Minecraft: Bedrock Edition.
It has a few key advantages over other server software:

- Written in Java, Cloudburst is faster and more stable.
- Having a friendly structure, it's easy to contribute to Cloudburst's development and rewrite plugins from other platforms into Cloudburst plugins.

Cloudburst is **under improvement**, yet we welcome contributions.

## Links

- **[News](https://cloudburstmc.org)**
- **[Forums](https://cloudburstmc.org/forums)**
- **[Discord](https://discord.gg/5PzMkyK)**
- **[Download](https://dl.opencollab.dev/cloudburst)**
- **[Plugins](https://cloudburstmc.org/resources/categories/cloudburst-plugins.19/)**
- **[Wiki](https://cloudburstmc.org/wiki/cloudburst)**

## Build JAR file

- `git clone https://github.com/CloudburstMC/Cloudburst.git`
- `cd Cloudburst`
- `git submodule update --init`
- `./gradlew shadowJar`

The compiled JAR can be found in the `server/build/libs` directory.

## Running

Cloudburst requires Java 25. Run `java -jar Cloudburst.jar`.

Run `java -jar Cloudburst.jar --help` to list the launch options, such as `--language`, `--data-dir` and `--log-level`.

## Plugin API

Information on Cloudburst's API can be found at the [wiki](https://cloudburstmc.org/wiki/cloudburst/).

## Docker

Run from the repo root:

```
docker compose -f server/docker-compose.yml up -d
```

The server first starts in `en_US`, which sets the language of the configuration it creates. To pick another language or pass other launch options, set `command` for the `cloudburst` service in `server/docker-compose.yml`, such as `command: ["--language", "de_DE"]`.

Server data is persisted in the `cloudburst-data` named volume. To access the interactive console after starting:

```
docker attach cloudburst
```

## Translations

Cloudburst is translated on [Weblate](https://translate.opencollab.dev/projects/cloudburst/).
To translate, sign in there and pick a language. Translation changes reach `develop` through a pull request from the `weblate` branch.

Translations live in `server/src/main/resources/locale/cloudburst`:

- `texts` holds server messages and `configs` holds comments for the generated configuration files.
- `en_US.lang` in each folder is the source. Add or change English text there in a pull request.
- Change other languages on Weblate only. Edits to them in the repository conflict with Weblate.

## Contributing

Read the [contributing guide](.github/CONTRIBUTING.md) before opening an issue or pull request.

## Licence

Cloudburst is licensed under **LGPL-3.0-or-later**. See [LICENSE.LESSER](LICENSE.LESSER) and the incorporated terms in [LICENSE](LICENSE).
