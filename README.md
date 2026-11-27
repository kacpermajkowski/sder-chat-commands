# Shutdowner (`sder`)

A host-only custom chat command manager for Minecraft `1.21.1` (NeoForge) designed for Essential and integrated singleplayer worlds.

Shutdowner lets the world host define custom `!<command>` triggers that joined friends can type in chat to broadcast messages, run Minecraft commands as the host, or execute PowerShell commands on the host machine.

## Requirements

- **Minecraft**: `1.21.1` (`[1.21.1,1.22)`)
- **NeoForge**: `21.1.172` (`[21.1,)`)
- **Java**: `21`

## How It Works

- **Integrated / Essential worlds only**: Chat triggers and config loading only activate on an integrated server (`isSingleplayer()`), never on dedicated servers.
- **Host-only management**: Only the world host (`isSingleplayerOwner`) can see and run `/sder` commands.
- **Friend-triggered chat commands**: Non-host players can trigger configured commands by sending an exact `!<command_name>` message in chat. Messages from the host, or messages with extra text/whitespace, do not trigger effects.
- **Local-only storage**: Commands are stored in `config/sder.json` on the host's machine, never inside world save files.

## Management Commands

All management commands require being the world host:

- `/sder list` — Lists all configured `!<command>` triggers, their effect types, and parameters.
- `/sder set <command_name> <effect_type> <effect_params>` — Adds or updates a custom command and saves it immediately.
- `/sder unset <command_name>` — Removes a configured command and saves the updated config.

### Command Naming Rules

- `command_name` must contain only lowercase letters (`a-z`) and hyphens (`-`), with no whitespace.
- `effect_type` is case-insensitive and must be one of `MESSAGE`, `COMMAND`, or `SYSTEM`.
- `effect_params` cannot be blank.

## Effect Types

| Effect Type | Behavior |
| --- | --- |
| `MESSAGE` | Broadcasts `effect_params` as a system message to all players. |
| `COMMAND` | Executes `effect_params` as a Minecraft command using the host player's command source. |
| `SYSTEM` | Runs `effect_params` asynchronously via PowerShell (`powershell.exe` on Windows, `pwsh` otherwise) with `-NoProfile -NonInteractive -ExecutionPolicy Bypass`. Notifies the triggering player if the command exits with a non-zero code. |

> [!WARNING]
> Any non-host player in your world can trigger configured `SYSTEM` commands. Only configure PowerShell commands you are comfortable letting joined friends run on your host machine.

## Examples

```text
/sder set hi MESSAGE Hello everyone!
/sder set day COMMAND time set day
/sder set shutdown SYSTEM Stop-Computer -Force
```

Once configured, a joined friend can type `!hi`, `!day`, or `!shutdown` in chat to run the corresponding effect.

## Configuration

The mod stores its configuration at `config/sder.json`:

```json
{
  "commands": {
    "day": {
      "effectType": "COMMAND",
      "params": "time set day"
    },
    "hi": {
      "effectType": "MESSAGE",
      "params": "Hello everyone!"
    }
  }
}
```

Invalid entries in hand-edited configs are skipped with a warning on load.

## Building & Testing

This project uses Gradle with the NeoForge ModDev plugin (`net.neoforged.moddev`) and JUnit 5:

```powershell
gradle test
gradle build
```

## License

MIT
