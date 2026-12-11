-- FCEUX -> TCP bridge
-- Reads game state from RAM and sends it to a TCP server as one JSON object per line:
--   {"frame":1234,"pos":-12,"speed":120,"score":294,"lanes":[{"dist":0},...]}
-- The server answers each state with one JSON object per line holding the buttons to press:
--   {"leftButton":false,"rightButton":true,"aButton":true,"bButton":false}
-- The buttons are held on player 1's joypad until the next reply arrives.
-- With SYNC enabled emulation stops after each state until its reply arrives, so the
-- buttons always apply to the frame right after the state they were computed from.
--
-- FCEUX embeds its own Lua without exporting the C API, so native modules like LuaSocket
-- can't be loaded. Instead the TCP connection is made by a bash helper (via /dev/tcp)
-- started with io.popen: we write to its stdin, and it appends server replies to a temp file.

-- Config ---------------------------------------------------------------------
local HOST = "127.0.0.1"
local PORT = 5000
local SEND_EVERY_N_FRAMES = 2   -- minimum frames between two state messages
local WAIT_FOR_REPLY = true      -- don't send a new state until the server answered the previous one
local SYNC = false               -- halt emulation until the server answered (implies WAIT_FOR_REPLY)
local REPLY_TIMEOUT_SECONDS = 5  -- in SYNC mode, disconnect if a reply takes longer than this
local RECONNECT_EVERY_N_FRAMES = 60

-- RAM addresses --------------------------------------------------------------
local ADDR_POSITION = 0x0030     -- signed, 0 = center of the road
local ADDR_SPEED = 0x0038
local ADDR_SMOKE = 0x0069
local ADDR_SCORE = 0x0563        -- five ASCII digits, most significant first
local SCORE_DIGITS = 5
local LANES = {
    0x0522,
    0x0532,
    0x0542,
}

-- State ----------------------------------------------------------------------
local helper = nil               -- write handle to the helper's stdin
local replyPath = nil
local replyFile = nil
local replyOffset = 0
local connected = false          -- helper reported #CONNECTED
local recvBuffer = ""
local sendBuffer = ""
local awaitingReply = false
local framesSinceSend = SEND_EVERY_N_FRAMES
local framesSinceConnectAttempt = RECONNECT_EVERY_N_FRAMES
local lastReply = ""
local buttons = {}               -- joypad.set table from the last valid reply
local everConnected = false      -- distinguishes "waiting for server" from "connection lost"
local freezeState = savestate.object()
local frozen = false

local function disconnect(reason)
    if helper then
        -- closing stdin makes the helper exit
        helper:close()
        helper = nil
        if connected then
            print("Disconnected: " .. tostring(reason))
        end
    end
    if replyFile then
        replyFile:close()
        replyFile = nil
    end
    if replyPath then
        os.remove(replyPath)
        replyPath = nil
    end
    connected = false
    buttons = {}
    recvBuffer = ""
    sendBuffer = ""
    awaitingReply = false
end

-- Reports its state on the reply file with #CONNECTED / #FAILED / #CLOSED marker lines.
-- The trailing `cat >/dev/null` keeps draining our pipe after the socket is gone,
-- so writing to it can never SIGPIPE the emulator.
local HELPER_SCRIPT = [[
if exec 3<>/dev/tcp/%s/%d; then
    echo "#CONNECTED"
    { cat <&3; echo "#CLOSED"; } &
    reader=$!
    cat >&3
    kill $reader 2>/dev/null
else
    echo "#FAILED"
fi
cat >/dev/null
]]

local function connect()
    assert(string.match(HOST, "^[%w%.%-]+$"), "invalid HOST")
    replyPath = os.tmpname()
    local script = string.format(HELPER_SCRIPT, HOST, PORT)
    local cmd = string.format("bash -c '%s' > '%s' 2>/dev/null", script, replyPath)
    helper = io.popen(cmd, "w")
    replyFile = helper and io.open(replyPath, "r")
    replyOffset = 0
    if not replyFile then
        disconnect("could not start helper")
    end
end

-- nil while the digits aren't there yet, e.g. on the title screen
local function readScore()
    local digits = ""
    for i = 0, SCORE_DIGITS - 1 do
        local byte = memory.readbyte(ADDR_SCORE + i)
        if byte < 0x30 or byte > 0x39 then
            return nil
        end
        digits = digits .. string.char(byte)
    end
    return tonumber(digits)
end

local function readState()
    local lanes = {}
    for i, addr in ipairs(LANES) do
        lanes[i] = { dist = memory.readbyte(addr) }
    end
    return {
        frame = emu.framecount(),
        pos = memory.readwordsigned(ADDR_POSITION, 0x003F),
        speed = memory.readbyte(ADDR_SPEED),
        smoke = memory.readbyte(ADDR_SMOKE),
        score = readScore(),
        lanes = lanes,
    }
end

local function jsonValue(v)
    if v == nil then
        return "null"
    end
    return tostring(v)
end

local function encode(state)
    local lanes = {}
    for i, lane in ipairs(state.lanes) do
        lanes[i] = string.format('{"dist":%d}', lane.dist)
    end
    return string.format('{"frame":%d,"pos":%d,"speed":%d,"score":%s,"lanes":[%s]}\n',
        state.frame, state.pos, state.speed, jsonValue(state.score), table.concat(lanes, ","))
end

local function flushSend()
    if sendBuffer == "" then
        return
    end
    helper:write(sendBuffer)
    helper:flush()
    sendBuffer = ""
end

-- Reads a boolean field of a flat JSON object, nil when it is missing or not a boolean.
local function jsonBool(json, key)
    local value = string.match(json, '"' .. key .. '"%s*:%s*(%a+)')
    if value == "true" then
        return true
    elseif value == "false" then
        return false
    end
    return nil
end

-- Turns a server reply into a joypad.set table, or nil if the reply is malformed.
local function decodeButtons(line)
    local left = jsonBool(line, "leftButton")
    local right = jsonBool(line, "rightButton")
    local a = jsonBool(line, "aButton")
    local b = jsonBool(line, "bButton")
    if left == nil or right == nil or a == nil or b == nil then
        return nil
    end
    return { left = left, right = right, A = a, B = b }
end

-- Reads everything the helper appended to the reply file since the last poll.
local function pollReceive()
    -- seeking clears the EOF flag, otherwise reads would keep returning nothing
    replyFile:seek("set", replyOffset)
    local chunk = replyFile:read("*a")
    if chunk and chunk ~= "" then
        replyOffset = replyOffset + #chunk
        recvBuffer = recvBuffer .. chunk
    end

    while helper do
        local lineEnd = string.find(recvBuffer, "\n", 1, true)
        if not lineEnd then
            break
        end
        local line = string.gsub(string.sub(recvBuffer, 1, lineEnd - 1), "\r$", "")
        recvBuffer = string.sub(recvBuffer, lineEnd + 1)
        if line == "#CONNECTED" then
            connected = true
            everConnected = true
            print(string.format("Connected to %s:%d", HOST, PORT))
        elseif line == "#FAILED" or line == "#CLOSED" then
            disconnect(line)
        else
            lastReply = line
            awaitingReply = false
            local decoded = decodeButtons(line)
            if decoded then
                buttons = decoded
            else
                print("Invalid server reply: " .. line)
            end
        end
    end
end

-- Blocks the emulator until the reply to the last state arrives. The FCEUX window
-- doesn't refresh meanwhile, so give up after REPLY_TIMEOUT_SECONDS.
local function waitForReply()
    local deadline = os.time() + REPLY_TIMEOUT_SECONDS
    while helper and awaitingReply do
        pollReceive()
        if awaitingReply then
            if os.time() > deadline then
                disconnect("reply timeout")
                return
            end
            -- Lua has no sleep; this keeps the wait from burning a core
            os.execute("sleep 0.002")
        end
    end
end

-- Holds the game still while there is no connection. emu.pause() would also stop this
-- script, so instead the state is saved once and reloaded every frame.
local function updateFreeze()
    if connected then
        frozen = false
    elseif not frozen then
        savestate.save(freezeState)
        frozen = true
    else
        savestate.load(freezeState)
    end
end

local function drawStatus()
    if connected then
        gui.text(2, 10, awaitingReply and "TCP: waiting for reply" or "TCP: connected")
    elseif everConnected then
        gui.text(2, 10, "CONNECTION LOST - game paused")
        gui.text(2, 19, string.format("Reconnecting to %s:%d ...", HOST, PORT))
        return
    else
        gui.text(2, 10, "Waiting for server - game paused")
        gui.text(2, 19, string.format("Connecting to %s:%d ...", HOST, PORT))
        return
    end
    local held = {}
    for _, name in ipairs({ "left", "right", "A", "B" }) do
        if buttons[name] then
            held[#held + 1] = name
        end
    end
    gui.text(2, 19, "Buttons: " .. (#held > 0 and table.concat(held, " ") or "-"))
    -- show the last reply wrapped to fit the screen
    local y = 29
    for i = 1, #lastReply, 40 do
        if y > 220 then
            break
        end
        gui.text(2, y, string.sub(lastReply, i, i + 39))
        y = y + 9
    end
end

emu.registerexit(function()
    disconnect("script stopped")
end)

while true do
    if not helper then
        framesSinceConnectAttempt = framesSinceConnectAttempt + 1
        if framesSinceConnectAttempt >= RECONNECT_EVERY_N_FRAMES then
            framesSinceConnectAttempt = 0
            connect()
        end
    end

    if helper then
        pollReceive()
    end

    if connected then
        framesSinceSend = framesSinceSend + 1
        local canSend = not ((WAIT_FOR_REPLY or SYNC) and awaitingReply)
        if canSend and framesSinceSend >= SEND_EVERY_N_FRAMES and sendBuffer == "" then
            sendBuffer = encode(readState())
            framesSinceSend = 0
            awaitingReply = true
        end
        flushSend()
        if SYNC and awaitingReply then
            waitForReply()
        end
        -- input set here applies to the frame emulated by the next frameadvance
        joypad.set(1, buttons)
    end

    updateFreeze()
    drawStatus()
    emu.frameadvance()
end
