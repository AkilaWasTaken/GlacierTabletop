# GlacierTabletop structure

GlacierTabletop is one Maven project and produces one plugin jar. The API and the implementation
are separate packages in that jar. The shared plumbing (commands, config, module lifecycle,
platform, storage) is the same as in the other Glacier plugins.

## Package layout

```text
dev.glacierlabs.glaciertabletop
├── GlacierTabletop                   Bukkit entry point only
├── api                               Public surface for other plugins
│   ├── GlacierTabletopApi, GlacierTabletopProvider, TabletopApi, FeatureApi, ModuleIds
│   ├── event/        match start and end, modules on and off
│   ├── exception/
│   └── model/        GameInfo, TableInfo, PlayerStats, RankedPlayer, ModuleInfo
└── runtime
    ├── bridge/       API service and main-thread guard
    ├── commands/     BaseCommand, CommandRouter
    ├── config/       YAML files, global settings, module state
    ├── lifecycle/    BuiltInModules, ModuleManager, ModuleContext
    ├── platform/     Bukkit and Folia schedulers, names
    ├── storage/      SQLite, MySQL, MongoDB, write-behind, ServerIdentity
    ├── util/         ModuleText, Sounds, LegacyColors
    ├── games/        The rules of every game. No Bukkit in here
    ├── table/        Matches, lobbies and everything drawn on the screen
    └── modules
        ├── core/     help, module menu, status, reload
        ├── economy/  currencies, Escrow, fees
        ├── tables/   /tabletop, world tables, placeholders
        ├── stats/    records and ratings
        └── <game>/   one view per game
```

The tests hold these lines: game modules never import each other, the API never imports the
runtime, and every config and language key the code uses exists.

## Rules

A game is a `GameRules<S>` with an immutable state. Most states extend `TurnState`, which holds
whose turn it is and how the game ended. Tic-Tac-Toe and Four in a Row share
`LineState`, because they only differ in board size and line length.

`legalMoves` lists what a seat may do, `apply` returns the next state, and the state says who won. Nothing in `games/` touches Bukkit,
so every game is tested by playing it out with random moves.

The optional methods cover the odd cases: `leave` lets a game with more than two seats go on
when someone drops out, `clock` gives a phase its own time, `keepsClock` stops a move from
refilling the timer, and `strikes` says if missing this turn counts against the player.

## A match

`Match` is the engine. It holds the state, turns clicks into moves, runs the timers and
finishes exactly once. `MatchRunner` puts it on the server: it seats the players, opens a screen
for each, passes clicks on, settles the stakes and runs the rematch.

`Lobby` keeps open tables, seats and invites. `Tabletop` ties it together and makes sure one
player is only ever in one match.

## The screen

Every frame is a list of `Sprite`s and `Hotspot`s on a canvas of 6.4 by 3.6 units.

1. A game's view draws its board and says which cells can be clicked.
2. `Composer` and `Chrome` add the header, the players, the clock, the buttons and the result.
   `MenuView` draws the menus: everything you can click on the left, and the board of the game
   you look at on the right, over the full height. The board plays by itself: `Demo` runs a
   real match with random moves, one a second, and `Sample` is its latest picture.
3. `SpriteDiff` compares the frame with the last one by sprite key.
4. `Screen` adds, moves or removes only the displays that changed. A piece that keeps
   its key slides to its new square.
5. `ClientDisplays` sends those changes to the one player who sees them. The displays never join
   the world, so the server doesn't tick or track them. Only the click box and the seat are real
   entities.

`ClientDisplays` reaches a few server classes by reflection, because the Paper API can't send an
entity to one player. If a server version doesn't have them, it logs one warning and `Screen` spawns
real, hidden entities instead. That looks the same but gets slow with many screens in one place.

Clients older than 1.21.2 draw a text display one font pixel higher and its background one pixel
taller. `ClientVersion` finds out which client the viewer has, also through ViaVersion, and
`SpriteTransforms` evens it out.

The look has three rules. Each game has one `Palette` with the colours of its real board, and the
whole screen is drawn from it, in the menu and in a match. White marks what you look at, through one
shared `look` sprite, and the game's accent colour marks what is chosen or is the main button. All
words use the client's own `minecraft:uniform` font, so no resource pack is needed.

The screen fits a 16:9 window at the default field of view and ends above the hearts and the
hotbar. Opening it levels the player's view. The click box stands around the player, so a right
click counts wherever they look. Lists longer than their space get a "More" button.

Each player gets a screen of their own that only they can see, so hidden cards are never sent to
the other side. `Glyphs` holds the width of every letter, which is what
keeps text aligned and inside its box. `VoidRoom` sends the player a dark room for the time they
play. The real blocks never change.

Nothing the plugin spawns is saved with the world.

## Stakes

`Escrow` keeps the stakes of running matches in memory and saves a record right
after each player pays. The record is only there for a crash. When the match ends,
the pot is paid on the server thread and the record is deleted. If the currency plugin refuses a
payout or a refund, the record stays and the stakes are refunded on the next start.

On start, `claimUnfinished` claims every record an earlier run left behind, each one exactly
once, and those stakes are refunded. Records of the current run are skipped. Stakes only switch on
after that read has worked. If the database is down at startup, every table plays free until the
next restart.

Each record carries the server's id from `server-id.txt`, so servers that share a database only
refund their own matches. Don't copy that file to another server.

## Stats

Results are counted in memory and then saved on the storage thread. With MySQL or MongoDB the
result is added to the row in the database instead of replacing it, so servers can share
records. Until it's added it waits in the `results` collection, and results an earlier run left there
are added on the next start. A result from another server shows up after the player's next match here, or a restart.

## Storage

Every write goes through `WriteBehindDataStore`, one thread that keeps them in order. When the
database can't be reached it waits and keeps the queue. Any other failure is tried three times and
then logged, so one bad record can't hold up the rest.

If the server stops before the queue is empty, saves and deletes that are still waiting go to
`unsaved.yml` and run first on the next start. That way a match that was already paid can't be refunded
too, and no match result is lost.

## Folia

Work on a player or entity goes through `Platform.runFor`, and world tables through
`Platform.runAt`. Match timers run on the global scheduler and the engine locks itself, so two
players in different regions can play each other.

## Adding a game

1. Write the state and the rules in `runtime/games/<id>/`, with a test.
2. Write a view in `runtime/modules/<id>/` that extends `GameView`.
3. Add `modules/<id>.yml` and `lang/en/<id>.yml`.
4. Add a line to `BuiltInModules.GAMES`, and add the id to `ModuleIds`, `modules.yml` and
   `plugin.yml`.

The tests play every game in that list through the real screen, and check that everything fits
and every text exists.
