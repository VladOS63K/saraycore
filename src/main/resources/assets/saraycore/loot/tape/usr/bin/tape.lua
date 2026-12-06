--[[ tape program — SarayCore fixed edition
Based on Comptronics tape.lua by Bizzycola and Vexatos.
URL writes use a two-phase approach: download to a temp file first
(with proper yielding between reads to avoid "too long without yielding"
on OC 1.21+ async internet reads), then write from the file to the tape.
]]
local component = require("component")
local fs = require("filesystem")
local shell = require("shell")
local term = require("term")

local args, options = shell.parse(...)

if not component.isAvailable("tape_drive") then
  io.stderr:write("This program requires a tape drive to run.")
  return
end

local function printUsage()
  print("Usage:")
  print(" - 'tape play' to start playing a tape")
  print(" - 'tape pause' to pause playing the tape")
  print(" - 'tape stop' to stop playing and rewind the tape")
  print(" - 'tape rewind' to rewind the tape")
  print(" - 'tape wipe' to wipe any data on the tape and erase it completely")
  print(" - 'tape label [name]' to label the tape, leave 'name' empty to get current label")
  print(" - 'tape speed <speed>' to set the playback speed. Needs to be between 0.25 and 2.0")
  print(" - 'tape volume <volume>' to set the volume of the tape. Needs to be between 0.0 and 1.0")
  print(" - 'tape write <path/of/audio/file>' to write to the tape from a file")
  print(" - 'tape write <URL>' to write from a URL")
  print("Other options:")
  print(" '--address=<address>' to use a specific tape drive")
  print(" '--b=<bytes>' to specify the size of the chunks the program will write to a tape")
  print(" '-y' to not ask for confirmation before starting to write")
  return
end

local function getTapeDrive()
  local tape
  if options.address then
    if type(options.address) ~= "string" then
      io.stderr:write("'address' may only be a string.")
      return
    end
    local fulladdr = component.get(options.address)
    if fulladdr == nil then
      io.stderr:write("No component at this address.")
      return
    end
    if component.type(fulladdr) ~= "tape_drive" then
      io.stderr:write("No tape drive at this address.")
      return
    end
    tape = component.proxy(fulladdr)
  else
    tape = component.tape_drive
  end
  return tape
end

local tape = getTapeDrive()

if not tape.isReady() then
  io.stderr:write("The tape drive does not contain a tape.")
  return
end

local function label(name)
  if not name then
    if tape.getLabel() == "" then
      print("Tape is currently not labeled.")
      return
    end
    print("Tape is currently labeled: " .. tape.getLabel())
    return
  end
  tape.setLabel(name)
  print("Tape label set to " .. name)
end

local function rewind()
  print("Rewound tape")
  tape.seek(-tape.getSize())
end

local function play()
  if tape.getState() == "PLAYING" then
    print("Tape is already playing")
  else
    tape.play()
    print("Tape started")
  end
end

local function stop()
  if tape.getState() == "STOPPED" then
    print("Tape is already stopped")
  else
    tape.stop()
    tape.seek(-tape.getSize())
    print("Tape stopped")
  end
end

local function pause()
  if tape.getState() == "STOPPED" then
    print("Tape is already paused")
  else
    tape.stop()
    print("Tape paused")
  end
end

local function speed(sp)
  local s = tonumber(sp)
  if not s or s < 0.25 or s > 2 then
    io.stderr:write("Speed needs to be a number between 0.25 and 2.0")
    return
  end
  tape.setSpeed(s)
  print("Playback speed set to " .. sp)
end

local function volume(vol)
  local v = tonumber(vol)
  if not v or v < 0 or v > 1 then
    io.stderr:write("Volume needs to be a number between 0.0 and 1.0")
    return
  end
  tape.setVolume(v)
  print("Volume set to " .. vol)
end

local function confirm(msg)
  if not options.y then
    print(msg)
    print("Type `y` to confirm, `n` to cancel.")
    repeat
      local response = io.read()
      if response and response:lower():sub(1, 1) == "n" then
        print("Canceled.")
        return false
      end
    until response and response:lower():sub(1, 1) == "y"
  end
  return true
end

local function wipe()
  if not confirm("Are you sure you want to wipe this tape?") then return end
  local k = tape.getSize()
  tape.stop()
  tape.seek(-k)
  tape.stop()
  tape.seek(-90000)
  local s = string.rep("\xAA", 8192)
  for i = 1, k + 8191, 8192 do
    tape.write(s)
  end
  tape.seek(-k)
  tape.seek(-90000)
  print("Done.")
end

-- Two-phase URL download: fetch to a temp file with yielding between
-- reads, then write from the local file to the tape. This avoids the
-- "too long without yielding" crash that happens when OC 1.21+'s async
-- internet read returns empty chunks in a tight read→tape.write loop.
local function downloadToFile(url, outPath)
  local internet = component.internet

  local req, reason = internet.request(url)
  if not req then
    return false, "error requesting data: " .. tostring(reason)
  end

  -- Wait for the connection to establish.
  local connected = false
  for i = 1, 100 do
    connected, reason = req.finishConnect()
    if connected or connected == nil then break end
    os.sleep(0.1)
  end
  if connected == false then
    return false, "could not connect: " .. tostring(reason)
  end

  local status, message, header = req.response()
  if not status then
    return false, "no valid HTTP response"
  end
  status = string.format("%d", status)
  print("Status: " .. status .. " " .. tostring(message))
  if status:sub(1, 1) ~= "2" then
    return false, "HTTP error " .. status
  end

  local out, err = io.open(outPath, "wb")
  if not out then
    return false, "cannot open temp file: " .. tostring(err)
  end

  local total = 0
  local emptyStreak = 0
  local _, y = term.getCursor()
  print("Downloading...")
  _, y = term.getCursor()

  while true do
    local chunk = req.read(2048)
    if chunk == nil then break end  -- response complete

    if #chunk > 0 then
      out:write(chunk)
      total = total + #chunk
      emptyStreak = 0
      term.setCursor(1, y)
      term.write(string.format("Downloaded %d bytes...", total))
    else
      emptyStreak = emptyStreak + 1
      if emptyStreak > 600 then  -- ~30 s of empty reads = timeout
        out:close()
        req.close()
        return false, "download timeout (no data for 30s)"
      end
    end
    -- Yield every read so the network signal handler can deliver data.
    -- Without this, OC 1.21+ aborts with "too long without yielding".
    os.sleep(0.05)
  end

  out:close()
  req.close()
  term.setCursor(1, y)
  print(string.format("Downloaded %d bytes.      ", total))
  return true, total
end

local function fancyNumber(n)
  return tostring(math.floor(n)):reverse():gsub("(%d%d%d)", "%1,"):gsub("%D$", ""):reverse()
end

local function writeTape(path)
  local block = 2048
  if options.b then
    local nBlock = tonumber(options.b)
    if nBlock then
      print("Setting chunk size to " .. options.b)
      block = nBlock
    else
      io.stderr:write("option --b is not a number.\n")
      return
    end
  end
  if not confirm("Are you sure you want to write to this tape?") then return end
  tape.stop()
  tape.seek(-tape.getSize())
  tape.stop()

  local bytery = 0
  local filesize = tape.getSize()
  local file, msg
  local tmpPath = nil

  if string.match(path, "https?://.+") then
    if not component.isAvailable("internet") then
      io.stderr:write("This command requires an internet card to run.")
      return false
    end

    -- Phase 1: download URL to a temp file.
    tmpPath = "/tmp/saraycore_dl"
    fs.remove(tmpPath)
    local ok, result = downloadToFile(path, tmpPath)
    if not ok then
      io.stderr:write("Download failed: " .. tostring(result) .. "\n")
      return
    end
    -- Phase 2: write from the downloaded file to the tape.
    path = tmpPath
    filesize = fs.size(path) or result
  else
    path = shell.resolve(path)
    filesize = fs.size(path)
  end

  print("Path: " .. path)
  file, msg = io.open(path, "rb")
  if not file then
    io.stderr:write("Error: " .. tostring(msg))
    return
  end

  print("Writing...")
  local _, y = term.getCursor()

  if filesize and filesize > tape.getSize() then
    term.setCursor(1, y)
    io.stderr:write("Warning: File is too large for tape, shortening file\n")
    _, y = term.getCursor()
    filesize = tape.getSize()
  end

  repeat
    local bytes = file:read(block)
    if bytes and #bytes > 0 then
      if not tape.isReady() then
        io.stderr:write("\nError: Tape was removed during writing.\n")
        file:close()
        return
      end
      term.setCursor(1, y)
      bytery = bytery + #bytes
      local displaySize = math.min(bytery, filesize or bytery)
      if filesize then
        term.write(string.format("Read %s of %s bytes... (%.2f %%)",
          fancyNumber(displaySize), fancyNumber(filesize),
          100 * displaySize / filesize))
      else
        term.write(string.format("Read %s bytes...", fancyNumber(displaySize)))
      end
      tape.write(bytes)
    end
  until not bytes

  file:close()
  if tmpPath then
    fs.remove(tmpPath)
  end
  tape.stop()
  tape.seek(-tape.getSize())
  tape.stop()
  print("\nDone.")
end

if args[1] == "play" then
  play()
elseif args[1] == "stop" then
  stop()
elseif args[1] == "pause" then
  pause()
elseif args[1] == "rewind" then
  rewind()
elseif args[1] == "label" then
  label(args[2])
elseif args[1] == "speed" then
  speed(args[2])
elseif args[1] == "volume" then
  volume(args[2])
elseif args[1] == "write" then
  writeTape(args[2])
elseif args[1] == "wipe" then
  wipe()
else
  printUsage()
end
