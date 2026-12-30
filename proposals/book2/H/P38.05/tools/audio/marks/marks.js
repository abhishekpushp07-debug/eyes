"use strict";

// Work in sample frames. A transient on either channel ends a quiet interval.
function propose(channels, rate, gapMs, floor = 0.02) {
  if (!Number.isFinite(rate) || rate <= 0 || !Number.isFinite(gapMs) || gapMs < 0 ||
      !Number.isFinite(floor) || floor < 0 || !channels.length ||
      !channels.every(c => c.length === channels[0].length)) throw RangeError("Invalid audio or threshold");
  const starts = [];
  let last = -1;
  for (let i = 0; i < channels[0].length; i++) {
    let peak = 0;
    for (const c of channels) peak = Math.max(peak, Math.abs(c[i]));
    if (!Number.isFinite(peak)) throw RangeError("Invalid sample");
    if (peak <= floor) continue;
    if (last < 0 || (i - last - 1) * 1000 > gapMs * rate) {
      const ms = Math.floor(i * 1000 / rate);
      if (ms !== starts[starts.length - 1]) starts.push(ms);
    }
    last = i;
  }
  return starts;
}

// Scale integer frames before dividing so whole milliseconds stay exact.
function frameDurationMs({ length, sampleRate }) {
  return length * 1000 / sampleRate;
}

function binding(starts, count, durationMs, digest) {
  if (!Number.isFinite(durationMs) || !count || starts.length !== count ||
      !starts.every((ms, i) => Number.isSafeInteger(ms) && ms >= 0 && ms < durationMs &&
        (!i || ms > starts[i - 1]))) return null;
  if (digest !== undefined && !/^[a-f0-9]{64}$/.test(digest)) return null;
  return "marks = [" + starts.join(", ") + "]" + (digest ? " # sha256=" + digest : "");
}

// Accept only the single field emitted by this editor.
function restore(text, count, durationMs, digest) {
  const field = /^[ \t]*marks[ \t]*=[ \t]*\[([0-9, \t]*)\](?:[ \t]+# sha256=([a-f0-9]{64}))?[ \t]*(?:\r?\n)?$/.exec(text);
  if (!field || field[2] !== digest) return null;
  const parts = field[1].split(",").map(value => value.trim());
  if (!parts.every(value => /^(0|[1-9][0-9]*)$/.test(value))) return null;
  const starts = parts.map(Number);
  return binding(starts, count, durationMs) ? starts : null;
}

if (typeof module !== "undefined") module.exports = { propose, binding, restore, frameDurationMs };
else editor();

function editor() {
  const el = id => document.getElementById(id);
  const seek = el("seek"), list = el("list"), canvas = el("wave");
  const pen = canvas.getContext("2d");
  let context, buffer, digest, source, epoch, until, timer, version = 0;
  let marks = [], lines = [], peaks = [];
  const duration = () => frameDurationMs(buffer);
  const now = () => source ? Math.min(until, Math.floor((context.currentTime - epoch) * 1000)) : +seek.value;

  function draw() {
    const scale = canvas.width / duration();
    pen.clearRect(0, 0, canvas.width, canvas.height);
    pen.fillStyle = "#65dacc";
    peaks.forEach((v, i) => pen.fillRect(i, 60 - v, 1, v * 2));
    pen.fillStyle = "#ffc876";
    for (const m of marks) pen.fillRect(m * scale, 0, 2, 120);
    pen.fillStyle = "white";
    pen.fillRect(+seek.value * scale, 0, 2, 120);
    el("time").textContent = seek.value + " ms";
  }

  function stop(position = now()) {
    if (source) {
      source.onended = null;
      source.stop();
      source.disconnect();
      source = null;
    }
    cancelAnimationFrame(timer);
    seek.value = position;
    if (buffer) draw();
  }

  function play(start, end) {
    stop(start);
    if (!(start >= 0 && start < end && end <= duration())) return;
    context.resume();
    source = context.createBufferSource();
    source.buffer = buffer;
    source.connect(context.destination);
    epoch = context.currentTime - start / 1000;
    until = end;
    source.onended = () => stop(Math.floor(end));
    source.start(0, start / 1000, (end - start) / 1000);
    function tick() {
      seek.value = now();
      draw();
      timer = requestAnimationFrame(tick);
    }
    tick();
  }

  function render(selected = list.selectedIndex) {
    lines = el("lines").value.split(/\r?\n/).filter(line => line.trim());
    list.length = 0;
    for (let i = 0; i < Math.max(lines.length, marks.length); i++) {
      list.add(new Option((i + 1) + " · " + (marks[i] ?? "—") + " ms   " + (lines[i] ?? "(extra)")));
    }
    list.selectedIndex = Math.max(0, Math.min(selected, list.length - 1));
    const valid = buffer && binding(marks, lines.length, duration(), digest);
    el("status").textContent = marks.length + " marks / " + lines.length + " lines · " +
      (valid ? "Ready" : "One increasing time per line required");
    el("output").value = valid || "";
    el("legacy").value = valid ? binding(marks, lines.length, duration()) : "";
    el("export").disabled = !valid;
    list.onchange();
    if (buffer) draw();
  }

  list.onchange = () => {
    const i = list.selectedIndex;
    el("remove").disabled = el("listen").disabled = i < 0 || i >= marks.length;
    el("back").disabled = !(marks[i] - 10 > (marks[i - 1] ?? -1));
    el("forward").disabled = !buffer || !(marks[i] + 10 < (marks[i + 1] ?? duration()));
  };
  el("lines").oninput = () => render();
  el("audio").onchange = async event => {
    const ticket = ++version, file = event.target.files[0];
    stop(0);
    el("controls").disabled = true;
    buffer = null;
    marks = [];
    el("saved").value = "";
    pen.clearRect(0, 0, canvas.width, canvas.height);
    el("time").textContent = "0 ms";
    render();
    if (!file) return;
    el("status").textContent = "Reading audio…";
    try {
      if (!context) context = new AudioContext();
      const bytes = await file.arrayBuffer();
      if (ticket !== version) return;
      // Decoding can detach the input buffer. Hash the original encoded bytes first.
      const hash = await crypto.subtle.digest("SHA-256", bytes);
      if (ticket !== version) return;
      const audio = await context.decodeAudioData(bytes);
      if (ticket !== version) return;
      digest = Array.from(new Uint8Array(hash), b => b.toString(16).padStart(2, "0")).join("");
      buffer = audio;
      seek.max = Math.ceil(duration());
      peaks = Array(canvas.width).fill(0);
      for (let c = 0; c < audio.numberOfChannels; c++) {
        const data = audio.getChannelData(c);
        for (let i = 0; i < data.length; i++) {
          const x = Math.floor(i * canvas.width / data.length);
          peaks[x] = Math.max(peaks[x], Math.abs(data[i]) * 59);
        }
      }
      el("controls").disabled = false;
      render();
    } catch {
      if (ticket === version) el("status").textContent = "Cannot verify or decode this file. Use a local WAV in a browser with Web Crypto.";
    }
  };
  seek.oninput = () => stop(+seek.value);
  el("play").onclick = () => source ? stop() : play(now() >= duration() ? 0 : now(), duration());
  el("listen").onclick = () => {
    const i = list.selectedIndex;
    play(marks[i], marks[i + 1] ?? duration());
  };
  el("suggest").onclick = () => {
    if (!el("gap").reportValidity()) return;
    stop();
    marks = propose(Array.from({ length: buffer.numberOfChannels }, (_, c) => buffer.getChannelData(c)),
      buffer.sampleRate, +el("gap").value);
    render(0);
  };
  el("restore").onclick = () => {
    const text = el("saved").value;
    let saved = restore(text, lines.length, duration(), digest);
    if (!saved) {
      const legacy = restore(text, lines.length, duration());
      if (legacy && confirm("No recording ID. Have you checked this timing against the current take?")) {
        saved = legacy;
      }
    }
    if (!saved) {
      el("status").textContent = "Timing unchanged. Use the full saved field with its SHA-256 comment, same recording and line count.";
      return;
    }
    stop();
    marks = saved;
    render(0);
    list.focus();
  };
  el("tap").onclick = () => {
    const ms = now();
    if (ms >= duration() || marks.includes(ms)) return;
    marks.push(ms);
    marks.sort((a, b) => a - b);
    render(marks.indexOf(ms));
  };
  document.addEventListener("keydown", e => {
    if (!buffer || e.repeat || e.altKey || e.ctrlKey || e.metaKey ||
        e.target.matches("input,textarea") || e.key.toLowerCase() !== "m") return;
    e.preventDefault();
    el("tap").click();
  });
  el("remove").onclick = () => {
    marks.splice(list.selectedIndex, 1);
    render();
  };
  for (const [id, delta] of [["back", -10], ["forward", 10]]) {
    el(id).onclick = () => {
      marks[list.selectedIndex] += delta;
      render();
    };
  }
  el("export").onclick = () => {
    const text = binding(marks, lines.length, duration(), digest);
    if (!text) return;
    const link = document.createElement("a");
    link.href = URL.createObjectURL(new Blob([text + "\n"], { type: "text/plain" }));
    link.download = "marks.toml";
    link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 1000);
  };
  render();
}
