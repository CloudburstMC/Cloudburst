# Agent guidelines

## Translations

Translations live in `server/src/main/resources/locale/cloudburst` and are translated on [Weblate](https://translate.opencollab.dev/projects/cloudburst/). Weblate reads from `develop` and pushes translation changes to the `weblate` branch, which is merged into `develop` through a pull request.

- `texts/` holds server messages and command output. `configs/` holds comments for the generated configuration files.
- `en_US.lang` in each folder is the source. Only change `en_US.lang`. Never edit other language files, since Weblate owns them and edits conflict with it.
- Files are UTF-8 with one `key=value` per line and no escaping. Lines starting with `#` are comments.
- Keys use the `cloudburst.` prefix and group by area, such as `cloudburst.command.version.usage`. Use a translation key for any player or console message instead of hardcoded English.
- Arguments are numbered placeholders such as `%1$2s` and `%2$2s`. Keep them in the order the code passes the arguments.
- When a key is no longer used, remove it from `en_US.lang` in the same change that removes its last use.
- `languages.json` lists the languages the server offers and `language_names.json` gives their display names. Both match the languages the client offers, and every listed language has a `.lang` file in `texts/` and `configs/`.
