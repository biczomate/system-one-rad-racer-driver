# system-one-rad-racer-driver
Lets a System One model play **Rad Racer** (NES) in the FCEUX emulator.

There are two parts:

- **`fceux-script/bridge.lua`**: an FCEUX Lua script. It reads the game state from RAM (car position, speed, score, and the cars in each lane) and sends it over TCP.
- **`server/`**: a Java server. It receives each game state, asks the System One model how to steer and whether to use the gas, and replies with the buttons to press.

```
FCEUX + bridge.lua  --(game state JSON)-->  server  --(questions)-->  System One API
                    <--(button JSON)-----          <--(answers)----
```

## Starting the server

You need Java 25 or later. Run the server from the `server/` directory with the Gradle wrapper:

```bash
cd server
export SYSTEMONE_API_KEY=...        # optional
./gradlew run --args="--port 5000"
```

### Launch parameters

| Option       | Environment variable | Default                   | Description                                          |
|--------------|----------------------|---------------------------|------------------------------------------------------|
| `--port`     | none                 | `0` (random free port)    | TCP port the server listens on for the bridge script |
| `--url`      | `SYSTEMONE_BASE_URL` | `https://api.typesafe.ai` | Base URL of the System One API                       |
| `--model`    | `SYSTEMONE_MODEL`    | `jev-latest`              | System One model to use                              |
| `-h, --help` | none                 | none                      | Show help and exit                                   |
| `-V, --version` | none              | none                      | Show the version and exit                            |

If you give both a flag and its environment variable, the flag is used.

**API key:** set it in `SYSTEMONE_API_KEY`. The server sends it as `Authorization: Bearer <key>`. If the variable is unset or blank, no header is sent. There is no command-line flag for the key, so it doesn't end up in your shell history or the process list.

> The bridge script connects to port **5000** by default. With the default `--port 0` the server picks a random port, so either pass `--port 5000` or change `PORT` in the script to the port in the `Listening on port: ...` log line.

## The bridge script

Start the server, then open Rad Racer in FCEUX and load `fceux-script/bridge.lua` from **File → Lua → New Lua Script Window**. The script needs `bash` on the machine, because it uses a small bash helper (`/dev/tcp`) for the TCP connection. FCEUX's built-in Lua can't load LuaSocket.

The game stays paused until the script connects to the server. If the connection drops, the game pauses again and the script tries to reconnect. The connection status, the buttons being held and the last reply are drawn on screen.

### Protocol

Each message is one JSON object per line. The script sends:

```json
{"frame":1234,"pos":-12,"speed":120,"score":294,"lanes":[{"dist":0},{"dist":40},{"dist":0}]}
```

The server replies with:

```json
{"leftButton":false,"rightButton":true,"aButton":true,"bButton":false}
```

These buttons are held on player 1's joypad until the next reply arrives.

### Options

Set these in the `Config` section at the top of `bridge.lua`:

| Option                     | Default       | Description                                                                                                                           |
|----------------------------|---------------|---------------------------------------------------------------------------------------------------------------------------------------|
| `HOST`                     | `"127.0.0.1"` | Server host                                                                                                                           |
| `PORT`                     | `5000`        | Server port                                                                                                                           |
| `SEND_EVERY_N_FRAMES`      | `2`           | Minimum number of frames between two state messages                                                                                   |
| `WAIT_FOR_REPLY`           | `true`        | Don't send a new state until the server has answered the previous one                                                                 |
| `SYNC`                     | `false`       | Stop emulation after each state until its reply arrives, so the buttons always apply to the next frame. This implies `WAIT_FOR_REPLY` |
| `REPLY_TIMEOUT_SECONDS`    | `5`           | In `SYNC` mode, disconnect if a reply takes longer than this                                                                          |
| `RECONNECT_EVERY_N_FRAMES` | `60`          | Number of frames between reconnect attempts                                                                                           |

With `SYNC` off the game runs at full speed and the model's answers are applied when they arrive, a few frames late.
