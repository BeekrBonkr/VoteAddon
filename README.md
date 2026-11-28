# MBedwars_VoteAddon

<div align="center">

<a href="https://ko-fi.com/bkrbnkr"><img alt="Support me on Ko-fi" src="https://img.shields.io/badge/Ko--fi-buy_me_a_coffee-FF5E5B?style=for-the-badge&logo=kofi&logoColor=white"></a>

</div>

An [MBedwars](https://mbedwars.com/) add-on that lets the players in an arena
vote to start the match early or to kick a player. Every arena has its own
vote, and players can vote from chat, from a command or from a GUI.

## Requirements

- Paper 1.21.5 or a fork of it. The add-on is built against the Paper 1.21.5
  API and uses Paper's Adventure API, so plain Spigot will not work.
- MBedwars 5.5.6 or newer. Older versions are refused on startup.
- Java 21.

## Install

1. Download the jar from the releases page, or build it (see below).
2. Drop `MBedwars_VoteAddon-<version>.jar` into your server's `plugins/`
   folder next to MBedwars.
3. Restart the server. The config is created at
   `plugins/MBedwars/add-ons/VoteAddon/config.yml`. An old config at
   `plugins/MBedwars_VoteAddon/config.yml` is moved there on first start.

## Commands

The base command is `/vote`, with `/v` as an alias. Players only.

| Command | What it does |
|---|---|
| `/vote` or `/vote menu` | Opens the vote GUI |
| `/vote start` | Starts a vote to begin the match early |
| `/vote kick <player>` | Starts a vote to kick a player in your arena |
| `/vote yes` | Votes yes on the running vote |
| `/vote no` | Votes no on the running vote |

Every vote message in chat comes with clickable `[YES]` and `[NO]` buttons,
and an action bar line shows the current count and time left while a vote is
running. Subcommands and player names tab complete.

## Permissions

| Node | Default | Used for |
|---|---|---|
| `mbedwarsvote.start` | op | Starting `/vote start` |
| `mbedwarsvote.kick.start` | everyone | Starting `/vote kick`, only checked when `kick-vote.require-permission-to-start` is `true` |

Both node names can be changed in the config. Voting yes or no needs no
permission.

## Lobby hotbar item

The add-on registers an MBedwars lobby item handler with the id from
`ui.lobby-hotbar-handler-id` (default `vote_menu`). Add an item to
`plugins/MBedwars/lobby-hotbar.yml` that uses it and players in the waiting
lobby get a hotbar item that opens the vote GUI:

```yml
vote-menu:
  name: "&bVote"
  slot: 7
  handler: "vote_menu"
  icon: "paper"
```

## Config

`plugins/MBedwars/add-ons/VoteAddon/config.yml`

| Key | Default | Meaning |
|---|---|---|
| `vote-duration-seconds` | `20` | How long a vote stays open before it fails. Values below 5 are raised to 5. |
| `start-vote.required-yes-percent` | `0.66` | Share of the arena's players that must vote yes to start |
| `start-vote.start-command` | `bw debug 13 %arena%` | Console command run when a start vote passes. `%arena%` is the arena name. |
| `start-vote.require-permission-to-start` | `true` | Whether starting a start vote needs `start-vote.permission` |
| `start-vote.permission` | `mbedwarsvote.start` | Permission node for starting a start vote |
| `kick-vote.required-yes-percent` | `0.75` | Share of the arena's players that must vote yes to kick |
| `kick-vote.require-permission-to-start` | `false` | Whether starting a kick vote needs `kick-vote.permission` |
| `kick-vote.permission` | `mbedwarsvote.kick.start` | Permission node for starting a kick vote |
| `ui.lobby-hotbar-handler-id` | `vote_menu` | Id of the lobby item handler |
| `ui.gui.title` | `&8Vote` | Title of the main GUI |
| `ui.gui.kick-title` | `&8Vote Kick` | Title of the player picker for kick votes |
| `messages.*` | | Every chat message, with `&` color codes. `%player%`, `%target%` and `%reason%` are filled in where they make sense. |
| `actionbar.enabled` | `true` | Show the vote status in the action bar |
| `actionbar.refresh-ticks` | `20` | Reserved. The action bar currently refreshes once a second regardless. |
| `spam-protection.cooldown-millis` | `500` | Minimum time between vote actions per player, including menu clicks. `0` disables it. |
| `spam-protection.status-broadcast-interval-millis` | `1000` | Minimum time between vote status lines in an arena's chat. Votes inside the window are folded into one update. `0` disables it. |

## How votes work

- One vote at a time per arena.
- The player who starts a vote counts as a yes. Required yes votes are
  `ceil(players in arena * required-yes-percent)`, at least 1.
- A vote passes the moment enough players voted yes. It fails when the time
  runs out.
- Votes need players on at least two teams, the same rule MBedwars uses for
  its lobby countdown.
- Start votes only run while the arena is in the lobby. Kick votes run in the
  lobby and during a running match.
- A vote is cancelled when a player joins, leaves, disconnects or switches
  teams, when the arena status changes, when a round starts or ends, or when
  the arena regenerates.
- You cannot start a kick vote on yourself, and only players in the arena can
  vote.
- When a start vote passes, `start-vote.start-command` is run from the
  console. When a kick vote passes, the target is kicked from the arena.

## Build

The Gradle wrapper is included, so this is enough:

```bash
./gradlew build
```

The jar ends up in `build/libs/`.

---

## Support

<div align="center">

This plugin is free and open source, and I work on it in my spare time.<br>
If it saved you some time, you can buy me a coffee. No pressure - the code stays free either way.

<a href="https://ko-fi.com/bkrbnkr"><img alt="Support me on Ko-fi" src="https://img.shields.io/badge/Ko--fi-bkrbnkr-FF5E5B?style=for-the-badge&logo=kofi&logoColor=white"></a>

</div>

<!-- more ways to support go here -->
<!-- - [PayPal](...) -->
<!-- - [GitHub Sponsors](...) -->

## License

GPL-3.0, see [LICENSE](LICENSE).
