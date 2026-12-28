<div align="center">
    <img src="./.github/thumbnail.png" alt="GlacierTabletop, board, card and dice games for Paper and Folia" width="880" />
    <br /><br />
    <p>Twelve games players can sit down to anywhere on your server, from <a href="https://glacierlabs.dev">GlacierLabs</a>.</p>
    <p>
        <a href="https://builtbybit.com/resources/glaciertabletop-games-in-minecraft.149833/"><strong>Download free on BuiltByBit</strong></a>
        ·
        <a href="https://www.spigotmc.org/resources/chess-poker-and-10-more-games-in-minecraft-glaciertabletop-paper-folia.142091/"><strong>SpigotMC</strong></a>
        ·
        <a href="https://glacierlabs.dev/docs/tabletop/introduction"><strong>Documentation</strong></a>
        ·
        <a href="https://glacierlabs.dev"><strong>glacierlabs.dev</strong></a>
        ·
        <a href="https://discord.glacierlabs.dev"><strong>Join our Discord</strong></a>
    </p>
    <p>
        <img src="https://img.shields.io/badge/Version-1.0.0-A0B4C8?style=flat-square" alt="Version" />
        <img src="https://img.shields.io/badge/Java-21+-647F9C?style=flat-square&logo=openjdk&logoColor=white" alt="Java" />
        <img src="https://img.shields.io/badge/Paper-25374D?style=flat-square" alt="Paper" />
        <img src="https://img.shields.io/badge/Folia-647F9C?style=flat-square" alt="Folia" />
    </p>
</div>

# GlacierTabletop

GlacierTabletop lets players play chess, poker, battleship and nine other games against each other on Paper and
Folia. The board opens on a big screen in front of the player: they look at a square, click, and the piece slides
over. There's no chest menu and no resource pack.

## Features

- One screen to pick a game, join a table, challenge someone, watch a match and see your record
- Free matches, or stakes in your server's currency with limits, a fee and better terms for ranks
- Stakes are held during the match. A draw, a restart or a crash gives them back
- Cards and ships are only on their owner's screen. People watching don't see them
- Nobody can stall: miss a turn and a move is played for you, miss two in a row and you're out
- Players in a match can't be hurt or targeted by mobs, and can't sit down right after a fight
- A rating, streaks and a list of the best players for every game
- Any block in your world can be a table
- SQLite, MySQL or MongoDB, so servers can share records
- PlaceholderAPI placeholders, and an API and events for other plugins

## Games

| Game | Command | Aliases | Players | How you win |
| --- | --- | --- | --- | --- |
| Chess | `/chess` | `tabletopchess` | 2 | Checkmate. Castling, en passant, promotion and every draw rule are in |
| Checkers | `/checkers` | `draughts` | 2 | Take every piece, or leave your rival no move |
| Four in a Row | `/fourinarow` | `fourrow`, `fourinrow` | 2 | Drop four in a line |
| Tic-Tac-Toe | `/tictactoe` | `ttt`, `noughts` | 2 | Three in a line |
| Reversi | `/reversi` | `othellogame`, `flips` | 2 | Have the most discs when nobody can move |
| Battleship | `/battleship` | `battleships`, `sinkships` | 2 | Sink the whole fleet |
| Poker | `/poker` | `holdem` | 2 to 6 | Take every chip. Texas Hold'em with side pots and rising blinds |
| Rock Paper Scissors | `/rps` | `rockpaperscissors`, `roshambo` | 2 | Win the most rounds |
| Pig Dice | `/pig` | `pigdice` | 2 to 6 | Reach the target first. A one loses the turn |
| Memory | `/memory` | `pairs` | 2 | Find the most pairs |
| Dots and Boxes | `/dotsandboxes` | `dots` | 2 | Close the most boxes |
| Mancala | `/mancala` | `kalah` | 2 | Collect the most seeds |

## Requirements

- Paper 1.20.6 or newer, or Folia
- Java 21 or newer, whichever your server version needs
- Optional: Vault, PlayerPoints or GlacierShards for stakes, and
  [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) for placeholders

## Installation

1. Download `GlacierTabletop-1.0.0.jar` from [BuiltByBit](https://builtbybit.com/resources/glaciertabletop-games-in-minecraft.149833/), [SpigotMC](https://www.spigotmc.org/resources/chess-poker-and-10-more-games-in-minecraft-glaciertabletop-paper-folia.142091/) or [GitHub](https://github.com/AkilaWasTaken/GlacierTabletop/releases/latest), put it in `plugins/` and start the server.
2. Type `/games`, look at a game and click it.
3. Pick a stake and click **Open a table**, or click a player nearby to challenge them.
4. To put a table in your spawn, look at a block and type `/tabletop place chess`.

Sneak closes the menu. Sneaking twice leaves a match.

## Commands

| Command | Aliases | Description |
| --- | --- | --- |
| `/tabletop [game]` | `games`, `tables` | Opens the games screen, or one game's page |
| `/<game>` | | Opens that game's page, like `/chess` |
| `/<game> invite <player> [stake]` | | Challenges someone. `250`, `1.5k` and `free` all work |
| `/<game> accept [player]`, `deny [player]` | | Answers a challenge |
| `/<game> start [stake]` | | Opens a table. At a table for more than two, starts the match once enough players sit |
| `/<game> leave` | | Closes your table, gives up your seat or leaves the match |
| `/<game> rules` | | Shows the rules in chat |
| `/tabletopstats [player] [game]` | `gamestats`, `tabletoptop` | Your record, or someone else's |
| `/tabletop place <game>`, `remove` | | Staff: turns the block you look at into a table, or back |
| `/tabletop end <player>` | | Staff: ends a player's match and returns the stakes |
| `/glaciertabletop [help\|modules\|status\|reload]` | `tabletopadmin` | Help, the module menu, status and reloads |

## Permissions

| Permission | Default | Allows |
| --- | --- | --- |
| `glaciertabletop.members` | everyone | Every game and every player command |
| `glaciertabletop.play.<game>` | everyone | Playing one game, such as `glaciertabletop.play.chess` |
| `glaciertabletop.members.tables.use` | everyone | The games screen, open tables and invites |
| `glaciertabletop.members.tables.spectate` | everyone | Watching other players' matches |
| `glaciertabletop.members.stats.use` | everyone | Records and the best players |
| `glaciertabletop.manage.tables.edit` | op | Placing and removing tables in the world |
| `glaciertabletop.manage.tables.end` | op | Ending a running match |
| `glaciertabletop.manage.core.*` | op | `modules`, `status`, `reload`, `enableall` and `disableall`, one permission each |
| `glaciertabletop.admin` | op | All of the above |

## Configuration

| File | Contents |
| --- | --- |
| `modules.yml` | Which games and features are on |
| `modules/<game>.yml` | Turn time, match clock and the game's own options |
| `modules/economy.yml` | The currency, stake limits and the fee |
| `modules/tables.yml` | How long tables and invites stay open, and the safety rules |
| `modules/stats.yml` | The starting rating and how fast it moves |
| `settings.yml` | Language, date format and time zone |
| `lang/en/` | Every message and every word on the screen. Copy the folder to translate it, and set `locale` |
| `storage.yml` | SQLite, MySQL or MongoDB |

Turn games and features on or off in `modules.yml` or with `/glaciertabletop modules`. The files explain their
options in comments. `/glaciertabletop reload all` applies changes without a restart, except in
`storage.yml`.

## Placeholders

| Placeholder | Shows |
| --- | --- |
| `%glaciertabletop_playing%` | Players in a match |
| `%glaciertabletop_matches%`, `tables` | Running matches, open tables |
| `%glaciertabletop_game%` | The game the player is in, or nothing |
| `%glaciertabletop_wins%`, `losses`, `draws`, `played`, `streak` | Totals over every game. Add a game for just that one: `%glaciertabletop_wins_chess%` |
| `%glaciertabletop_rating_<game>%` | The player's rating |
| `%glaciertabletop_top_<game>_<place>_name%` | A top player. `rating` and `wins` work too |

## Developer API

Compile against the plugin jar with `provided` scope, add GlacierTabletop to your plugin's dependencies, and ask the
provider for the API:

```java
GlacierTabletopProvider.getIfPresent()
        .flatMap(GlacierTabletopApi::getTabletopApi)
        .ifPresent(tabletop -> tabletop.openGame(player, "chess"));
```

`TabletopApi` also lists the games and open tables, and has every player's record and the best players. Call it from
the main thread.

| Event | When |
| --- | --- |
| `GlacierTabletopMatchStartEvent` | A match starts, after its stakes are taken. Has the game, the players and the stake |
| `GlacierTabletopMatchEndEvent` | A match ends, after its stakes are paid or returned. Has the winner, the reason and the pot |
| `GlacierTabletopModuleEnabledEvent`, `GlacierTabletopModuleDisabledEvent` | A game or feature is turned on or off |

`mvn javadoc:javadoc` writes the API docs to `target/site/apidocs/`.

## Building

You need Java 21 and Maven:

```bash
mvn clean verify
```

The jar lands in `target/GlacierTabletop-1.0.0.jar`.

## Contributing

Bug reports and pull requests are welcome. For a bug, say which server version you run, what you did and what the
console printed. For a pull request, run `mvn clean verify` first and add a test for any rule you change.
[ARCHITECTURE.md](ARCHITECTURE.md) explains how the plugin is put together and how to add a game.

## Licence

GlacierTabletop is under the [MIT licence](LICENSE). The jar also contains these libraries, each under its own
licence. The texts are in [META-INF/licenses](src/main/resources/META-INF/licenses).

| Library | Licence |
| --- | --- |
| HikariCP, MongoDB Java Driver, SQLite JDBC | Apache 2.0 |
| MySQL Connector/J | GPL 2.0 with the Universal FOSS Exception |
| FastInv, SLF4J | MIT |
