# Contributing

## Issues

Open an issue with one of the [issue forms](https://github.com/CloudburstMC/Cloudburst/issues/new/choose) and fill in every field.
Bugs must be reproducible on the latest build. Search existing issues before opening a new one.

Ask questions on the [forums](https://cloudburstmc.org/forums) or [Discord](https://discord.gg/5PzMkyK) instead of opening an issue.

## Pull requests

- Target the `develop` branch.
- Run `./gradlew check shadowJar` before opening the pull request. The same build runs on every pull request.
- Keep each pull request to one change, and describe what it changes and why.
- Use a translation key for any player or console message. Add the English text to `en_US.lang` in the same pull request.

## Translations

Translate Cloudburst on [Weblate](https://translate.opencollab.dev/projects/cloudburst/).
Pull requests should only change English text, since Weblate manages every other language.
See [Translations](../README.md#translations) for where the files live.
