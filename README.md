# MBedwars_VoteAddon

Per-arena voting for:
- Starting a match early (`/vote start`)
- Kicking a player (`/vote kick <player>`)

## Commands
- `/vote start`
- `/vote kick <player>`
- `/vote yes`
- `/vote no`

## Lobby hotbar item (opens GUI)

This addon registers a **LobbyItemHandler** with the id set in `config.yml` (`ui.lobby-hotbar-handler-id`, default: `vote_menu`).

Add an item to: `/MBedwars/lobby-hotbar.yml`

Example:

```yml
vote-menu:
  name: "&bVote"
  slot: 7
  handler: "vote_menu"
  icon: "paper"
```

Now players in the waiting lobby can open a GUI to start a vote or vote yes/no.

## Config location

This addon stores its config under MBedwars' add-ons directory:

`plugins/MBedwars/add-ons/VoteAddon/config.yml`

## Build
If you already use Gradle wrapper in your other addons, you can copy your `gradlew` + `gradle/wrapper/` into this project.

Otherwise, run with Gradle:
```bash
gradle clean build
```

(Optional) Generate a wrapper:
```bash
gradle wrapper --gradle-version 8.7
```

The plugin jar will be in `build/libs/`.

## Notes / behavior
- Only **one** vote can run per arena at a time.
- Votes are **cancelled** if a player joins/leaves the arena or switches teams.
- Start vote only works in `ArenaStatus.LOBBY` (waiting lobby).
- Kick vote works in `ArenaStatus.LOBBY` and `ArenaStatus.RUNNING`.

